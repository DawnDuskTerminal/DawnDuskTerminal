# 生物死亡布娃娃物理选型

[返回开发索引](README.md)

## 结论

项目复用 [Frostfleee Library Modules][lib] 的纯 Java 物理包，并自行实现骨架与世界接口。
研究基线为 `a85a944374719ba90e5e9cef72d249b6e1277ed8`。
物理核心位于 `com.dawnduskterminal.frostfleee.physics`，13 个生产类只调整了包名。
许可证随模组打包至 `META-INF/licenses/frostfleee-physics.txt`。
上游测试副本位于 `tools/ragdoll/`，未纳入运行时类路径。

## 当前实现

`RagdollRig` 定义物理骨架，人形结构改编自上游 `TestRagdolls.humanoid`。
森林游侠和测试恶魂使用十个刚体，虚像与活盔甲使用六个刚体。
精英恶魂和恶果使用主体与多段触须，弦使用八节点或十二节点的闭环。
弦的碰撞体位于节点，渲染时按相邻节点的位置重新计算每段的长度与方向。

`DeathMotionPayload` 在服务端首次死亡刻同步位置和总速度。
`DeathRagdoll` 将速度换算为格每秒，使用成对的冲量使人形失衡，不重复叠加致命击退。
同一客户端世界共用物理场景，每游戏刻推进三次，并对相邻快照进行插值。
物理场景使用方块碰撞盒，目前统一采用 0.8 的摩擦系数和零恢复系数。
每五刻检查休眠遗体附近的碰撞变化。

布娃娃使用独立的绑定姿势，继承可见性和缩放，停止生前及死亡片段的求值。
躯干决定模型整体变换，子段旋转由父刚体逆旋转和子刚体世界旋转计算。
渲染保留原模型的枢轴，未按每帧的关节误差平移子骨骼。
原版事件 60 由 `RagdollPoofMixin` 拦截，实体移除后由客户端继续绘制遗体。
普通遗体在第 200 刻消散，各刚体在最终位置生成白烟。
恶魂类遗体保留初速度，使用默认重力的 9%，在较大阻力下缓慢坠落并释放红石粒子。
第 200 刻后仍在运动的恶魂遗体可保留至静止，最迟在第 600 刻消散。
检测到模组 ID 包含 `ragdoll` 或等于 `physicsmod`、`physics_mod` 时停用内置模拟。

`./gradlew ragdollCheck` 检查各拓扑的动量、地面与墙面碰撞，以及三套森林游侠模型的倒地与静止。
实机抽查覆盖森林游侠、弦和恶果，尚未覆盖全部模型包、第三方物理模组和各类伤害来源。
下文保留选型阶段的源码核查与验收计划。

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

物理世界的步长为 1/60 秒，每游戏刻调用三次，默认每次内部还有三个子步。
不要在渲染帧中额外推进，也不要把两个层次的步数相乘后再调用九次。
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

在仓库的构建临时目录中核查了上游 `physics/` 下全部 13 个生产类。
这些类只显式导入了标准库的 ArrayList。
使用 Java 21 的 `javac --release 21 -proc:none` 独立编译成功，无须 Minecraft、NeoForge 或外部物理库。
测试使用 JUnit Platform Console Standalone 1.11.4。
从上游 `src/test/java/com/frostfleee/lib/physics/` 取出以下两个文件即可复现。

1. 将 `TestRagdolls.java` 和 `PhysicsEngineTest.java` 与上述生产类编译到同一测试类路径。
2. 使用 JUnit Console 的 `execute` 选择 `com.frostfleee.lib.physics.PhysicsEngineTest`。
3. 本次运行发现 24 项，全部通过，无跳过。
   覆盖高速碰撞、关节限位、台阶、堆叠、休眠、能量和异常隔离。
4. 上游 64 具十部件遗体的单次基准平均每刻 2.049 毫秒，最慢一刻 9.245 毫秒。
   十秒后有 63 具进入休眠。
   此数值不包含 Minecraft 世界查询、YSM 骨架写回或绘制，不能用作模组帧率承诺。

独立验证仅覆盖上述测试类，游戏内验证范围见本文开头。
改包名后再次运行上述 24 项测试，全部通过。

## 选型阶段的接入计划

1. 仅引入固定版本的物理包及许可文件，保留上游测试作为回归基准。
   建议构建时隔离包名，避免玩家另装同库时出现重复类。
   保留现有单 JAR 与五平台网格内核，不引入上游全局 Mixin、配置界面及玩家物理。
2. 在客户端为每种模型定义物理部件、父子关系、锚点、局部轴、质量及限位。
   森林游侠的三种外观先使用上游 `TestRagdolls.humanoid` 的十刚体拓扑。
   躯干、头和四肢各段按真实几何重新标定，包含渲染器的 0.7 倍缩放。
   活盔甲和虚像需处理没有肘膝分段的模型。
   恶魂触须、恶果和弦需分别定义骨架，不能根据实体宽高推断。
3. 建立遗体时只采样一次有效姿势，排除死亡片段与原版翻倒。
   首帧缺失时采用静态绑定姿势，保留外观开关。
   后续不再运行行走、攻击、头部追踪或手部校正。
   每个物理部件保存刚体到骨骼的固定变换，装饰骨骼继承所属部件。
   每帧先求目标世界矩阵，再乘父骨世界矩阵的逆矩阵得到局部姿势。
   统一处理模型轴向、枢轴和缩放，避免重复应用实体朝向。
   Java 与 native 网格路径共用同一份骨骼结果。
4. 现有 `DeathMotionPayload` 发送死亡初刻的总速度，包含原运动，不能视为纯击退增量。
   若直接继承总速度，转换为格每秒时乘 20，不再叠加上游估算的同一击退。
   若需按命中点施加扭矩，应另采集命中方向和位置，验证各部件总动量。
   零击退时应能失衡倒下，同时避免无依据的水平抛射。
5. 将附近方块的实际碰撞形状拆为世界坐标盒，交给 ColliderProvider。
   只查询已加载区域，休眠后保留生命周期计时。
   台阶、半砖、墙角、地面移除和流体需分别测试。
6. 用客户端独立计时维持遗体显示，服务端仍按原时机移除实体。
   仅成功接管的遗体拦截事件 60，结束时按最终躯干坐标生成一次白烟。
   切换世界时直接清除，禁止在新维度补发粒子。
   第三方模组兼容判断必须在接管和拦截之前完成。
   原先按名称包含 ragdoll 判断的方式需改为核实过的模组 ID 与显式配置。

## 验收计划

第一轮仅接入森林游侠，保留旧实现作为版本对照，禁止两套模拟同时驱动同一实体。
先验证独立求解器与真实 YSM 骨骼的映射，再扩展到其他生物。
若骨骼映射失败，应回退原渲染并允许原版白烟，避免出现静止的默认模型。

- 用静止、行走、侧向击退和强击退四组起始条件录制同一视角的连续画面。
- 检查肩、肘、髋、膝的世界坐标与刚体锚点误差，检查触地、关节限位和休眠漂移。
- 同时验证近战、冲刺、箭矢、爆炸和无击退死亡，比较服务端速度与模拟质心速度。
- 在第 20 刻和第 200 刻前后检查实体移除、遗体延续、白烟位置及次数。
- 分别测试 native 与 Java 绘制、视野外死亡、暂停、切换维度、第三方模组共存及多具遗体。
- 集成后同时报告求解、方块查询、骨骼写回与渲染开销，再决定是否需要数量限制。

[lib]: https://github.com/Frostfleee/Frostfleee-Library-Modules/tree/a85a94437471
[license]: https://github.com/Frostfleee/Frostfleee-Library-Modules/blob/a85a94437471/LICENSE
[deaths]: https://github.com/Frostfleee/Ragdoll-Deaths/tree/7f21cad2687e
[release]: https://modrinth.com/mod/ragdoll-deaths/version/pvl8fYIM
[sable]: https://github.com/Leo-T22/sable-player-ragdoll/tree/6971b3e472e1
[physics]: https://github.com/haubna/PhysicsMod/blob/00dcbe1426b8/VanillaRagdollHook.java
[ltw]: https://github.com/Eli-Dolney/LTW_RagDoll/tree/17ffe58dbfe3
[fabric]: https://modrinth.com/project/ragdolls-fentbuscoding
[bullet]: https://github.com/stephengold/Libbulletjme/blob/master/README.md
