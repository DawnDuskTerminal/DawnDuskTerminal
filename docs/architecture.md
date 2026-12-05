# 架构总览

本模组基于 NeoForge，新增没有昼夜更替的「晨昏线」维度。
太阳高度由玩家坐标在晨昏线法向上的投影决定。
地形采用移植的主世界生成流程，方块由本模组调色板替换。
Java 路径均相对于 `src/main/java/com/dawnduskterminal/`。
构建、测试与故障恢复见 [开发与构建](development.md)，专题入口见 [文档索引](README.md)。

## 模块职责

包名统一为 `com.dawnduskterminal`。
每个注册类别对应一个 `registry/ModXxx`，使用 `DeferredRegister` 并在主类构造函数中注册。
资源 ID 使用 `DawnDuskTerminal.id(path)`。

| 目录 | 职责 |
|---|---|
| `advancement/`、`progression/` | 进度判定与 Boss 击杀记录 |
| `block/`、`item/`、`inventory/` | 方块、物品、方块实体与菜单 |
| `entity/` | 生物、投掷物与实体 AI |
| `client/`、`geckolib3/`、`molang/` | 客户端渲染与自带动画运行时 |
| `command/`、`network/`、`server/` | 管理命令、网络负载与服务端事件 |
| `compat/`、`crafting/`、`config/` | 兼容处理、自定义配方与配置 |
| `fluid/`、`portal/` | 流体、传送门建造、触发与回程状态 |
| `structure/`、`world/` | 结构规划、群系源、世界生成及环境规则 |
| `registry/`、`mixin/`、`gametest/` | 注册入口、硬编码补丁与游戏测试 |

## 入口

`DawnDuskTerminal` 注册各类注册表、`ModNetwork::registerPayloads` 与 COMMON 配置 `DdtConfig.SPEC`。
`FMLCommonSetupEvent` 注册 `FluidReactions` 和服务端事件，客户端额外调用 `DdtClient.init`。
配置定义、默认值与兼容键统一见 [配置项](configuration.md)。

## 生物

`registry/ModEntities` 注册实体，属性通过 `EntityAttributeCreationEvent` 注册。
刷怪蛋由 `ModItems` 注册，使用 NeoForge 的 `DeferredSpawnEggItem`，避免在物品注册时提前取得实体类型。
该类还负责公共初始化时的发射器行为与客户端两层颜色登记。
模型使用 `minecraft:item/template_spawn_egg`；`gametest/SpawnEggTests` 检查 `SpawnEggItem#byId` 反向映射。

### 敌对关系

本模组的敌怪与友善阵营互为敌对。
`entity/FriendlyFaction` 给出阵营名单：铁傀儡与雪傀儡，即原版里会主动攻击 `Enemy` 的两类生物。
它们的目标选择只认 `Enemy`，而各敌怪原本只索敌玩家，敌对关系因此曾是单方面的。
现在每种敌怪都在目标选择表里补一条阵营索敌，优先级排在玩家之后，见 `FriendlyFaction#addTargetGoal`。
村民与流浪商人不在名单内：它们不攻击敌怪，敌怪也不主动袭击村庄。
弦把阵营判定并进 `isValidPrey`，液体条件仍然生效。

森林游侠的追踪箭不伤及同类。
箭矢由 `mixin/SeekerArrowMixin` 固定为射击时的目标，不重新索敌。
`SeekerArrowMixin#canHitEntity` 对森林游侠一律返回假，箭矢因此穿过同类，只在自己的目标身上结算伤害。
判定取箭的所有者，与存档里的射击目标无关，目标已消失的箭同样适用。
回归用例在 `gametest/ForestRangerTests`。

### 森林游侠

`entity/ForestRangerEntity` 手持暮色森林的追踪弓，跟随距离 100 格，生命 30。
生成时按 5 至 25 级的等级表随机附魔，一件都没附上时补一级力量。
拉满 20 tick 后射出毒箭，目标由 `mixin/SeekerArrowMixin` 固定，同类不受伤的规则见[敌对关系](#敌对关系)。

索敌由 `entity/CylinderTargetGoal` 负责，按圆柱判定：水平距离与竖直距离分别不超过跟随范围。
原版 `NearestAttackableTargetGoal` 的射程是一颗 3D 球体，非玩家目标的搜索盒还把竖直方向只放宽 4 格，
跟随范围取 100 时，水平贴边而稍高一点的目标就会丢；索敌要求不限定高度差，因此改成圆柱。
玩家与友善阵营走同一套判定，后者用 `FriendlyFaction#addCylinderTargetGoal`。
潜行与隐身仍按可见度收缩发现距离，已经锁定的目标只按距离复核。

箭命中飞行中的玩家并且确实造成伤害时，每一次命中打断一次飞行：鞘翅的滑翔结束，
创造飞行（含在生存模式下开放飞行的模组）关掉飞行开关，见 `entity/RangerFlightBreaker`。
判定取伤害结算之后的 `LivingDamageEvent.Post`，创造模式的免疫、被完全挡下与零伤害都不会误打断；
毒箭的药水伤害虽然同样来自这支箭，伤害类型却不是投掷物，因此中毒期间不会逐跳打断。
被打断的只是这一次命中：飞行权限不改，玩家可以立刻重新起飞。

攀爬梯子、藤蔓等可攀爬方块由两处配合：`entity/ClimbNavigation` 与 `entity/ClimbNodeEvaluator`。
原版把可攀爬方块按 `PathType.OPEN` 处理，横向走进这种格子只得到「掉到下面那一层」的节点，
寻路器因此规划不出一条向上的路线。
`ClimbNodeEvaluator` 给竖向相邻的两个攀爬格直接连线，并在实体吊在攀爬方块上时把起点取在脚下那一格。
攀爬段带 0.5 的附加代价，平地上绕得开就不爬。
`ClimbNavigation` 另补两处地面假设：挂在攀爬方块上时照旧推进寻路，攀爬格的目标高度取这一格本身。
攀爬判定与 `LivingEntity#onClimbable` 同源，即方块标签或模组注册的自定义梯子。

竖直速度分两段：`customServerAiStep` 在路径的下一格位于上方时给 0.2 格每刻的抬升，
下滑与横向交给原版，下落速度由它夹在 0.15 格每刻。
动画按位移方向选段：上爬取 `ladder_up`，下滑取 `ladder_down`，站住不动取 `ladder_stillness`。
回归用例在 `gametest/ForestRangerTests`，另有一条「没有梯子的墙不给出可达路线」的对照。

### 弦

`entity/StringEntity` 共用模型、贴图与属性，`Kind` 序号写入同步字段 `DATA_KIND` 与存档键 `Kind`。
`applyKind` 为三种形态配置移动与索敌系统。

| 形态 | 移动与活动范围 | 攻击对象 |
|---|---|---|
| 滑行型 | `StringMoveControl` 水平推进，脚部固定在不稳定流体液面 | 脚边一格存在流体的玩家与友善阵营 |
| 低空飞行型 | `FlyingMoveControl(this,20,true)`、`FlyingPathNavigation` 与 `MeleeAttackGoal` | 无流体限制的玩家与友善阵营 |
| 游动型 | `FluidMoveControl` 控制水下方向 | 浸在传送门流体中的玩家与友善阵营 |

滑行型定期选取液面目标，抵达时立即续接目标。
三种弦均依据当前控制指令直接位移，每刻重新计算方向与步长。
滑行型与低空飞行型使用速度值的一半作为步长，游动型使用八分之一。
滑行型越出液面时返回上一个合法点，并重新选取目标。

低空飞行型在寻路结束后选取下一个空中目标。
失去目标并离开液面后，由 `ReturnToFluidGoal` 寻路归位。
其移动不施加重力，并免疫摔伤。
传送门流体不属于原版水标签，不能依赖入水清零摔落距离。

游动型以水下目标的高度差决定竖直位移，并在抵达前重新选取目标。
`travel` 使用 `moveRelative(0.01)`，移动后整体速度乘 0.9，无目标时缓慢下沉。
原版水判定替换为传送门流体判定，脚部范围限制为池底上方 0.2 至液面下方 0.9 格。

三种形态只主动索敌玩家与友善阵营，后者见[敌对关系](#敌对关系)。
`world/StringSpawner` 每 5 秒扫描列，自然生成仅产生滑行型。
名额按原版刷怪区数：每名玩家刷怪区内最多 5 只（`world/LocalSpawnLimit`，与虚像、液面异常、恶果、大恶魂同一处口径）。
弦不计入 `MobCategory.CREATURE` 的刷怪容量：`StringEntity#getClassification(true)` 返回 `MISC`，
否则它会与动物争同一份名额（单玩家约十只），名额满后动物连一次生成尝试都拿不到。
滑行型每次承受高于 2 点的伤害时，有 10% 概率分裂为低空飞行型与游动型各一只。
飞行型抬高 1.5 格；原实体使用 `discard`，不掉落、不计击杀、不播放倒地动画。
分裂播放末影人传送音并生成 60 颗传送粒子，新形态不再次分裂。

`StringSpawnEggItem` 的对方块、对源流体与发射器路径共用 `canSpawnAt`。
落点本身或正下方必须为传送门流体，否则不消耗刷怪蛋。
默认发射器实现为私有方法，物品单独实现该入口。

`client/StringRenderer` 的自发光半透明层已抽到 `client/EmissiveRenderTypes`，与「虚像」共用。
配方使用自发光着色器与 `COLOR_DEPTH_WRITE`，保留 alpha 230 的半透明。
实体先于半透明区块和云绘制，因此不能换用仅有 `COLOR_WRITE` 的 `entityTranslucentEmissive`。
竖条贴图为 16×512 与 32×1024，各 32 帧，由 `AnimatedStripTexture` 上传至单帧动态贴图。
播放与资源释放规则见 [动画运行时](ysm.md)。

待机音由 `tickAmbientSound` 连续调度，`getAmbientSound` 返回 null。
三个变体等长，413192 采样、44100 Hz，约 9.37 秒或 187 tick；剩余 8 tick 时启动下一段。
音高必须固定为 1.0，以免实际音长偏离调度时长。
运动回归入口为 `gametest/StringEntityTests`。

### 虚像

`entity/VirtualImageEntity` 继承 `Monster`，是河海类群系的地面近战生物。
基准生命 60、近战 10 点、击退抗性 1.0，与小型「弦」同档。
每只个体再叠一个 0.85 到 1.15 的随机体型偏移，生命、攻击与移速都按同一个比例放大。
免疫击退、推动、药水与 `stability` 伤害，写法与弦的免疫一节相同。
待机音与受伤、死亡音沿用弦的事件，排期规则也相同。
每两 tick 在碰撞箱内落一颗 `dripping_obsidian_tear`。
它能在 `portal_fluid` 的液面上行走：`VirtualImageEntity#canStandOnFluid` 对不稳定液体返回真，
`HazardousFluidPathingMixin` 把最上面一层的源方块标成 `WALKABLE`，深处与流动的液体仍是雷区。
`PortalBlock#getCollisionShape` 给这种实体一个 14 像素高的液面（原版岩浆的稳定面只有 8 像素），
人形的小腿不会埋进液体。

模型是玩家比例的人形，几何为 `geo/virtual_image.geo.json`，动画为 `animations/virtual_image.animation.json`。
贴图是 `textures/block/portal_fluid_flow.png`——一张 32×1024 的 32 帧竖条。
几何的 `texture_width/height` 写单帧 32×32，所有 UV 落在一帧之内，由 `AnimatedStripTexture` 逐帧换图。
动作按玩家那一套算：走路甩臂迈腿、头跟视线、出手抬右臂，出手进度由 `v.attack` 每帧写入。
每个部位逐帧在 x、y、z 三个方向各做 ±0.25 像素的随机平移，见 `client/VirtualImageRenderer`。

服务端从第一只虚像锁定玩家时开始录制，同一玩家共用一份最多 200 帧、最近 10 秒的环形缓冲。
最后一只虚像解除锁定、玩家退出或切换维度时清除缓冲。
玩家在锁定期间死亡时，生成一只随区块存档保存的回放虚像。
回放复现轨迹、视角、姿态、挥手和使用物品的动作。
回放虚像受击时暂停演绎并以近战还击。
循环结束或还击脱战后，虚像伴随末影粒子和传送音效返回轨迹起点。
目标区块未加载时暂停回放。地形阻挡时停止本轮移动，下一轮重新尝试。

盔甲壳是同一批骨骼上的 `armor_*` 子骨骼，立方体 `inflate` 0.6，与本体共用同一帧的 UV。
渲染分两趟：本体不透明度 1，盔甲壳 alpha 0.2，两趟都用 `client/EmissiveRenderTypes`。

自然生成铺满河海类群系，含河与海的全部温度档，落点判定要求脚下是 `rosy_grass`。
落点判定不读亮度，白天与夜里均可生成。
刷怪完全交给原版 `NaturalSpawner`：群系权重、敌对组预算、`maxSpawnClusterSize` 与落点周围的横向游走
都由原版决定，本模组只提供落点谓词与名额。
每名玩家的原版刷怪范围内最多计入 16 只普通虚像，满额之后原版那一趟自然刷不出来。
实体最终所在那一格的群系若没在 `monster` 表里写它，`world/VirtualImageSpawns` 在 `PositionCheck` 上否决。
回放虚像由玩家死亡触发。
入口是 `VirtualImageEntity#checkVirtualImageSpawnRules` 与 `world/LocalSpawnLimit`，
回归用例在 `gametest/VirtualImageTests`。

### 高塔恶魂

`entity/TowerGhastEntity` 使用目录式原件包 `assets/dawnduskterminal/ysm/tower_ghast/`。
主片段优先级为死亡、受击、移动，缩放取 `ysm.json` 的 `properties.height_scale`。
该包对应测试实体「测试恶魂 591」，仍计划整体删除；在删除前保持现有资源布局。
运行时来源、分层顺序与绑定表见 [Bedrock / YSM 动画运行时](ysm.md)。

### 大恶魂

`entity/GhastEliteEntity` 继承 `Ghast`，不实现暮色恶魂的天气控制与减伤机制。
碰撞箱取模型 `thehead` 的 128 单位立方体，即 8×8×8 格，眼高为 4 格。
生命 250、索敌范围 100、护甲 10、击退抗性 0.9、击杀经验 317。
`NearestAttackableTargetGoal<Player>` 周期选择玩家，不限制高度差，也不在受击时立即反击。

自然生成的名额按原版刷怪区数：每名玩家刷怪区内最多一只（`GhastEliteEntity.NATURAL_CAP`，口径见 `world/LocalSpawnLimit`）。
群系 `old_growth_birch_forest` 的 monster 表权重为 1，单批上限沿用恶魂的 1。
刷怪蛋与刷怪笼不受该名额限制。
掉落为砷铅铁 1 至 4、恶魂之泪 1 至 3、高塔恶魂皮 1 至 4、生恶魂肉 1 至 4、火药 0 至 3，均带抢夺加成。

存在目标时 `requiresCustomPersistence` 为真，避免不主动接近目标而触发原版无动作消失。
脱战后目标超过 100 格被释放，恢复原版消失规则，不长期占用名额。
实体必须保留碰撞；`noPhysics` 会使 `AbstractHurtingProjectile` 无法命中，破坏拨弹机制。
移动沿用原版 `GhastMoveControl` 的直线碰撞预检。
目标距离连续 30 tick 未缩短时，`RandomFloatAroundGoal` 重新选择航点。

| 优先级 | Goal | 职责 |
|---|---|---|
| 4 | `AvoidHazardousFluidGoal` | 避开危险流体，详见 [生物躲避](portal.md#生物躲避) |
| 5 | `RandomFloatAroundGoal` | 在 16 格内选择航点 |
| 7 | `EliteLookGoal` | 无目标时朝向航线，有目标且距离小于 64 格时朝向目标 |
| 7 | `GhastShootGoal` | 蓄力、开火与冷却 |
| 索敌 1 | `NearestAttackableTargetGoal` | 选择范围内玩家 |

`EliteLookGoal` 等价于无法直接引用的原版包私有 `GhastLookGoal`，不可省略朝向更新。
音效使用 `ghast_universal_*`，`GhastVoice` 负责蓄力与喷吐，拨弹另播 `ghast_universal_deflect`。

### 射击与拨弹

大恶魂与恶果共用 `entity/GhastShootGoal` 和 `entity/GhastDeflect`。
目标须在 64 格内且视线可达；蓄力超过 10 tick 时标记喷火，满 20 tick 时发射。
发射后计时置为 −40，经过 40 tick 冷却再蓄力。
`GhastVoice` 播放 `ghast_universal_charge` 与 `ghast_universal_shoot`。
出膛点与每轮发数由调用方传入。

大恶魂每轮同 tick 发射三发，同一出膛点、同一高度。
首发瞄准目标包围盒中心，其余两发仅对瞄准向量的 x、z 分量加 `(rand-rand)×8` 抖动。
`mouthPosition` 位于脚上方 1.9375 格、朝向前方 4.125 格，对应模型 `(0,31,-66)` 像素。
头骨没有俯仰通道，因此竖直出膛高度固定。

`GhastEliteFireball` 不命中其他 `AbstractHurtingProjectile`，不施加原版 6 点直接命中伤害，爆炸威力为 2。
爆炸自行结算 `ghast_elite_explosion` 伤害，该类型加入 `minecraft:bypasses_cooldown`，保证三发均有效。
原版爆炸只处理方块、粒子、音效与击退，实体伤害通过 `shouldDamageEntity` 关闭。
伤害沿用原版公式，但遮挡比为 0 时不结算，也不调用 `Entity#ignoreExplosion`。

火球必须列入 `data/minecraft/tags/entity_type/redirectable_projectile.json`，玩家攻击才会触发 `AIM_DEFLECT`。
`ProjectileImpactEvent` 中取消原命中，避免直接伤害和爆炸，并保留火球。
火球移至本体中心外 7.5 格，再瞄准当前目标；无目标时原路折返。
8 格碰撞箱的半对角线约 6.93 格，偏移必须使火球脱离本体。
同步字段 `DATA_FACE` 使用模型原名 `annoyed` 与 `atack`，分别表示有目标与正在蓄力，不修正拼写。

### 泪雨、召唤与小鬼

每 tick 在本体下半部生成一颗服务端射弹 `entity/GhastEliteTear`，碰撞箱为 0.8×0.8 格。
碰撞箱底部位于粒子位置下方 0.8 格，顶部与粒子位置齐平。
寿命为 60 至 99 tick，随机初速度、重力与阻力沿用暮色森林泪粒子的分布及运算顺序。
射弹对方块碰撞形状和生物执行体积扫掠，以最先接触的目标为准。
方块按物理体积判定；生物的判定体积另在水平方向外扩 `ENTITY_HIT_MARGIN`（0.6 格），竖直方向不外扩。
以宽 0.6 格的玩家为例，判定柱体的直径为 2.6 格；竖直方向仍是泪滴落到身上才算命中。
实际命中生物时造成一次 3 点 `twilightforest:ghast_tear` 伤害，随后结束。
伤害直接来源为泪滴，致伤者为大恶魂；保留正常受击冷却和射弹碰撞事件取消规则。
创造与旁观玩家不拦截泪滴；本体自身、其召唤的小鬼与带 `MINION_TAG` 标记的实体不受伤害，本体不回血。
其余生物一律受伤；原版射弹判定只排除同乘载具的所有者，故本体须在 `canHitEntity` 中显式排除。
命中方块后结束，不爆炸、不点火，也不生成可拾取物品。
伤害不再按区域周期结算，也不检查天空可见性；移动与实际遮挡均可用于躲避。
所有者、已消耗寿命及运动状态随实体保存，读档不会重置寿命，也不会强制加载区块。

`network/GhastEliteTearPayload` 向同维度 512 格内玩家发送状态、碰撞结束或无特效结束消息。
状态包含 UUID、实体 ID、位置、速度、寿命和服务端时间，每 20 tick 补发快照。
视觉消息不依赖实体追踪范围，低客户端视距下仍保留远距离显示路径。
`client/GhastEliteTearParticles` 按统一状态预测，并允许已追踪实体纠正明显的位置偏差。
每个 UUID 只有一个受控粒子；消息校验后在客户端主线程处理，不接受客户端命中上报。
粒子继承暮色森林的图标、白色面片、`quadSize=2.0F` 与 `TERRAIN_SHEET` 渲染。
服务端确认命中后才复用原粒子的 50 颗物品碎片及随机破碎音效，寿命耗尽不产生破碎效果。
身份表在结束、超时、退出世界及换维度时清理，并设有 8192 项容量上限。

首次取得目标时，在本体下方水平半径 3 格的方形区域排入六只 `carminite_ghastling`。
各条目随机延迟 0 至 59 tick，生成时按本体当前位置计算；碰撞时每次抬高 2 格，最多八次。
依次调用 `makeBossMinion`、`finalizeMobSpawn`、`checkSpawnRules(MOB_SUMMONED)`。
随后写入 `MINION_TAG`、本体 UUID、持久标记与跟随 goal，成功加入世界后播放出生动画。
落点经过碰撞检查；有限次重选后仍无安全落点时，不生成该小鬼。
本体永久移除时解散已加载的所属小鬼；暂时卸载不解散。
本体移除时未加载的小鬼不会立即解散，现有存档未记录本体的永久移除状态。

服务端实体刻按 UUID 恢复跟随目标，不强制加载本体所在区块。
旧随从仅在照看范围内存在唯一候选本体时补录归属。
每 20 tick 为 48 格内没有目标的所属小鬼补发本体目标。
`MinionFollowGoal` 以本体为中心、半径 6 格环绕，优先级 4 须高于暮色森林飞行 goal 的 5。
移动目标使用碰撞检查，并在停滞后尝试侧方或上方的短程目标。
暮色森林 `CarminiteGhastling#shouldAttack` 默认拒绝戴雕刻南瓜的玩家。
3.5 格内只要求视线可达，更远还要求玩家注视小鬼，点积阈值为 `1-0.025/距离`。
召唤小鬼带 `dawnduskterminal:elite_minion` 持久数据标记。
`GhastlingShouldAttackMixin` 为该标记跳过注视限制，但仍保留视线要求；自然生成的小鬼不受影响。
Mixin 直接引用暮色森林类型，升级造成签名变化时应在编译期失败。

### 大恶魂的模型

原件为 `geo/ghast_elite.geo.json`、`animations/ghast_elite.animation.json` 与 `textures/entity/ghast_elite.png`。
`parallel0` 驱动触手和四肢的柏林噪声摆动，`parallel1` 是布条与触手的逐帧 `timeline` 程序，无主动画。
滤波器按名称跨帧存储状态，骨骼旋转读取上一帧，绝对枢轴按当前旋转计算，不能替换为无状态函数。
物理按渲染帧而非 tick 积分，模型中的 `first_order(...,0.02)` 与 `0.94×上次目标` 依赖该步长。
`math.sin/cos` 接受角度，欧拉转换采用 ZYX 序，`bone_pivot_abs` 返回 x 不取反的 Bedrock 坐标。
模型表达式已自行处理 x 符号，重复取反会使辅助骨骼矩阵成为反射。
`FnBinding` 用 JOML 重建模型缺失的五个四元数函数，绑定名按词法规则转为小写。
其他绑定与验证流程见 [动画校验](ysm.md#校验)。

### 活盔甲

`entity/LivingArmorEntity` 是本体不可见的 `Monster`，随机穿戴整套护甲并持随机武器。
目标存活、位于正面且距离不超过 3 格，或 60 tick 内受击时举盾；其他情况收盾。
逃跑会清空目标，不能背对对手举盾。

`isBlocking` 要求副手有盾、未被斧头封锁、且不在出手后的 8 tick 窗口。
它不依赖会被原版逐 tick 校验清除的物品使用状态。
正面格挡、穿透箭及 `bypasses_shield` 判断仍交给 `LivingEntity#isDamageSourceBlocked`。
成功格挡窗口内改播 `item.shield.block`，吞掉实体事件 29 防止重复音效，并取消击退。
至少 3 点伤害时按「1+伤害取整」消耗盾耐久；可破盾攻击封锁盾 100 tick。

举盾不能疾跑，移动通过将 `getSpeed()` 乘 0.3 实现，不直接修改移动速度属性。
位移与属性并非线性关系，`gametest/LivingArmorTests#guardSpeedIsAboutTwentyPercentOfWalk` 检查实际比例。
近战、斧头与链锤攻击后 8 tick 内不格挡、不减速，也不显示举盾姿势。
客户端按 `PlayerRenderer#getArmPose` 设置 `ArmPose.BLOCK`。
测试入口为 `gametest/LivingArmorTests`。

## 装备与武器

### 材质与套装

`ModArmorMaterials` 注册绯色钼、苍穹、砷铅铁的钻石级护甲材质与天门松的铁级材质。
试验护甲的材质与维修规格统一见 [047 至 050](experiments.md#047-至-050护甲)。
`ModTiers` 注册四份工具分级，绯色钼仅有护甲。
`ModEquipment` 以 `Map<String,Set>` 管理六套共 54 件装备。
绯色钼套装拼接 `ModItems` 中已有 holder，四件齐全时由 `ScarletMolybdArmorItem#inventoryTick` 续期生命恢复。
装备占位贴图可在 `textures/item/` 与 `textures/models/armor/` 原路径替换，不能顺带改注册 ID。

### 绯色钼的穿戴外观

`client/model/ScarletMolybdenumArmorModel` 使用 twilightextra 的四份专用模型。
四个 `ModelLayerLocation` 按槽位组合成 `HumanoidModel`，非对应部位为空。
`IClientItemExtensions#getHumanoidArmorModel` 将模型交给原版护甲层，姿势由 `copyFrom` 同步。
基准位置为头身 `(0,0,0)`、臂 `(±5,2,0)`、腿 `(±1.9,12,0)`。
`getArmorTexture` 返回 `textures/entities/carmarmort1.png`，尺寸为 64×64，不分内外层。

本套不进入 `#minecraft:trimmable_armor`，加载、网络同步及穿戴时移除外部写入的 `TRIM` 组件。
专用 UV 与原版纹饰布局不兼容，不能只禁止锻造而保留旧组件。
`gametest/EquipmentTests` 验证贴图、不可纹饰与 NBT 往返后的清理。

### 砷铅铁钼反应权杖

`item/CarminiteStaffItem` 按单手近战武器计算，使用时消耗砷铅铁球并发射 `CarminiteBallEntity`。
力量、火矢、冲击、多重、穿透、快速装填沿用来源模组换算，物品加入原版 `bow` 与 `crossbow` 附魔标签。
`CarminiteBallEntity` 继承 `AbstractArrow`，命中后在上方一格生成 `CarminiteFieldEntity`。
反应场是普通实体，存活 75 tick，每 20 tick 对半径 4、高度 ±1.5 的圆柱范围结算伤害。
每 tick 在边缘绘制 12 颗粒子，伤害类型为 `carminite_field`。
`ModParticles` 注册 `particle_carminite_ball`、`particle_carminite_trace` 与 `particle_carminite_effect`。
客户端 provider 位于 `client/CarminiteParticle`。

## 试验物品

`ModExperimentItems` 管理序号和普通物品，具有方块或特殊食物行为的条目由 `ModBlocks`、`ModItems` 配合注册。
`ModCreativeTabs` 负责栏目排序，不以注册先后作为界面顺序。
详细规格统一见 [试验物品与衍生机器](experiments.md)。
加工入口为 `UncraftingResolver`。
持续施放入口为 `FireJetProcess`、`GhastTrapProcess`、`BeetrootProcess` 与 `RequiemProcess`。
065 与 069 共用 `CubeField` 算法及 `CubeFieldMarker` 可视化，保持独立场心集合。
056 的旋律由 `world/Experiment056Melody` 生成，风格表与群系名单在 `world/music/StyleTable`，
音色分档在 `block/entity/InstrumentTier`，规格见 [试验物品与衍生机器](experiments.md) 的演奏方块一节。

## 特殊远程武器附魔

棱镜权杖的力量每级增加主射线伤害 1 点、分叉射线伤害 0.4 点。
快速装填逐级将发射间隔从 30 刻缩短至 27、23、20 刻。

西瓜炮的力量每级增加爆裂伤害 1 点，南瓜炮每级增加直击伤害 2 点。
快速装填每级缩短 4 刻发射间隔，满级为 28 刻。
多重射击在首次发射后的第 1、2 刻各发射一枚追加炮弹。
追加炮弹在准星方向周围半角 8° 的圆锥内独立散布，每次发射均播放音效并产生后坐力。
每轮发射共消耗一份弹药和一次耐久。

血泪的力量每级增加直击伤害 1 点，满级直击为 8 点，溅射为 3 点。
穿透每级允许射弹在落点高度以上多穿过一个实体。
同一射弹对每个穿过的实体只结算一次直击，在终止碰撞时结算溅射。
快速装填与多重射击的合计等级为 0 至 4 级，每 20 刻分别发射 10、12、15、17、20 枚。
血泪与精英恶魂射弹使用的碎片粒子，其宽高均按原尺寸的 50% 绘制。

这些武器的附魔值为 18，均适用耐久和经验修补。

## 火箭机弩

`item/FireworkMachineBowItem` 注册为 `firework_machinebow`，主栏目位于棱镜权杖之后。
按住期间每 `10-2×快速装填等级` tick 发射一轮，最快为 4 tick。
使用原版弩的七参数 `FireworkRocketEntity`，带 `shot_at_angle`，从眼睛下方 0.15 格以速度 1.6 发射。
每轮随机生成烟花形状、颜色、淡出色、拖尾和闪烁，飞行时长为 1 至 3，烟火之心为 1 至 7。
消耗的火箭内容不影响随机结果。

本类不继承 `CrossbowItem`，使用 `UseAnim.NONE`，避免第一人称持续拉弦姿势。
`client/FireworkMachineBowBob` 按出弹节拍调用 `ItemInHandRenderer#itemUsed`，不使用挥手动画或网络包。
弹药先取副手，再查背包；无弹药时拒绝启动，使用中耗尽则 `stopUsingItem`。
多重射击仍只消耗一枚弹药，多出的两发独立偏转 `7度+0至3度随机值`。
耐久为 465，每轮消耗 3 点，先发射再扣耐久；创造模式不扣弹药或耐久。

发射与装填使用 `firework_machinebow_shoot`、`firework_machinebow_draw`。
下轮前向 64 格内发送 `ClientboundStopSoundPacket`，只停止这两条残响。
`firework_machinebow_launch` 不停止，火箭设为静音以防原版发射音重复。
每轮将 `CUSTOM_MODEL_DATA` 在 1 与 2 间切换，选择两张专用贴图。
`releaseUsing` 与 `inventoryTick` 结束时清除组件，`shouldCauseReequipAnimation` 只比较物品与槽位。
不能让贴图变化触发换手动画，否则快速发射会使装备回弹持续叠加。

附魔标签包括 `bow`、`crossbow` 与 `durability`。
`world/MachinebowFireworks` 读取火箭 `NeoForgeData` 中的 `DdtMachinebowRocket`、星数及附魔等级。
原版私有爆炸流程仍负责 5 格距离衰减与视线检测，事件只补充以下修正。

- 外观固定为一颗烟火之心，伤害乘 `(5+2×星数)/7`。
- 力量每级使伤害乘 `1+0.25×等级`，火矢点燃非火焰免疫目标 5 秒。
- 命中前清除 `invulnerableTime`，保证多重射击同 tick 命中均全额生效。
- 冲击通过 `PENDING_PUNCH` 与 `LivingKnockBackEvent` 削减击退，每级减少一半，II 级起为 0。

## 反建器二型（反建场）

`block/AntibuilderType2Block` 与 `block/entity/AntibuilderType2BlockEntity` 提供机器和客户端框线。
`world/AntibuilderType2Field` 保存场心，`mixin/LevelSetBlockReactionMixin` 在 `Level#setBlock` 统一处理变更。
不保存方块快照，只比较原状态与拟写入状态。

`RANGE` 为 1 至 8，边长为 `2×range+1`，默认 17，最小 3。
创造模式右键增大、潜行右键减小，两端封顶；其他模式将交互交给物品放置。
范围调整通过 `AntibuilderType2Block#nextRadius` 计算，actionbar 键为 `block.dawnduskterminal.antibuilder_type2.range`。

`POWERED=true` 时场停用、框线关闭、光照归零，但场心与范围保留。
放置时与邻居更新时都须读取信号，断电当 tick 恢复。
关机机器也不计入相邻机器限制。

### 反应与例外

原状态非空气且非液体、新状态为空气或液体时，视为破坏并替换为 `antibuildblock_type2`。
原状态可替换、新状态为实心方块时，视为放置并恢复原状态。
水流进退及方块自身状态变化不触发反应。
在 `setBlock` 的 HEAD 接管写入并取消原调用，不能只改参数后继续原流程。
反应写入使用 `ThreadLocal` 防重入；其邻居更新仍会发生，但闸内不再次触发反建反应。
仅在服务端判定。

- 破坏反建器家族时恢复原状，家族包括暮色森林反建器与本模组二型。
- 家族成员允许放置，但二型不能紧邻另一台开启的二型，切比雪夫距离不大于 1，包含斜角。
  暮色森林反建器和关机二型不计入相邻限制。
- 每个场只豁免自己的场心，其他场仍可保护该机器。

相距至少两格、互相覆盖的机器可能无法正常拆除，须用命令移走；这是现有规则，不擅自取消。
撤销放置前发送 `LevelEvent.PARTICLES_DESTROY_BLOCK`（2001），使用被放方块状态产生碎片与破坏音。

### 登记、资源与测试

场心按维度、区块分桶，只检查目标区块及相邻区块的 3×3 桶。
最大半径为 8，小于区块边长 16，不能遗漏跨区块候选。
登记覆盖方块放置和移除、方块实体加载和卸载，停服时清空。
查询先检查区块已加载，再核对中心方块与状态，清除幽灵记录，不能主动加载区块。
范围和开关直接读取方块状态，不缓存第二份数值。
框线使用带半径参数的 `CubeFieldMarker`，绘制约定见 [共用登记与可视化](experiments.md#共用登记与可视化)。

机器保留木头音效、10 硬度、6 抗性、10 级光、`SAND` 地图色、`BLOCK` 推动反应与正确工具要求。
机器无战利品，进入 `#minecraft:mineable/pickaxe`。
产物方块无战利品、不遮挡、木头音效、0.3 硬度、2000 抗性，不进入镐子标签。
两个方块都有物品形态，位于主栏目。

机器模型分底座与满亮 cutout 发光层，关机模型只有底座，状态为八档范围与两档电源的 16 个变体。
反建方块模型同构，发光层为 10 级。
面引用的 `#bottom` 等贴图键必须逐项定义，不能用不同名称的键代替。
`gametest/AntibuilderType2Tests` 覆盖反应、家族例外、开关、跨区块范围和模型引用。

## 砷铅铁建造器二型（构建方块）

`block/TowerdevBuilderType2Block` 与 `block/entity/TowerdevBuilderType2BlockEntity` 实现建造器。
产物为 `block/TowerdevBuiltType2Block`，注册 ID 为 `towerdev_built_type2`。
机器为木头音效、10 硬度、6 抗性、`SAND` 地图色、`BLOCK` 推动反应与正确工具要求。
进入镐子标签，运行时发出 4 级光，沿用暮色森林建造器开关音与通电红石粉粒子。

### 生成与进度

状态只有 `active`，由放置时信号与后续邻居更新共同决定，没有超时或格数上限。
每 10 tick 按 16 格内最近的非创造、非观察者玩家视线生成一格。
俯仰角按 90 度一档映射为上、下或水平朝向，目标格必须为空气。
无人或目标被占用时等待，机器仍保持开启。
游标保存上次位置，玩家返回后继续。

再次开机时沿当前方向跳过已有构建方块，两档均计入，从末端继续。
每 tick 最多扫描 `SCAN_PER_TICK` 格，不能一次扫描任意长的旧线路。
未加载区块边界停止，不得由 `setBlock` 隐式加载区块。
断电清空计数与游标；进度不写入存档，重载后从机器位置重新扫描。
生产 ticker 使用四参数入口查询玩家，五参数入口仅供不在世界玩家表中的 GameTest 模拟玩家使用。

### 构建方块

单个方块以 `ON`（序列化名 `on`）区分两档，默认暗档，两档均稳定存在。
硬度 0.3、抗性 2000，挖掘掉落自身，不进入镐子标签。
右键通过六面广度优先搜索翻转相连且同档的区域，一次最多 64 格，斜角不连通。
手持同种方块时返回 `SKIP_DEFAULT_BLOCK_INTERACTION`，让 `BlockItem#useOn` 在点击面邻格放置。
不能返回会继续调用 `useWithoutItem` 的 `PASS_TO_DEFAULT_BLOCK_INTERACTION`，否则会先换档并消耗交互。

绿档无碰撞且可攀爬，暗档正常碰撞。
轮廓始终为完整方块，保证绿档仍能被点击。
攀爬走状态相关的 NeoForge `isLadder`，不能用无法区分状态的标签替代。
原版梯子逻辑使跳跃竖向速度为 +0.2、下落限制为 −0.15。
`skipRendering` 剔除任意两档之间的内部面。

暗转绿使用 `TFSounds.REAPPEAR_BLOCK`，音量 0.3、音高 0.6。
绿转暗使用 `TFSounds.REAPPEAR_POOF`，音量 0.3、音高 0.5。
音源为 `BLOCKS`，每次交互仅在起点播放一声。

机器的开关模型均有满亮 cutout 发光层，物品模型指向关闭状态。
构建方块两档共用 128×128 的 8×8 连接图集，由 `MountedTowerWoodModel` 按 47 格算法重映射。
`DdtClient#wrapTowerdevBuilt` 包装两个变体键。
粒子与物品使用 16×16 的未连接单图，物品为整方块，不能直接引用需要邻居信息的图集模型。
模型六面写入 `block_light=15`、`sky_light=15` 并关闭 `shade`，但方块本身光照为 0。
手持物品透明层还须在客户端设置 `ItemBlockRenderTypes` 的 cutout。
测试入口为 `gametest/TowerdevType2Tests`。

## 装饰画

`data/dawnduskterminal/painting_variant/` 是变体数据的唯一尺寸来源，贴图每 32 像素对应一格。
`ModPaintingVariants.Kind` 将资源键与物品绑定，`GhastPaintingEntity`、`GhastPaintingItem` 分别提供实体与物品。
每件物品只放置对应变体，没有配方；实体类型与变体同名，破坏和中键取得自身物品。

| 变体 | 格数 |
|---|---|
| `painting_ghast_1`、`painting_ghast_3` | 3×2 |
| `painting_ghast_2`、`painting_ghast_4` 至 `painting_ghast_8` | 2×3 |
| `painting_ghast_2_sub` | 1×2 |
| `painting_ghast_9` | 6×4 |

画名仅由语言文件决定，不影响注册 ID。
贴图放在 `textures/painting/`，由原版 `minecraft:paintings` 图集收录并使用原版画渲染器。
物品图标须另存到 `textures/item/`，按长边缩放至 96×96 透明画布。
物品使用 blocks 图集，不能直接引用画图集或 `textures/entity/` 下的贴图。

变体不进入 `#minecraft:painting_variant/placeable`，原版物品不能选中它们。
本模组实体的 `setVariant` 固定自身变体。
`PaintingVariantGuardMixin` 使原版画拒绝本模组变体，覆盖命令或存档手动写入的旁路。
测试入口为 `gametest/PaintingTests`。

## 红篝火

`block/CampCarminiteFireBlock` 使用 `FACING`、`LIT` 与 `WATERLOGGED`，不使用 `SIGNAL_FIRE`。
不能继承会在 codec 中构造回原版类型的 `CampfireBlock`。
点燃使用 NeoForge `FIRESTARTER_LIGHT`，熄灭单独处理 `SHOVEL_DOUSE`。
标签为 `#minecraft:campfires` 与 `#minecraft:mineable/axe`。

`CampCarminiteFireBlockEntity` 独立保存四格食材、逐格进度与时长，支持容器组件、配方查询及冷却。
原版方块实体构造器固定 `BlockEntityType.CAMPFIRE`，不能直接复用。
`client/CampCarminiteFireRenderer` 按原版朝向显示食材。
模型沿用 `template_campfire` 与 `campfire_off`，客户端还须登记 cutout，防止火舌透明像素变黑。

接触伤害与粒子沿用 [砷铅铁火焰](experiments.md#火焰与余烬)，不点燃实体。
余烬竖向初速为 0.2 至 0.25，每 tick 有 10% 概率播放 `block.campfire.crackle`。
战利品表 `campcarminitefire.json` 不限制工具，挖掘掉落自身与未烤完的食材。
测试入口为 `gametest/CampCarminiteFireTests`。

### 消耗度倒转

`world/CampCarminiteFireAura` 按维度登记场心，覆盖方块放置、移除与区块加载、卸载。
查询只检查登记的篝火并核实仍为点亮的本方块，不扫描整个范围，停服时清理。
有效范围为方块中心到玩家的 16 格距离。

`CampCarminiteFireExhaustionMixin` 在 `Player#causeFoodExhaustion` 拦截不大于 1 的正增量并取反。
大于 1 的增量保持原样，直接通过 `FoodData#addExhaustion` 的自然回血消耗不拦截。
消耗度降至 0 时先补 1 点饥饿值，饥饿值已满才补饱和度，再将消耗度设为 4。
必须优先恢复饥饿值，否则无法重新满足原版慢速回血的 18 点与快速回血的 20 点门槛。
`absorb` 在取反时即时结算，`DdtServerEvents#onPlayerTick` 覆盖进入范围时已为 0 的情况。

## 恶魂皮方块

`ModBlocks` 注册两种整方块，`ModItems` 注册同名方块物品，名称使用 `block.` 翻译键。
两者沿用羊毛的 0.8 硬度与音效，无工具要求，战利品表在爆炸存活条件下掉落自身。
物品模型保持 `item/generated` 与皮革图标，不使用方块模型。

`carminite_ghast_leather` 的方块状态模型按位置随机选择六个旋转，不将朝向写入状态或存档。
`carminited_leather` 使用 `block/carminite_leather_connected` 的 8×8 图集。
粒子使用 16×16 的 `block/carminite_leather`，邻居 UV 重映射由 `MountedTowerWoodModel` 提供。
`DdtClient#onModifyBakingResult` 负责包装模型，测试入口为 `gametest/BlockStyleTests`。

## 维度与晨昏线

`ModDimensions.CHRONO` 保存维度资源键。
`world/ChronoLine` 是包含原点与单位法向的 record，拒绝非有限坐标及非单位法向。
配置、存档与网络共用该验证，不能在信任边界省略。
`distance(x,z)` 返回有符号距离，`param(x,z)` 除以最大距离并钳制至 -1 至 1。
`create(random)` 以朝东为基准抖动 ±30 度，再随机翻转 180 度朝西，`normal_override` 可固定法向。
同一世界只生成一条线，玩家共享。

`ChronoLineState` 是存于主世界的 `SavedData`，键为 `dawnduskterminal_chrono_line`。
仅确认文件不存在时创建新数据；文件读取或解码失败时中止启动，不替换方向或覆盖原文件。
`serverLine`、`clientLine` 分别为两端快照，`ChronoLinePayload` 在登录时同步。
正常与异常停服的释放边界见 [服务器会话隔离](development.md#服务器会话隔离)。

## 群系源

`PaletteBiomeSource` 注册为 `dawnduskterminal:palette`。
维度配置使用原版主世界气候表和模组群系标签。
群系源对原版温度噪声叠加晨昏线偏移，其余气候维度直接使用采样值。
深度低于阈值时直接返回天门，其余位置调用原版最近匹配算法。
原版结果按同名路径映射为模组群系。

最终温度超出 [−1, 1] 时使用对应的极温表。
极温表只继承水面、河流、洞穴、蘑菇岛与海岸带，内陆地表由 `PolarBandLayout` 的 16 格铺满，每侧一套。
换个说法，极温表不再是"原版格子换温度轴"，而是"继承条目 + 四轴二分格"。
换表与映射均在群系源内部完成。
参见 [世界生成](worldgen.md#调色板群系源) 和 [群系对照](biomes.md)。

## 世界生成补丁

数据包无法覆盖的原版硬编码由以下 mixin 处理。
识别维度依赖噪声设置的 `default_fluid=portal_fluid`，不得替换该标记。

| Mixin | 职责 |
|---|---|
| `LavaAquiferPaletteMixin` | 将深部岩浆含水层替换为热情的暮光 |
| `PillarsFluidBlockMixin` | 使石柱洞穴保持干燥 |
| `NoiseChunkVeinPaletteMixin` | 通过 `ChronoVeinPalette` 将矿脉花岗岩与凝灰岩替换为赭石与暮光石 |

温度偏移由群系源与 `ChronoTemperature` 完成，不在这些补丁中实现。
废弃矿井由复制的结构实现，不另叠加原版矿井 mixin，详见 [结构与废弃矿井](#结构与废弃矿井)。

## 传送门

| 类 | 职责 |
|---|---|
| `PortalShape`、`PortalBuilder` | 识别水池并建造传送门 |
| `PortalTrigger`、`PortalBlock` | 判断完整门、处理实体接触与孤立方块自愈 |
| `PortalTeleporter` | 即时传送、安全落点与到达门 |
| `PortalState` | 玩家回程维度与坐标附件 |

数值、投料规则、防重入、回程搜索和稳定效果统一见 [传送门与流体](portal.md)。

## 苍穹船

`entity/CanopyBoatEntity` 继承 `Boat`，`item/CanopyBoatItem` 负责放置。
固定 `Boat.Type.BAMBOO`，使用 `RaftModel` 与 `textures/entity/boat/canopy_boat.png` 的 128×64 贴图。
破坏掉落自身，不掉竹筏。
`world/BoatFloatingFluid` 经 NeoForge `canBoatInFluid` 允许水、岩浆与 `portal_fluid` 承载，不包含热情的暮光。
只影响本船，不改变原版或其他模组船。

实体类型须 `fireImmune()`，避免原版岩浆每 tick 点燃 15 秒并造成 4 点伤害而迅速破坏 40 耐久的船。
`PortalBlock#entityInside` 豁免苍穹船乘客，避免包围盒接触液面时仍受伤或被传送。
测试入口为 `gametest/CanopyBoatTests`，配方见 [合成与标签](crafting.md#苍穹船)。

## 流体

`ModFluids` 注册 `portal_fluid`，`ModScorchingTwilight` 注册 `enthu_fluid` 及其方块与容器。
`FluidReactions` 在公共初始化时调用 NeoForge 的 `FluidInteractionRegistry`。
`ScorchingTwilightBlock` 控制热情的暮光接触行为。
`item/CanocanItem` 处理苍穹罐取液及暮色森林绿色状态方块的回收。
绿色窗口分别读取重现方块的 `vanished && active` 与建造方块的 `active`，不等待额外 tick。
成功时发送 `PARTICLES_DESTROY_BLOCK`，以 `removeBlock` 移除且不产生方块掉落，返还一件 `experiment_028`。
其他目标返回 `PASS`，保留普通取液路径；测试入口为 `gametest/CanocanPickupTests`。
反应表、伤害、桶损坏与回收窗口时长统一见 [传送门与流体](portal.md#两种流体)。

## 进度与效果

`BossKind` 定义三个暮色森林 Boss，`BossProgress` 保存击败标记，`BossProgressTracker` 在击杀时写入附件。
`ModAttachments` 的 `boss_progress` 会序列化且 `copyOnDeath`。
Boss 门槛的设计声明与执行链路仍存在未决分歧，不得以删除文档的方式取消要求。
须先击败九头蛇、暮色恶魂或冰雪女王之一的设计要求仍保留，当前建门与传送未读取解锁状态。
恢复或取消门槛仍属 D01 未决决策，见 [使用前必读](../README.md#使用前必读)。

`ModEffects` 注册 `stability`、`compound_erosion` 与兼容保留的 `portal_sickness`。
`StabilityEffect` 是纯标记，由传送门决定作用方向；`CompoundErosionEffect` 执行周期接触伤害。
效果行为见 [稳定效果](portal.md#稳定效果)，药水类型与配方见 [合成与标签](crafting.md#十三-稳定药水的炼药)。
`advancement/LineParamTrigger` 按晨昏线投影参数判定进度。

## 客户端

`DdtClient` 注册模型、颜色、渲染层与事件，流体扩展为 `PortalFluidExtensions`、`ScorchingTwilightFluidExtensions`。
`ChronoFoliageColors` 解析群系 ID，`ChronoPlantTints` 负责纯函数着色。
`HueBandModel` 将坐标色相映射为图集 UV，避免用乘法顶点色覆盖目标色。
`AbstractFairyDianthusBlock`、`FairyDianthusItem` 与 `FairyDianthusFeature` 管理仙灵石竹形状及生成。
`ChronoFreezeFeature` 放置霜层与凝固的苍穹。
上述几何、着色、掉落与环境例外统一见 [世界生成](worldgen.md#仙灵石竹)。

`MountedTowerWoodModel` 提供塔木和衍生方块的连接模型，47 格公式位于 `ConnectedTexture47`。
`CountertopModel` 只重映射黑木台面顶面 8×8 图集，任意台面邻居均可连接。
动画接线及 native 网格所有权分别见 [动画运行时](ysm.md) 与 [native 网格内核](development.md#native-网格内核)。

## Mixin

`dawnduskterminal.mixins.json` 分别声明公共和客户端补丁。
世界生成补丁见 [对应列表](#世界生成补丁)，压制场补丁见 [立方压制场](experiments.md#立方压制场)。
`FluidStatusAccessor` 暴露 `Aquifer.FluidStatus` 的流体类型。
`FeatureSorterMixin` 允许配置控制的特征环，`StructureExclusionMixin` 执行结构白名单。
`LightEngineSkyLightMixin` 将天光上限设为 `ChronoSkyLight.maxSkyLight`。
`MonsterSpawnLightMixin` 把刷怪判定里的压暗量换成 `ChronoSkyLight.localSkyDarken`，天光上限不动。
`BiomeColorsPlantMixin` 将草与树叶取色接入 `ChronoFoliageColors`。
装饰画和红篝火的专用补丁见各自章节。

## 天空

晨昏线复用 `minecraft:overworld` 维度特效，由原版 `LevelRenderer.renderSky` 绘制日月、星空、云与日落光晕。
`ClientLevelTimeOfDayMixin` 按配置将投影参数转换为原版 `timeOfDay`，公式见 [lighting 配置](configuration.md#lighting)。
`LevelRendererSkyAlignMixin` 在两处 `pushPose` 后追加绕世界 Y 轴旋转，使日月轨道和光晕对齐晨昏线法向。
维度类型中的 `fixed_time` 仅影响服务端，客户端天空不读取它。
`ClientLevelSkyColorMixin` 将天空颜色乘 0.75，避免极昼浅色天空上的加色太阳不可辨识，并降低雾色过曝。
常数位于该 mixin，减小会使画面变暗。

野生空置域的雾由 `WildVoidFog` 接管，但它只调视距：对相机周围 ±24 格的群系加权求"壁壳占比"，
按占比把远面从原版视距收到 8~64 格；`t` 为 0 时完全不接管。
雾色与天穹色不另设覆盖，交给原版对群系雾色/天穹色的高斯采样——壳内为纯黑，混合本身就会平滑过渡。
按格二值判定并直接写死雾色与远面会一步跳变，这条路径已删除。

## 事件

`server/DdtServerEvents` 挂载 `NeoForge.EVENT_BUS`。
启动时加载晨昏线并检查结构白名单，登录时确保快照可用并发送 `ChronoLinePayload`。
玩家 tick 每 10 tick 扫描附近投料，并执行维度进度与红篝火结算。
实体 tick 接入 `ChronoRain`，规则见 [雨天](weather.md)。
服务端 tick 推进持续物品过程与弦生成，击杀事件记录 Boss 进度，物品交互拦截原版桶。
停服时清理过程与场心，晨昏线和容量快照的释放须满足 [会话隔离](development.md#服务器会话隔离) 条件。

## 结构与废弃矿井

`StructureExclusions` 是唯一结构白名单，`UNMAPPED` 与 `LANDMARKS` 只供日志使用。
启动时校验引用，缺失时记录日志。
`ModStructures` 注册 `dawnduskterminal:grid` 与 `dawnduskterminal:mineshaft`。
矿井件类型为 `mineshaft_room`、`mineshaft_corridor`、`mineshaft_crossing` 与 `mineshaft_stairs`。
必须注册件类型，否则既有区块中的结构无法反序列化。

巨型暮色橡树的竖井件类型是 `hollow_tree_shaft`（`HollowTreeShaftPiece`）。
它挂在暮色森林的结构 `twilightforest:hollow_tree` 上，由 `HollowTreeShaftMixin` 在件列表算完时补进去，
规则见 [树下的竖井](worldgen.md#树下的竖井)。

`GridStructure` 生成屋群，`GridFrame` 规划布局，模板与资源代次的关系见 [模板与结构检查](development.md#模板与结构检查)。
`ChronoMineshaftStructure` 与 `ChronoMineshaftPieces` 对应原版 1.21.1 矿井实现。
`ChronoMineshaftWoods` 决定四套暮色森林木材及地表群系选择。
布局、模板尺寸、支撑边界、处理器序列化和存档兼容要求统一见 [世界生成](worldgen.md#结构)。

## 已知遗留

`portal_sickness` 保留注册但不再施加，方向由 `stability` 决定。
`portal.cooldown_ticks` 与 `portal.entity_debuff` 保留用于兼容既有配置，当前没有读取方。
语言键 `death.attack.dawnduskterminal.portal` 与 `message.dawnduskterminal.searching` 当前未使用。
删除注册、配置键或存档字段须单独评估兼容性，不随文档精简实施。
