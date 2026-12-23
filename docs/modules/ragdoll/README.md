# 生物死亡布娃娃物理选型

[返回模块文档](../README.md)

求解引擎固定为纯 Java 的 Frostfleee，支持服务端与客户端两种求解端，不可切换。
单引擎最终快照在 Linux x86_64（glibc）通过双端全部 28 项，其余四平台仍待验 112 项。
Frostfleee 后端复用 [Frostfleee Library Modules][lib] 的物理包，项目自行实现骨架与世界接口。
研究基线为 `a85a944374719ba90e5e9cef72d249b6e1277ed8`。
`com.dawnduskterminal.frostfleee.physics` 在上游基础上调整世界步进，增加胶囊碰撞、万向节、环形关节和铰链摩擦。
许可证随模组打包至 `META-INF/licenses/frostfleee-physics.txt`。
上游测试副本位于 `tools/ragdoll/`，未纳入运行时类路径。

## 当前实现

### 服务端权威路径

`RagdollPhysicsWorld` 每个维度维护一个物理世界，活动时每刻推进 3 步，每步 1/60 秒。
同一维度的遗体共用一个场景并彼此碰撞。
`RagdollCorpseEntity` 在首次步进前发布初姿，活动时通过 `SynchedEntityData` 每 2 刻同步，休眠时另发终态。
客户端收到帧后按最近两帧插值渲染，服务端与客户端都不对同一具尸体运行两套模拟。
服务端碰撞形状取刚体实时姿态，客户端碰撞形状取最近同步姿态。
玩家阻挡、推动、站立支撑与尸体间接触由 `RagdollPhysicsWorld` 与 `RagdollCollision` 实现。
推压时，求解器按分段至地形的实际间隙限制法向冲量，避免持续将尸体压入墙体。
分段碰撞形状由 `RagdollCollisionShape` 构造，移动与输入由四个 ragdoll mixin 接管。
前者按两端穿透深度判定接触：相切不算接触，只有移动加深穿透才阻挡。
模型本就画在一起的段对由骨架声明为可嵌入，求解器只记下初始重叠深度，分开后恢复互碰。
其中三个为 `RagdollEntityMoveMixin`、`RagdollEntityGetterMixin` 与 `RagdollServerInputMixin`。
客户端输入由 `RagdollLocalPlayerInputMixin` 接管。
配置文件为 `dawnduskterminal.ragdoll.mixins.json`，由 `neoforge.mods.toml` 声明，随正式 jar 分发。
服务端每刻更新附近地形，休眠遗体附近的方块变化会唤醒接触中的尸体。
每个维度正常死亡最多保留 8 具服务端尸体，待结算死亡与现有尸体合计不超过该上限。
尸体默认寿命 25 秒，`/ddt ragdoll lifetime` 可在当前服务端会话内修改，`-1` 表示不自然到期。
调试指令投放不受上述 8 具上限约束。

### 骨架与实体

本模组 11 个生物注册 ID 对应 12 种 `Kind`，加上两种僵尸共 14 种，Frostfleee 双端均已接入，详见[矩阵][matrix]。
标准尺寸的成年 `minecraft:zombie` 与 `twilightforest:loyal_zombie` 复用活体盔甲的十段骨架。
两种僵尸均接入双端的真实死亡路径，不扩展指令投放或其他实体变体。
两端按同一外观编号区分活体盔甲、两种僵尸与僵尸的惯用手，长期保存也沿用此编号。
客户端使用原版僵尸模型与贴图，对暮色森林忠诚僵尸沿用其模型的着色规则。
尸体在死亡事件阶段同步主手与副手 `ItemStack`（含附魔等组件），生成时随初始同步发送一次；物品只供渲染，不改变掉落。
森林游侠按手部定位骨渲染双手物品，精英恶魂没有手部挂点，不显示手持物。
活体盔甲及两种僵尸沿肘、膝切分原版模型与护甲，插值切口纹理坐标，手持物跟随前臂。
`RagdollRig` 继续定义客户端 `DeathRagdoll` 的骨架，人形结构改编自上游 `TestRagdolls.humanoid`。
森林游侠和测试恶魂使用十个刚体，虚像与活盔甲使用六个刚体。
精英恶魂和恶果使用主体与多段触须，母体使用 35 段长肢骨架，无人机使用独立的 19 段模型。
母体逐段采集长肢附近的地形，未绑定的可见骨骼跟随最近的已绑定祖先或根段。
恶魂史莱姆和幼体各用一个头部刚体，前者以整数外观保存尺寸，指令投放默认为 2。
尺寸 1 至 127 均可解码；超过 24 时地形扫描超出预算，保留原版死亡与原始存档，不缩小模型。
弦的八个或十二个碰撞节点构成闭环，渲染时按相邻节点重新计算每段的长度与方向。
布娃娃使用独立的绑定姿势，继承可见性和缩放，停止生前及死亡片段的求值。
躯干决定模型整体变换，子段旋转由父刚体逆旋转和子刚体世界旋转计算，保留原模型枢轴。
客户端的 `RagdollPoofMixin` 仅在同源服务端遗体可绘制或本地遗体已接管时拦截原版白烟。
本地试放因地形或已有遗体受阻时保留原死亡表现与白烟，不移除已有遗体。
本地遗体通常在第 200 刻消散；仍在运动的飞行恶魂遗体可保留至休眠，最迟在第 600 刻消散。
精英恶魂、恶果、测试恶魂、母体、无人机和幼体保留初速度，以 50% 重力缓降，运动时由客户端释放红石粒子。
悬浮遗体统一使用 0.9 的线性阻尼和 1.4 的角阻尼；地面史莱姆不缓降，分裂或存活转换不额外生成遗体。

### 指令与交互

`/ddt ragdoll` 随正式版注册，要求权限等级不低于 2；原 `/ddt corpse` 已并入该指令，不保留别名。
`/ddt ragdoll mode client|server|off` 选择求解端或关闭模拟，默认求解端为 `server`。
`/ddt ragdoll status` 显示当前模式与 Frostfleee 可用性，`/ddt ragdoll help` 列出全部中文用法。
`/ddt ragdoll spawn <entity> <count>` 在服务端模式投放 1 至 64 具遗体，不接受上述两种僵尸。
弦的大骨架不再由指令投放。
投放基点为执行者水平朝向前方 3 格的表面，向下最多搜索 8 格，找不到时退回玩家位置上方。
`/ddt ragdoll lifetime <seconds>` 设置本次会话内已有与后续遗体的寿命，参数为 `-1` 或正整数。
`/ddt ragdoll persist <target> <true|false>` 设置长期保存，`count` 显示总数、待投放数、寿命、保存记录数与各维度明细。
**`/ddt ragdoll clear` 不可撤销。**
该子命令清除所有维度的全部遗体、待投放请求与全部保存记录，包括尚未恢复的记录。
投放队列每刻在每个维度处理一项，未处理请求上限为 256，单次请求上限为 64。
指令投放不触发真实生物死亡或掉落，不生成经验与战利品；活体盔甲投放附带铁木盔甲四件。
维度卸载、服务端启动与停服时会清理待投放队列。
按住主手空手的右键即可拖拽服务端遗体，按下时选定分段并持续拖拽，松开即停止；左键遗体沿视线方向推动命中分段。
拖拽期间仅本地客户端为自己绘制所拖分段的线框，该段全过程中保持固定。
恶魂系的线框与实体拾取盒按渲染几何占位绘制，物理碰撞形状仍用骨架尺寸，偏差依据见 `RagdollDisplayGeometry`。
分段按准星选取：质心距眼睛不超过 5 格、到视线垂距不超过 1.0 格，取与视线夹角最小者。
两项操作不需要命令权限，只要求执行者存活、非旁观、与遗体同维度且视线数值有效。
服务端每个子步复核身份与距离；目标点在视线前方 2.5 格，冲量受限，不能改写分段姿态。
每人同时只能拖动一段，多人可各拖不同段；断线、跨维度、旁观、超 12 格或遗体销毁时停止，关系不写入存档。
拖动速度预算为 6.0 格每秒，抓取距离仍为 5 格，拖拽中超过 12 格才松手；左键推动上限 5.0 格每秒，冷却 5 刻。
拖动按临界阻尼弹簧跟随：每子步按 `m·ω²·位移 − 2·ω·m·速度` 施加力，ω 取 20 rad/s，位移限幅到 0.6 格。
被拖遗体的摩擦在拖拽期间由 0.8 降至 0.15，松开、超距或销毁时恢复。
拖动每刻一次心跳，连续 5 刻无心跳即松开。

### 模式与求解端选择

`RagdollSettings` 在主世界的 `dawnduskterminal_ragdoll` 中只以字符串键 `mode` 保存选择。
正式环境的新存档及缺少有效 `mode` 的旧存档均采用 `server`；已显式存为 `client` 的存档仍按原值执行。
旧存档的 `engine` 字段在读取时忽略；`server` 不等同于 `off`。
`off` 关闭新死亡事件的模拟；重新启用 `client` 或 `server` 时仍须通过 Frostfleee 的校验。

服务端求解端须通过建场和步进检查，客户端求解端须有玩家在线且所有客户端均报告可用。
客户端检测到模组 ID 包含 `ragdoll` 或等于 `physicsmod`、`physics_mod` 时禁用本地模拟。
待结算死亡、现存服务端遗体、投放队列或本地票据与目标求解端冲突时，即使只换端也拒绝切换。
每个维度只维护一个服务端物理世界。
`/ddt ragdoll mode off` 不清除旧状态，重新启用仍须校验；应等待结算和遗体到期，客户端会话超时后可重连。
模式与求解端不匹配时拒绝设置；引擎不可用或骨架不受支持时保留原死亡表现，不自动改用其他求解端。

### 死亡通知与客户端会话

`ModNetwork` 用 `versioned("6")` 注册以下六种布娃娃载荷，不沿用注册器的默认版本 `1`。

- 服务端在登录、跨维度或清除遗体时下发 `Probe`，包含会话 UUID、维度与清除标志。
  客户端通过 `Report` 回传会话 UUID 及 Frostfleee 可用性。
- `DeathMotionPayload` 依次发送实体编号、实体 UUID、位置、有效速度、维度、实际路径 `mode` 与可空的求解引擎。
  仅 `client` 路径追加会话 UUID 与该连接的票据 UUID；`off` 路径不指定引擎，服务端路径仅在遗体加入世界后发送通知。
- 本地模拟结束或试放遭拒时，客户端通过 `Finished` 回传会话 UUID、票据 UUID 与失败标志。
  正常的试放拒绝不计作求解器故障。
- `RagdollPushPayload` 向玩家发送水平速度增量 `x` 与 `z`，不携带遗体姿态。
- `RagdollDragPayload` 是客户端按住右键时每刻一次的心跳，只携带遗体实体编号，服务端握断即松开。

能力报告限时 400 刻，普通与缓降票据分别限时 600 和 1000 刻，均为完成回执预留 400 刻。
会话超时不表示客户端空闲，玩家可通过重连建立新会话。
`DeathMotionPayload.Pending` 在死亡事件中固定路径，避免重复选择。
两条模拟路径均在死亡事件返回后读取有效速度，保留追加击退，不继承未参与移动的挤压速度。
载荷的速度单位为格每刻，创建刚体时换算为格每秒。

### 持久化与旧尸体

默认不恢复尸体，`lifetime -1` 也仅禁用本次会话的自然到期；管理员可用以下指令长期保存最近的一具游侠尸体。

```text
/ddt ragdoll persist @e[type=dawnduskterminal:ranger_corpse,sort=nearest,limit=1] true
```

将末尾参数改为 `false` 可取消保存，并按本次会话内的原有年龄重新计算到期条件。
选中的尸体不自然到期，服务端在主世界的 `dawnduskterminal_corpses` 中按来源 UUID 保存记录。
第 2 版记录保存实际绑定的服务端引擎，不接受客户端姿态；两种版本的 `engine` 字段读取时均忽略。
重新启用服务端模式并通过引擎检查后，每 20 刻检查一次原维度内可恢复的记录。
恢复要求所在区块已进入实体刻，且分段所在区块均已加载，不会强制加载区块。
服务端从最近有效的同步姿态、外观与装备重新建立刚体，不重放死亡、初始冲量或掉落。
引擎暂不可用、维度缺失、姿态无效或位置受阻时不生成尸体，也不删除保存记录。
切换求解端不会迁移已保存的记录，关闭模拟也不会清理现存遗体。
已存在的普通服务端尸体继续按当前寿命结束，或由 `/ddt ragdoll clear` 清除。
旧客户端遗体会在世界卸载、到期或实体复活判定时移除；实体离开事件在尚未收到白烟时也会移除旧客户端遗体。
服务端重启后普通尸体清空，模式仍从存档读回，寿命设置恢复默认 25 秒。

### 求解参数与稳定性
客户端 `FrostfleeeScene` 与服务端 `FrostfleeeSolver` 每刻均推进 3 步，每步 1/60 秒，内部子步数为 9。
约束频率上限为子步频率的四分之一，接触频率为 135 Hz，客户端与服务端关节频率分别为 45 Hz 与 60 Hz。
阶段六修正关节摩擦及推压接触。
悬浮重力为 50%，对应线性阻尼 0.9 与角阻尼 1.4。
碰撞体采用按当前姿态各段外接盒加 0.3 格余量的轴对齐包围盒。
这些模型不保证任意载荷下严格不越限，仍以原有真实动量、关节活动、限位和休眠条件验收。
拖动与推挤按重量减缓玩家：负载为段质量加其余段质量的 35%，悬浮骨架密度取 0.01，其余取 1.0。
速度系数为 `1 - 负载 / 20` 并限幅到 0 至 1；玩家脚底高于该段质心时不减速。
推挤时速度系数不低于 0.35，拖动不设下限；母体拖拽系数约 0.68，推挤可维持 0.35。

### 正式构建

正式构建、开发运行与当前探针均不依赖 ODE4j，JarJar 元数据只登记 c2me。
`verifyDistributionJar` 校验五平台网格内核、完整 c2me 与 JarJar 元数据。
最终发行包的五平台网格原生文件与 c2me 校验均通过。
`distributionJarCheckTest` 要求拒绝缺失、空文件、篡改 c2me、额外嵌套包及损坏或不匹配的元数据。
旧 ODE4j 包、类、来源、许可与坐标均有独立拒绝用例。
正式实现与两个 mixin 配置均位于 `src/main`，开发测试与实机插桩不随 jar 分发。

### 测试与验证记录
普通开发 GameTest 与 `ragdollPhysicsProbe` 均固定使用 Frostfleee，无需额外引擎属性。
普通开发 GameTest 须启用 `-Pddt_ragdoll_dev=true`，`check.sh` 会自动启用该属性。
按[验收命令][reg]验证实际求解器与 GameTest 套件。
普通组须记录 `RAGDOLL_SUITE engine=frostfleee mode=server` 与 `All 71 required tests passed`。
[受限回归][reg]的 `live` 与 `performance` 均先执行五项检查，`live` 覆盖双端试放、速度、真实死亡与切换。
各组均须运行 `verify`，双端截图另行目检，静态校验不能替代实机验收。
`ragdollCheck` 检查动量、地面与墙面碰撞及三套游侠模型的倒地与静止。
`ragdollModeCheck` 检查模式、求解端、存档、载荷与权限。
单引擎最终快照在 Linux x86_64（glibc）通过 Frostfleee 双端全部 28 项，其余四平台 112 项待验，逐格记录见[矩阵][matrix]。

下表为最终快照 `active` 与 `dense` 第 0–79 刻的 `solverNs` 记录，含零耗时刻。
两列耗时均为每刻平均值与最近秩 P95（毫秒），两客户端全程解码数与顺序均与发送记录一致。

| 引擎 | 专服 480 刻 | 同步 960 刻 | 窗口解码合计 | 全程解码（端一／端二） |
|---|---:|---:|---:|---:|
| Frostfleee | 1.543 / 3.232 | 3.168 / 4.764 | 5544 | 8842 / 4421 |

历史补丁配对压测与客户端多具活动遗体压测仍待完成，不能据此推断其他场景的性能排名。

## 源码核查

### Ragdoll Deaths

[NeoForge 1.21.1 发布记录][release]列出了 1.2.2。
[入口仓库][deaths]的 `NeoForgeClient` 调用 `RagdollClient.enableDeathRagdolls`。
真正的求解器位于独立的库仓库，两处均有 MIT 许可证。
核查采用固定源码提交，未验证该提交与发行包逐字节相同。
以下路径相对于库的 `src/main/java/com/frostfleee/lib/`。

| 源码位置 | 已核实的行为 |
|---|---|
| `physics/Body.java` | 每个盒状刚体有独立的位置、四元数、线速度、角速度、质量和惯量。 |
| `physics/Joint.java` | 铰链限制单轴弯曲，球关节分别限制摆动范围和扭转角。 |
| `physics/PhysicsWorld.java:173,225` | 顺序冲量求解同时处理接触与关节，固定步内再细分子步。 |
| `physics/Island.java` | 一具遗体整体休眠和唤醒，数值失效也按遗体隔离。 |
| `physics/ColliderProvider.java` | 宿主为活动遗体收集周边静态碰撞盒。 |
| `client/PhysicsHost.java:189–208` | 每游戏刻推进三次，检查失效状态。 |
| `client/RagdollBuilder.java:70–184` | 采集部件矩阵，分配质量，建立连接，施加死亡冲量。 |
| `client/RagdollBuilder.java:613,692` | 分别构造球关节与铰链。 |
| `client/DeathBlow.java:140–264` | 依据伤害来源与击退估算冲量，按命中部位分配，并处理翻倒。 |
| `client/PhysicsPoseApplier.java:72–95` | 首次从已摆姿的模型建立物理体，后续绘制使用模拟姿势。 |
| `client/PhysicsRagdoll.java:631–658,726` | 保存步间快照，插值并按模型部件绑定写回。 |
| `client/RagdollTracker.java:87–149` | 拦截原版白烟，在实体移除后保留视觉对象，处理首次绘制缺失。 |
| `client/ActiveRagdoll.java:335–352` | 防止重复消失，物理遗体以躯干位置作为白烟基准。 |

上游默认每游戏刻调用三次，每步 1/60 秒，内部再分三个子步，与本模组适配器的配置不同。
不得按子步数重复调用，也不得在渲染帧中额外推进。
引擎以方块和秒为单位，默认重力为每平方秒 32 格，方向向下。
上游依据位移和转角判定休眠，默认静止窗口为半秒。
[库许可证][license]要求保留版权及许可声明。
升级时应保留完整声明，记录原始提交和本地改动。

### 对照实现与取舍

- [Sable: Ragdolls][sable] 的 `mob/MobRagdollAssembly.java:122–171,1067–1070` 接受初始线速度与角速度。
  它在服务端为部件建立子世界刚体并施加速度，`MobRagdollGeometry` 将外观尺寸换算为碰撞块。
  可参考其几何分离方法，但该架构会引入服务端物理依赖。
  仓库采用 Apache-2.0，另有 NOTICE。
  未确认 CurseForge 上的 Ragdoll Mobs 与该提交完全对应。
- [Physics Mod][physics] 的 `VanillaRagdollHook.java:124,1932` 展示按模型映射部件和过滤立方体。
  该公开文件使用 EntityRenderState，不能直接当作 1.21.1 接口。
  未获得其内部求解器源码或复用授权，仅参考映射思路。
- [LTW RagDoll][ltw] 的 `physics/Ragdoll.java:38–95` 对六段玩家身体迭代施加关节与地形约束。
  `client/ClientRagdolls.java:123–132` 展示玩家渲染替换。
  仓库声明保留所有权利，排除代码移植。
- [Ragdolls][fabric] 的项目页描述了绘制时提取模型的方式。
  本次未从项目元数据取得源码链接，不对其内部算法作推断。
- [Libbulletjme][bullet] 为 Bullet 提供 JVM 绑定，Minie 另集成了 jMonkeyEngine。
  此类原生方案均需额外验证原生库加载、平台覆盖和分发。
  已有可独立编译的 Java 候选，本轮未对这些原生方案做性能排名。

## 独立验证

上游 13 个生产类仅显式导入标准库的 ArrayList，使用 `javac --release 21 -proc:none` 独立编译成功。
测试源位于上游 `src/test/java/com/frostfleee/lib/physics/`。
将 `TestRagdolls.java` 和 `PhysicsEngineTest.java` 与生产类编译到同一测试类路径。
用 JUnit Platform Console Standalone 1.11.4 的 `execute` 选择 `com.frostfleee.lib.physics.PhysicsEngineTest`。
改包名前后均通过全部 24 项，覆盖高速碰撞、关节限位、台阶、堆叠、休眠、能量和异常隔离。
上游 64 具十部件遗体单次基准平均每刻 2.049 毫秒，最慢 9.245 毫秒，十秒后 63 具休眠。
该基准不含 Minecraft 世界查询、YSM 骨架写回或绘制，不能用作模组帧率承诺。

## 扩展生物与引擎

1. 在 `RagdollBackend.Kind` 延迟取得精确的 `EntityType<?>`，注册表冻结前不得解析。
   原版使用 `EntityType` 常量，必装模组使用其注册项，如 `TFEntities.LOYAL_ZOMBIE.get()`。
   `forType` 按类型对象匹配，不按父类推断；`of` 再区分尺寸或变体，拒绝未经适配的实例。
   `appearance` 编码外观、持物状态或缩放，同步、渲染和归档须一致，不能据两种僵尸推定其他生物兼容。
2. 在 `RagdollSkeleton` 定义分段形状、质量、父子关系、锚点、局部轴与限位，核对 `FrostfleeeSolver` 建体。
   在内容类声明遗体类型并由 `ModCreatures` 调用 `touch()`，或复用兼容类型。
   将遗体类型绑定到 `Kind`，核对 `RagdollPhysicsWorld` 的死亡接管、姿态同步与唯一恢复。
   参照 `RangerCorpseRenderer` 注册绘制器，在 `DeathRagdoll.hasServerCorpse` 检查同源姿态与几何。
3. 本地求解端在 `RagdollRig.forMob` 按实际模型建立骨架，计入渲染缩放，不以实体宽高推断触须或闭环。
   将模型绘制接入 `DeathRagdoll` 的姿态与变换，参照 `RangerDeathPose` 处理交接，避免重复翻倒。
   首帧缺失时保留绑定姿势与外观，用父骨逆矩阵还原局部姿势，Java 与 native 路径共用结果。
4. `RagdollBackend` 的服务端与客户端能力表均列入全部 `Kind`，新增时须逐一核对双端路径，显式排除未实现的路径。
   `Capabilities` 按实填写模式、骨架、地形、遗体互撞与活体接触，接触不等于承重验收。
   接入 `RagdollSettings` 校验和路由，服务端实现 `RagdollSolver`，本地在 `LocalRagdollScene.open` 分派。
   服务端须更新 `RagdollPhysicsWorld.sceneFor` 与初始化探测。
   本地同步更新 `DeathRagdoll.probe`、`RagdollClients` 能力报告和票据处理，协议变化时更新网络版本。
   每游戏刻推进场景，休眠仍计时，到期、故障与卸载均须释放资源，拒绝试放不得销毁既有遗体。
5. 在 `RagdollBackendTests` 中从注册表独立枚举样本，同步更新 `audit.py` 的逐格预期与 `death.py` 的变体。
   扩充 `FrostfleeeSkeletonTests`、`RagdollSettingsTest`、`DeathRagdollTest` 及场景测试，再运行[受限回归][reg]。
   分别验证变体拒绝、实际建体与真实死亡，不以标记代替姿态、碰撞和释放断言。

## 选型阶段验收计划
- 选型时以森林游侠对照旧实现，禁止双重驱动，YSM 骨骼映射失败时恢复原渲染与白烟。
- 同视角连续录制静止、行走、侧向与强击退，检查肩肘髋膝世界坐标与锚点误差、触地、限位及休眠漂移。
- 对近战、冲刺、箭矢、爆炸及无击退死亡比较服务端与质心速度，有效速度乘 20 后不得重复击退或无故水平抛射。
- 施加扭矩时核对总动量，仅查询已加载区域的实际碰撞形状，测试台阶、半砖、墙角、地面移除及流体。
- 在第 20、200 刻前后检查移除、遗体延续及白烟，原计划要求本地维持 200 刻，接管后才拦截事件 60。
- 原计划要求到期在最终躯干处生成一次白烟，跨维度不补发，接管前按核实的模组 ID 与显式配置检查冲突。
- 测试 native 与 Java 绘制、视野外死亡、暂停、跨维度、第三方模组共存及多具遗体。
- 依据求解、方块查询、骨骼写回及渲染开销报告决定是否限量。

[matrix]: platform-matrix.md
[reg]: ../../../tools/ragdoll/regression.md
[lib]: https://github.com/Frostfleee/Frostfleee-Library-Modules/tree/a85a94437471
[license]: https://github.com/Frostfleee/Frostfleee-Library-Modules/blob/a85a94437471/LICENSE
[deaths]: https://github.com/Frostfleee/Ragdoll-Deaths/tree/7f21cad2687e
[release]: https://modrinth.com/mod/ragdoll-deaths/version/pvl8fYIM
[sable]: https://github.com/Leo-T22/sable-player-ragdoll/tree/6971b3e472e1
[physics]: https://github.com/haubna/PhysicsMod/blob/00dcbe1426b8/VanillaRagdollHook.java
[ltw]: https://github.com/Eli-Dolney/LTW_RagDoll/tree/17ffe58dbfe3
[fabric]: https://modrinth.com/project/ragdolls-fentbuscoding
[bullet]: https://github.com/stephengold/Libbulletjme/blob/master/README.md
