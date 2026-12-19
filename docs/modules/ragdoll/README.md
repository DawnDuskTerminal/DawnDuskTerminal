# 生物死亡布娃娃物理选型

[返回模块文档](../README.md)

阶段六最终快照在 Linux x86_64（glibc）通过三引擎双端全部 84 项，其余四平台仍待验 336 项。
双精度 Jolt、Rapier 与纯 Java 的 Frostfleee 均须显式选择，不能相互自动替代。
Frostfleee 后端复用 [Frostfleee Library Modules][lib] 的物理包，项目自行实现骨架与世界接口。
研究基线为 `a85a944374719ba90e5e9cef72d249b6e1277ed8`。
`com.dawnduskterminal.frostfleee.physics` 在上游基础上调整世界步进，增加胶囊碰撞、万向节、环形关节和铰链摩擦。
许可证随模组打包至 `META-INF/licenses/frostfleee-physics.txt`。
上游测试副本位于 `tools/ragdoll/`，未纳入运行时类路径。

## 当前实现

### 服务端权威路径

`RagdollPhysicsWorld` 按维度维护所选引擎的世界，活动时每刻推进 3 步，每步 1/60 秒。
`RagdollCorpseEntity` 在首次步进前发布初姿，活动时通过 `SynchedEntityData` 每 2 刻同步，休眠时另发终态。
客户端收到帧后按最近两帧插值渲染，服务端与客户端都不对同一具尸体运行两套模拟。
服务端碰撞形状取刚体实时姿态，客户端碰撞形状取最近同步姿态。
玩家阻挡、推动、站立支撑与尸体间接触由 `RagdollPhysicsWorld` 与 `RagdollCollision` 实现。
推压时，求解器按分段至地形的实际间隙限制法向冲量，避免持续将尸体压入墙体。
分段碰撞形状由 `RagdollCollisionShape` 构造，移动与输入由四个 ragdoll mixin 接管。
其中三个为 `RagdollEntityMoveMixin`、`RagdollEntityGetterMixin` 与 `RagdollServerInputMixin`。
客户端输入由 `RagdollLocalPlayerInputMixin` 接管。
配置文件为 `dawnduskterminal.ragdoll.mixins.json`，由 `neoforge.mods.toml` 声明，随正式 jar 分发。
服务端每刻更新附近地形，休眠遗体附近的方块变化会唤醒接触中的尸体。
每个维度正常死亡最多保留 8 具服务端尸体，待结算死亡与现有尸体合计不超过该上限。
尸体默认寿命 25 秒，`/ddt ragdoll lifetime` 可在当前服务端会话内修改，`-1` 表示不自然到期。
调试指令投放不受上述 8 具上限约束。

### 骨架与实体

本模组 11 个生物注册 ID 对应 12 种 `Kind`，加上两种僵尸共 14 种，三引擎双端均已接入，详见[矩阵][matrix]。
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
三个后端均使用 0.9 的线性阻尼和 1.4 的角阻尼；地面史莱姆不缓降，分裂或存活转换不额外生成遗体。

### 指令与交互

`/ddt ragdoll` 随正式版注册，要求权限等级不低于 2；原 `/ddt corpse` 已并入该指令，不保留别名。
`/ddt ragdoll switch <engine> [server|client]` 同时选择引擎与求解端，校验失败时两者均不变。
省略求解端时，三个引擎均默认采用 `server`，不沿用当前端。
`/ddt ragdoll mode client|server|off` 仅改变模式，`/ddt ragdoll engine` 仅选择后端。
`/ddt ragdoll status` 显示当前模式、所选后端与可用性，`/ddt ragdoll help` 列出全部中文用法。
`/ddt ragdoll spawn <entity> <count> <engine>` 在服务端模式投放 1 至 64 具遗体，不接受上述两种僵尸。
三个引擎的遗体可在同一维度共存：各自独立场景、各自步进，互不碰撞；弦的大骨架不再由指令投放。
投放基点为执行者水平朝向前方 3 格的表面，向下最多搜索 8 格，找不到时退回玩家位置上方。
`/ddt ragdoll lifetime <seconds>` 设置本次会话内已有与后续遗体的寿命，参数为 `-1` 或正整数。
`/ddt ragdoll persist <target> <true|false>` 与 `count` 分别设置长期保存、按引擎分行统计遗体与保存记录。
**切换后端时勿使用 `/ddt ragdoll clear`。**
该子命令清除所有维度的全部引擎遗体、待投放请求与全部保存记录，包括尚未恢复的记录。
投放队列每刻在每个维度处理一项，未处理请求上限为 256，单次请求上限为 64。
指令投放不触发真实生物死亡或掉落，不生成经验与战利品；活体盔甲投放附带铁木盔甲四件。
维度卸载、服务端启动与停服时会清理待投放队列。
按住主手空手的右键即可拖拽服务端遗体，松开即停止；左键遗体沿视线方向推动命中分段。
拖拽期间仅本地客户端为自己绘制选中分段的线框，与服务端使用同一套选段规则。
分段按准星选取：质心距眼睛不超过 5 格、到视线垂距不超过 1.0 格，取与视线夹角最小者。
两项操作不需要命令权限，只要求执行者存活、非旁观、与遗体同维度且视线数值有效。
服务端每个子步复核身份与距离；目标点在视线前方 2.5 格，冲量受限，不能改写分段姿态。
每人同时只能拖动一段，多人可各拖不同段；断线、跨维度、旁观、超距或遗体销毁时停止，关系不写入存档。
拖动与推动的速度预算上限为 5.0 格每秒，推动同一具遗体的冷却为 5 刻；拖动每刻一次心跳，连续 5 刻无心跳即松开。

### 模式与后端选择

`RagdollSettings` 在主世界的 `dawnduskterminal_ragdoll` 中以字符串键 `mode` 和 `engine` 保存选择。
正式环境的新存档及缺少有效 `mode` 的旧存档均采用 `server`；已显式存为 `client` 的存档仍按原值执行。
没有默认后端，旧存档的 `engine` 缺失或无法识别时也必须显式选择，`server` 不等同于 `off`。
`off` 保留后端选择并关闭新死亡事件的模拟，在此模式下选择新后端仍须通过校验。

服务端所选引擎须通过建场和步进检查，本地后端须有玩家在线且所有客户端均报告可用。
客户端检测到模组 ID 包含 `ragdoll` 或等于 `physicsmod`、`physics_mod` 时禁用本地模拟。
待结算死亡、现存服务端遗体、投放队列或本地票据与同一引擎的求解端冲突时，即使只换端也拒绝切换。
其它引擎的场景不阻塞切换；各引擎场景按维度 + 引擎键维护，最多三个。
`/ddt ragdoll mode off` 不清除旧状态，重新启用仍须校验；应等待结算和遗体到期，客户端会话超时后可重连。
模式与后端不匹配时拒绝设置；后端不可用或骨架不受支持时保留原死亡表现，不自动改用其他后端。

### 死亡通知与客户端会话

`ModNetwork` 用 `versioned("6")` 注册以下六种布娃娃载荷，不沿用注册器的默认版本 `1`。

- 服务端在登录、跨维度或清除遗体时下发 `Probe`，包含会话 UUID、维度与清除标志。
  客户端通过 `Report` 回传会话 UUID 及 Rapier、Frostfleee、Jolt 各自的可用性。
- `DeathMotionPayload` 依次发送实体编号、实体 UUID、位置、有效速度、维度、实际路径 `mode` 与可空的后端。
  仅 `client` 路径追加会话 UUID 与该连接的票据 UUID；`off` 路径不指定后端，服务端路径仅在遗体加入世界后发送通知。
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
第 2 版记录保存实际绑定的服务端引擎，不接受客户端姿态；第 1 版记录仍仅由 Jolt 恢复。
重新启用服务端模式并通过同一引擎的检查后，每 20 刻检查一次原维度内可恢复的记录。
恢复要求所在区块已进入实体刻，且分段所在区块均已加载，不会强制加载区块。
服务端从最近有效的同步姿态、外观与装备重新建立刚体，不重放死亡、初始冲量或掉落。
后端暂不可用、维度缺失、姿态无效或位置受阻时不生成尸体，也不删除保存记录。
切换引擎或求解端不会迁移已保存的记录，关闭模拟也不会清理现存遗体。
已存在的普通服务端尸体继续按当前寿命结束，或由 `/ddt ragdoll clear` 清除。
旧客户端遗体会在世界卸载、到期或实体复活判定时移除；实体离开事件在尚未收到白烟时也会移除旧客户端遗体。
服务端重启后普通尸体清空，模式与后端仍从存档读回，寿命设置恢复默认 25 秒。

### 求解参数与稳定性
`RapierScene` 用双精度逐具合并全部旋转分段的世界轴对齐包围盒，向各方向扩展 3 格采集地形。
客户端 `FrostfleeeScene` 与服务端 `FrostfleeeSolver` 每刻均推进 3 步，每步 1/60 秒，内部子步数从 3 增至 9。
约束频率上限为子步频率的四分之一，接触频率为 135 Hz，客户端与服务端关节频率分别为 45 Hz 与 60 Hz。
阶段六修正 Rapier 局部坐标与母体及飘带阻力，修正 Frostfleee 关节摩擦及推压接触，保留 Jolt 支撑阻尼。
悬浮重力改为 50% 后，Rapier 母体关节力矩上限由 192/96 牛·米提至 1067/533，与重力倍率对应。
碰撞体采用按当前姿态各段外接盒加 0.3 格余量的轴对齐包围盒。
这些模型不保证任意载荷下严格不越限，仍以原有真实动量、关节活动、限位和休眠条件验收。

### 正式构建

正式构建、开发运行与当前探针均不依赖 ODE4j，JarJar 元数据只登记 c2me。
Rust 1.96.0 的 `rust-lld` 链接五份 Rapier 库，JNI ABI 308 支持胶囊体、逐段速度和动态地形。
`verifyDistributionJar` 校验五平台网格内核、Jolt 私有库与 API、Rapier 及许可、c2me 原包字节与 JarJar 元数据。
最终发行包 15 份库、5 份 Rapier 摘要及五平台原生文件均通过校验。
`distributionJarCheckTest` 要求拒绝缺失、空文件、篡改 c2me、额外嵌套包及损坏或不匹配的元数据。
旧 ODE4j 包、类、来源、许可与坐标均有独立拒绝用例。
正式实现与两个 mixin 配置均位于 `src/main`，开发测试与实机插桩不随 jar 分发。

### 测试与验证记录
普通开发 GameTest 与 `ragdollPhysicsProbe` 均须启用 `-Pddt_ragdoll_dev=true` 并指定 `-Pddt_ragdoll_engine`。
按[验收命令][reg]分别以 `jolt`、`rapier`、`frostfleee` 验证实际求解器和各自的 48 项测试。
[受限回归][reg]的 `jolt` 覆盖建体、恢复、切换与卸载，`live` 覆盖双端试放、速度与真实死亡。
各组均须运行 `verify`，双端截图另行目检，静态校验不能替代实机验收。
`ragdollCheck` 检查动量、地面与墙面碰撞及三套游侠模型的倒地与静止，`ragdollModeCheck` 检查模式、后端、存档、载荷与权限。
阶段六最终快照通过各引擎 48/48、专项 76/76、矩阵 84 格、卸载 1/1、实机 12 轮及性能 3+3 轮。

下表为最终快照 `active` 与 `dense` 第 0–79 刻的 `solverNs` 记录，含零耗时刻，不使用 Jolt 的 `updateNs`。
两列耗时均为每刻平均值与最近秩 P95（毫秒），两客户端全程解码数与顺序均与发送记录一致。

| 引擎 | 专服 480 刻 | 同步 960 刻 | 窗口解码合计 | 全程解码（端一／端二） |
|---|---:|---:|---:|---:|
| Jolt | 1.540 / 3.013 | 2.968 / 3.836 | 5580 | 11328 / 5664 |
| Rapier | 2.193 / 4.705 | 4.120 / 5.856 | 5616 | 11724 / 5862 |
| Frostfleee | 1.543 / 3.232 | 3.168 / 4.764 | 5544 | 8842 / 4421 |

历史补丁配对压测与客户端多具活动遗体压测仍待完成，不能据此推断其他场景的性能排名。

### 历史复测与早期实现
恶果 GameTest 从根段下降超过 0.5 格与首次接地分别计时，200 刻后均已休眠。
`joltRangerCheck` 中恶果 `ribbon_17` 至 `ribbon_18` 的限位超差峰值为 34.0860°，该组 P99 为 4.2141°。
当时的逐刻记录与复核命令见 `tmp/ragdoll/limits-Wa7EFPj5/observations.md`。

**以下命令与结果仅适用于早期快照，不代表当前后端的验收状态。**
`ragdollModeCheck` 与 `ragdollCheck` 已挂入 `check`；`./gradlew build --offline` 在本工作区通过。
`./gradlew ragdollPhysicsProbe --offline` 通过：支撑 60/60 帧，最大漂移 0.011 格，最大穿透 0.006 格。
`./gradlew runGameTestServer` 默认批次 812 项全部通过（`All 812 required tests passed`）。
启用 `-Pddt_ragdoll_dev=true` 时，GameTest 命名空间为 `dawnduskterminalragdoll`，当时共 43 项用例。
墙角持续推压修复前，`sustainedcornerpressureremainsbounded` 的穿墙失败值为 0.0594195406883955 格。
修复后候选与未修改基线各跑 5 轮：基线穿墙断言 5/5 失败，候选穿墙断言 5/5 通过且 4 轮全过。
候选另有 1 轮在推压结束后 200 刻内未恢复休眠，该波动尚未消除。
早期开发运行因缺少 ODE4j 而无法加载 `DAABBC` 或 `DGeom`，当时通过补充类路径解决。
`client`、`server`、`data` 与 `gameTestServer` 的 legacy classpath 均已核实包含 `org.ode4j:core:0.5.4`。
双客户端实机姿态同步通过：三具尸体末帧与末帧插值一致，撤离后 200 刻均为休眠终态。
一具精英恶魂 64 个中间采样中有 4 刻哈希不一致，末帧仍一致。
模式切换、旧尸体保留、自动回退、晚加入同步与重启读回共 36 项检查全部通过。
当时尚未验证本地遗体画面与第三方物理模组共存情况。
`tmp/ragdoll/equipment-confirm/` 的服务端尸体截图中可见附魔追踪弓、钻石剑、盾牌与铁木护甲。
下文保留选型阶段的源码核查、独立验证与验收标准。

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
  Jolt JNI 和上述方案均需额外验证原生库加载、平台覆盖和分发。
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
2. 在 `RagdollSkeleton` 定义分段形状、质量、父子关系、锚点、局部轴与限位，核对 `JoltRig` 建体。
   在内容类声明遗体类型并由 `ModCreatures` 调用 `touch()`，或复用兼容类型。
   将遗体类型绑定到 `Kind`，核对 `RagdollPhysicsWorld` 的死亡接管、姿态同步与唯一恢复。
   参照 `RangerCorpseRenderer` 注册绘制器，在 `DeathRagdoll.hasServerCorpse` 检查同源姿态与几何。
3. 本地后端在 `RagdollRig.forMob` 按实际模型建立骨架，计入渲染缩放，不以实体宽高推断触须或闭环。
   将模型绘制接入 `DeathRagdoll` 的姿态与变换，参照 `RangerDeathPose` 处理交接，避免重复翻倒。
   首帧缺失时保留绑定姿势与外观，用父骨逆矩阵还原局部姿势，Java 与 native 路径共用结果。
4. 三种引擎的双端能力表均列入全部 `Kind`，新增时须逐一核对六条路径，显式排除未实现的路径。
   扩展引擎时按实填写 `Capabilities` 的模式、骨架、地形、遗体互撞与活体接触，接触不等于承重验收。
   接入 `RagdollSettings` 校验和路由，服务端实现 `RagdollSolver`，本地在 `LocalRagdollScene.open` 分派。
   服务端须更新 `RagdollPhysicsWorld.sceneFor` 与初始化探测，原生库须逐平台验证加载与分发。
   本地同步更新 `DeathRagdoll.probe`、`RagdollClients` 能力报告和票据处理，协议变化时更新网络版本。
   每游戏刻推进场景，休眠仍计时，到期、故障与卸载均须释放资源，拒绝试放不得销毁既有遗体。
5. 在 `RagdollBackendTests` 中从注册表独立枚举样本，同步更新 `audit.py` 的逐格预期与 `death.py` 的变体。
   扩充 `JoltSkeletonTests`、`RagdollSettingsTest`、`DeathRagdollTest` 及场景测试，再运行[受限回归][reg]。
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
