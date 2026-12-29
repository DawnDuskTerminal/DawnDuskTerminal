# 武器与手持工具

[返回模块入口](README.md)

036、037、038、040、041 与 047 至 050 的符文装卸及效果见[高塔装备的多功能槽位](upgrades.md)。

## 032、033：突刺长矛

两件物品共用 `item/ThrustSpearItem`，使用 `UseAnim.BOW` 与 72000 tick 的持续使用时间。
不改变 FOV，因为原版缩放仅识别 `Items.BOW`。
每 10 tick 选择一个目标：位于 `entity_interaction_range` 内、视线两侧各 30 度以内、视线可达。
多个目标中选择与视线垂直距离最小者，造成 1 点 `minecraft:sweet_berry_bush` 伤害并播放对应受伤音。
该类型正常受护甲减伤且不击退，保留原版无敌帧，不另加描述或死亡信息。
两支长矛的耐久均为 250，突刺或普通近战命中消耗 1 点耐久，可接受耐久与经验修补。

物品模型必须显式配置弓式 `display`，不能直接套用 `item/generated` 或 `item/handheld` 的默认变换。
第三人称旋转为 `[-80,260,-40]` 与 `[-80,-280,40]`，位移为 `[-1,-2,2.5]`。
第一人称使用 generated 的变换。

## 027：红石绘点笔

`item/Experiment027Item` 的使用时间为 72000 tick，每 tick 在服务端生成一个粒子。
落点使用 `Player#pick(blockInteractionRange, 1.0F, false)`，按方块轮廓射线检测。
粒子位置沿命中面法线偏移 0.02 格；未命中或超过方块交互距离时不生成。
默认方块交互距离为 4.5 格。

`modules/experiment/client/Experiment027Particle` 使用 `minecraft:generic_4`，红色按原版粉尘算法取值。
尺寸为原版红石粒子的 0.5 倍基准，原版基准值为 0.75。
初速和重力均为 0，无物理碰撞，寿命固定 1200 tick，即 60 秒。
独立粒子类型避免原版 `DustParticleBase` 的固定寿命与缩放限制。
测试入口为 `gametest/Experiment027Tests`。

## 060：金探针

`item/Experiment060Item#probe` 从使用者正下方开始向下扫描，先找到石头类，再跳过石头类与沙土类。
第一个不属于两类的方块即为结果，以 actionbar 显示方块本地化名称并消耗 1 点耐久。
未找到石头或扫描至 `getMinBuildHeight()` 仍无结果时，只显示「下方没有东西」，不消耗耐久。
耐久为 256。

石头类为基岩、粉砂岩、`#minecraft:base_stone_overworld` 与 `#minecraft:base_stone_nether`。
基岩与粉砂岩只在代码中判定，不能加入基础石头标签，否则会成为矿脉替换目标。
沙土类为 `#minecraft:dirt` 与 `#minecraft:sand`，包含本模组通过数据包追加的岩石、土与沙。
矿石、砂砾、冰霜、流体与空气均可成为结果。
消息键为 `message.dawnduskterminal.experiment_060.found` 及同名 `_nothing`。
测试入口为 `gametest/Experiment060Tests`。

## 043：手持喷火器

`item/FireJetProcess` 将暮色森林封装喷火器的时序沿使用者视线执行。
单击启动，由 `DdtServerEvents` 的 `ServerTickEvent.Post` 推进，不使用 `startUsingItem`。
枪口在眼睛前方 1 格，每 tick 更新位置与朝向；死亡、下线或换维度时停止。
松手不停止；启动手换为其他物品时，改为从脚下向上喷射并可伤害使用者，换回后恢复视线喷射。
同一施放者不能叠加第二段过程。

预热在第 20、40、60 tick 各生成 8 颗 `LAVA` 并播放 `block.lava.pop`，第 80 tick 进入喷火。
启动及喷火首 tick 播放 `block.comparator.click`，音量 0.3、音高 0.6。
喷火共 61 tick，每 2 tick 生成一颗大烟和五路火焰，每 4 tick 播放 `entity.ghast.shoot`。
中心火焰沿轴初速 0.75，四侧各偏移 1 格并带 0.05 的向心分量。
伤害沿轴长 14 格、半径 2 格，每 5 tick 结算 4 点并点燃 300 tick，不检查遮挡。
正常喷射排除施放者与 `modules/creature/entity/GhastKin` 同族，火焰免疫实体不受伤害。
同族范围见下一节。

耐久为 64，每次启动消耗 1 点。
基础启动间隔为 201 刻，由 141 刻的喷射过程和 60 刻的恢复期组成。
快速装填每级缩短 20 刻恢复期，满级启动间隔为 141 刻。
火矢与火焰附加的合计等级上限为 3，每级增加喷射伤害 1 点，点燃时间延长 20 刻。
炽焰反制在第 20、40、60 刻对近战范围内的敌怪造成两倍于附魔等级的火焰伤害。
每次触发时，从施放者腰部周围向外发射一圈火焰粒子。
`experiment_043` 伤害类型进入 `no_knockback`、`is_fire`、`ignites_armor_stands` 与 `bypasses_cooldown`。
独立伤害节拍必须绕过无敌帧，死亡键为 `death.attack.experiment_043`。
`JetFlameParticleOptions` 发送初速，`modules/experiment/client/JetFlameParticle` 使用原版五倍尺寸。
粒子寿命为 12 至 44 tick，逐 tick 速度乘 0.96，尺寸最终缩至一半。
测试入口为 `gametest/Experiment043Tests`。

## 066：恶魂陷阱书

`item/GhastTrapProcess` 将恶魂陷阱改为无需充能、随视线移动的走廊场。
场心在眼睛前方 1 格；目标包围盒中心投影视线轴后，轴向须在 0 至 16 格内。
两条横轴距离均不超过 4 格加目标包围盒半径。
每 tick 施加 `(场心 - 目标位置) × 0.1` 的牵引，不设速度上限。

场影响活体与掉落物，后者只受牵引。
排除施放者、观察者与 `modules/creature/entity/GhastKin` 同族。
同族包括本模组两种恶魂与暮色森林的 `carminite_ghastling`，玩家之间不因此免伤。
过程接受 `LivingEntity` 施放者，怪物可直接调用 `start`；同一施放者不能叠加第二个场。

每 tick 尝试 7 点伤害，保留原版无敌帧，120 tick 内形成约 12 次有效伤害。
伤害类型 `experiment_066` 只加入 `no_knockback`，不加入 `bypasses_cooldown`，以免改变节拍。
命中暮色恶魂前，`item/UrGhastPhaseSuppressor` 调用 `setInTantrum(false)` 与 `resetDamageUntilNextPhase()`。
其相位内伤害除以 10 的规则不能靠伤害类型标签消除，必须保留直接类型化调用。

每 tick 发出五颗 `twilightforest:ghast_trap`，令 `vx=cos(counter/10)×2.5`、`vy=20`、`vz=sin(counter/10)×2.5`。
五组偏移为 `(vx,vy,vz)`、`(-vx,vy,-vz)`、`(-vx,vy/2,vz)`。
其余两组为 `(vx/2,vy/4,vz/2)` 与 `(-vx/2,vy/4,-vz/2)`。
将三轴分别映射为右轴、视线轴与上轴，使粒子沿视线收向施放者。
服务端发送粒子时 `count=0`，保留原始偏移速度，不引入随机。
`counter>100` 后每 4 tick 补一颗 `huge_smoke`，偏移为 `(cos×0.05,0.25,sin×0.05)`。

音效为 `TFSounds` 的 `warmup`、`on` 与 `spindown`，依次覆盖 0 至 29、30 至 79、80 tick 以后。
音源为 `BLOCKS`，音量 1、音高 4，随场心移动。
过程由服务端 tick 推进，死亡或换维度时停止。
耐久为 64，每次启动消耗 1 点。
基础启动间隔为 180 刻，由 120 刻的施放过程和 60 刻的恢复期组成。
快速装填每级缩短 10 刻恢复期，满级启动间隔为 150 刻。
测试入口为 `gametest/Experiment066Tests`。

## 045：盾

`item/Experiment045Item` 继承 `ShieldItem`，耐久为 336，其他格挡与木板维修规则沿用原版。
物品使用 `minecraft:builtin/entity`，客户端须为它单独注册 `blocking` 谓词及对应模型变换。
`modules/experiment/client/Experiment045ShieldRenderer` 经 `IClientItemExtensions` 提供原版 `ShieldModel` 几何。
无图案时使用 `item/experiment_045_nopattern`。
有图案或底色时使用 `item/experiment_045_base`，由 `BannerRenderer#renderPatterns` 叠加旗面。

发光层 `item/experiment_045_glow` 使用 `entityTranslucentEmissive`。
其固定渲染缓冲必须晚于原版相关缓冲登记，保证在本体与旗面之后绘制。
三张贴图均放在 `textures/item/`，`Material` 引用 blocks 图集。
测试入口为 `gametest/Experiment045Tests`。

## 047 至 050：护甲

四件 `item/ExperimentArmorItem` 依次为头盔、胸甲、护腿与靴子。
`ModArmorMaterials#EXPERIMENT_ARMOR` 的护甲值为 2/6/5/2，总计 15。
每件韧性 2，附魔值 9，耐久倍率 15。
砷铅铁锭、绯红钼锭或䤧锭中任意一种即可维修，不要求同时提供。
原装护甲贴图为 `textures/entities/experiment_armor.png`。
强化时，`TowerArmorBase` 为物品图标提供完整的塔木底稿，并按原件的甲片范围还原穿戴模型的木纹。
`TowerArmorIcons` 与 `TowerArmorPattern` 分别绘制物品图标与穿戴模型的纹饰，纹饰可超出木甲边缘。
本套不进入 `#minecraft:trimmable_armor`，`verifyComponentsAfterLoad` 清除外部写入的 `TRIM`。
纹饰 UV 与本套 64×64 几何不兼容，不能只禁止锻造而保留旧组件。

`modules/experiment/client/model/ExperimentArmorModel` 将 Bedrock 1.12.0 几何拆为四个槽位的 `LayerDefinition`。
头、躯干与双臂、双腿、双脚分别归入对应槽位，上臂倾角为 22.5°，脚背斜片为 ±90°。
转换时枢轴取 `(px,24-py,pz)`，方块最小角取 `(bx-px,py-by-sy,bz-pz)`。
带旋转的立方体拆为子 `ModelPart`，旋转符号不得取反。
基准位置与玩家模型一致：头身 `(0,0,0)`、臂 `(±5,2,0)`、腿 `(±1.9,12,0)`。
姿势与可见性由 `getGenericArmorModel` 的 `copyModelProperties` 同步。

`mixin/ExperimentArmorGlowMixin` 在每个槽位 `renderArmorPiece` 的 TAIL 重绘同一几何。
原装发光图为 `textures/entities/experiment_armor_glow.png`，强化后由对应纹样的亮色生成发光层。
两者均使用 `FULL_BRIGHT` 光照。
渲染类型必须同本体使用 `armorCutoutNoCull`，保留 `VIEW_OFFSET_Z_LAYERING` 的 0.99975586 偏移。
深度相同且后绘制时 `LEQUAL` 才能显示发光层，不能换用无偏移的实体自发光类型。
透明像素仍按 alpha 小于 0.1 裁剪。
测试入口为 `gametest/Experiment047Tests`。

## 057：刀与飞刃

`item/Experiment057Item` 面板为伤害 8、攻速 1.6，附魔值 15，耐久 64。
每次发射或普通近战命中消耗 1 点耐久，基础发射间隔为 40 刻，不设置工具等级。
快速装填逐级将发射间隔缩短至 33、27、20 刻。
力量每级提高飞刃速度 2% 和每刻最大转角 8%。
属性修饰符使用原版 `BASE_ATTACK_DAMAGE_ID` 与 `BASE_ATTACK_SPEED_ID`，使提示显示面板总值。
加入 `#minecraft:swords` 后可接受近战附魔、耐久与经验修补。

`modules/experiment/entity/Experiment057BladeEntity` 继承 `ThrowableProjectile`，关闭重力并每 tick 恢复速度大小，抵消 0.99 阻力。
初始方向位于视线前方 30 度以内，初速为 1.2 至 1.8 格/tick，寿命为 160 tick。
CLOS 制导以发射者眼睛射线为基准，目标点取弹体垂足沿射线向前 6 格处。
每 tick 最多转向 6 度，发射者死亡或离线后沿当前方向直飞。

撞击方块时作法向反射，叠加 12% 随机偏转，沿法线偏移 0.05 格后继续飞行。
服务端生成 32 颗红石粒子，并按该方块 `SoundType` 播放破坏音。
不调用 `super.onHitBlock`，避免每次反射都触发钟、靶子等方块的投掷物交互。

命中活物时现读发射者 `ATTACK_DAMAGE`，经 `CommonHooks#fireCriticalHit` 结算暴击。
基础倍率为 1.5，发射者下落时按原版近战条件再乘 1.5，但不检查致盲与疾跑。
之后按发射时的物品附魔增加伤害，锋利每级另加 1 点飞刃伤害。
命中会播放暴击音与 12 颗 `crit` 粒子，弹体方向反转且寿命减少 80 tick；可命中发射者。
发射者不接收附近音效广播，改收按距离补偿的独立声音包，目标响度为 0.8。
补偿音量为 `距离 / (16 × (1 - 0.8))`，只扩展听距，实际响度仍受引擎上限约束。
每 2 tick 播放挥砍音并生成 `sweep_attack`，寿命耗尽时生成红石粒子后消失。

飞刃的原件位于 `ysm/experiment_057_blade/`。
`Experiment057BladeYsm` 绑定 `models/main.json`、`animations/main.animation.json` 与 `textures/main.png`。
几何的 `spin1` 为 12 单位厚板，`spin2` 为 24 单位薄片，仅上下两面有 UV。
片段 `parallel0` 使两根骨骼反向旋转，每圈 0.48 秒，贴图为 64×64。
`Experiment057BladeRenderer` 继承 `YsmProjectileRenderer`，默认使用全亮光照与透明裁剪。
飞刃和博览轮均支持[统一模型包命令](../../development/ysm/model-packs.md#模型包切换)。
`gametest/Experiment057Tests` 使用 `dawnduskterminal057` 命名空间。

## 博览之环

按下攻击键（默认左键）时，博览之环立即出手，每 10 刻（0.5 秒）环绕玩家一周。
主手为空时，攻击键也可投出副手的博览之环。
按住攻击键满 4 刻后，同一枚飞轮连续环绕，松开后完成当前一圈并回到掌心。
按住使用键（默认右键）立即收回飞轮，将轮面竖立在身前，按原版盾牌规则格挡正面攻击。
格挡在举盾 5 刻后生效，松开使用键后解除。
第一人称下，盾面随持盾手臂显示在视野左下方或右下方，保留原版手部晃动。
第三人称下，轮心从眼睛沿准星射线前移 0.88 格，轮面始终垂直于视线。

椭圆随玩家移动，中心沿视线前移 1.05 格，长半轴为 2.1 格。
每圈随机选择 0.94 至 1.14 格的短半轴和相对屏幕水平线的滚转角（−15° 至 15°）。
第三刻轮心经过准星射线，最远到达身前约 3.15 格，第八刻轮缘贴近玩家背部。
连续环绕时，飞轮经过背部顶点后根据玩家当前朝向和俯仰角确定下一圈的轨道。
轮面、接触判定与余烬使用相同的朝向、俯仰角和滚转角。
飞行时每刻生成 3 颗小型砷铅铁余烬（`particle_expowheel_ring_ember`）。
单击使用 `expowheel_ring`，取自 `expowheel_ambient` 的前两秒，第二秒线性淡出。
连续环绕时播放原有的 `expowheel_ambient`，每遍约 200 刻。
第 180 刻排入下一遍，使素材的淡出段和淡入段重叠约 1 秒。
飞轮回收时停止所有仍在播放的持续音。
每刻检测飞轮扫过的区域，对每个接触的活体造成一次基础值为 4 点的玩家近战伤害。
此伤害绕过受击冷却，保留护甲减伤、玩家间伤害限制与射弹碰撞事件。
投掷者不受伤害，物品始终保留在原槽位。

博览之环的附魔值为 15，使用原版 `enchantable/sword` 和 `enchantable/sharp_weapon` 标签。
可接受锋利、亡灵杀手、节肢杀手、击退、火焰附加、抢夺和横扫之刃。
接触伤害、击退与命中效果使用投掷时的物品副本，换手不改变这些效果。

物品栏使用 16×16 的 `expowheel_ring.png`。
手持、飞行与格挡均使用 `ExpowheelYsm.MAIN` 的模型和动画。
手持时按高塔恶魂手掌与轮轴的相对位置放置，左手镜像显示，飞行或格挡时隐藏对应的手持模型。

## 博览轮舞

`item/ExpowheelFleshbookItem` 发射 `modules/experiment/entity/ExpowheelEntity`，图标为 `expowheel_fleshbook.png`。
耐久为 64，每发消耗 1 点，附魔值为 15，基础发射间隔为 30 刻。
快速装填逐级将发射间隔缩短至 27、23、20 刻。
力量每级提高飞轮速度 2% 和每刻最大转角 8%。
以下表格只列相对 057 的差异，其余投掷物运动骨架与方块反射约束沿用上一节。

| 项目 | 博览轮舞 |
|---|---|
| 寿命 | 120 tick |
| 速度与最大转角 | 1.9 至 2.1 格/tick，每 tick 24 度，转弯半径约 4.5 至 5.0 格 |
| 命中活物 | 基础投掷伤害为 10 点，锋利每级增加 1 点，命中后继续飞行 |
| 发射者 | 不受自身弹体伤害，弹体出生于眼睛前方 0.6 格 |
| 方块命中 | 只播放方块破坏音，不生成碰撞粒子 |

每 tick 按以下优先级重新选择目标，只接受 `Enemy`。

1. 发射者视线两侧各 20 度内最近的可见敌怪，不设距离上限。
   128 格方盒只用于访问已加载实体，不能解释为设计距离上限。
2. 弹体周围 24 格与发射者周围 24 格的并集内，按两种距离的较小值选择最近敌怪。
3. 无目标时使用 057 的 CLOS 制导。

前两档分别从发射者眼睛、弹体位置进行 `ClipContext.Block.COLLIDER` 遮挡判定。
目标方向取包围盒中心，仍受最大转角限制。
第一档目标变化时沿发射者至目标连线生成 `ENCHANT`，间隔 0.3 格，数量限制为 12 至 48。
偏移与速度参数必须为 0，避免原版附魔粒子的落点偏移破坏连线。

沿途每 tick 在碰撞箱内部圆盘生成 8 颗 `particle_carminite_ember`。
水平半径为箱宽的一半，竖向覆盖箱高；初速竖向为 0.2 至 0.25，横向抖动为 0.01。
这些粒子由各客户端本地生成。
寿命结束由服务端发送 `ExpowheelBurstPayload`，避免弹体提前离开跟踪范围而丢失效果。
爆裂环为 24 颗 `particle_carminite_ring`，半径 1，速度为弹体速度的 0.3 倍加径向 0.6，摩擦 0.8。
同时以音量 4 播放 `entity.wind_charge.wind_burst`，听距与 64 格粒子范围一致。

发射音为 `expowheel_shoot`。
`modules/experiment/client/ExpowheelSoundInstance` 使 `expowheel_ambient` 跟随弹体，不循环、不额外淡出。
素材长 9.98 秒，实例在 120 tick 或弹体移除时停止。
使用 `Attenuation.NONE`，自行按监听者距离在 48 格内线性衰减。

`ExpowheelYsm` 绑定 `ysm/expowheel/` 下的 `models/main.json` 与 `animations/main.animation.json`。
`parallel0` 由 Molang 驱动且无固定时长，按循环处理。
贴图复用 `ysm/tower_ghast/textures/ghast.png`，几何贴图尺寸为 256。
`ExpowheelRenderer` 继承 `YsmProjectileRenderer`，默认使用全亮光照与透明裁剪。
碰撞箱宽 2 格、高 0.5 格，与扁平轮状外观对应。
`gametest/ExpowheelTests` 使用独立命名空间 `dawnduskterminalexpo`，不得与默认批次同进程运行。
不限距离的锥形索敌会受其他场地敌怪影响。
