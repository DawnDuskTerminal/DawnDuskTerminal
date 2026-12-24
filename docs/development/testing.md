# 游戏测试与排查

[返回开发与构建](README.md)

## 游戏内测试

默认命令为 `./gradlew runGameTestServer`。
按模板命名空间选取批次，不能按 Java 方法名过滤。

| 命名空间 | 内容 | 执行方式 |
|---|---|---|
| `dawnduskterminal` | 默认主批次 | 默认启用 |
| `dawnduskterminal057` | 057 飞刃 | 默认启用，也可单独指定 |
| `dawnduskterminalexpo` | 博览轮舞 | 独立进程，避免不限距离索敌受其他场地影响 |
| `dawnduskterminalnative` | native 故障注入 | 独立进程，避免熔断影响其他测试 |
| `dawnduskterminalworldgensurvey` | 地下含水层抽样 | 独立进程，避免抽样阻塞其他场地准备 |

```bash
./gradlew runGameTestServer -Pgametest_namespaces=dawnduskterminal057
./gradlew runGameTestServer -Pgametest_namespaces=dawnduskterminalexpo
./gradlew runGameTestServer -Pgametest_namespaces=dawnduskterminalnative
./gradlew runGameTestServer -Pgametest_namespaces=dawnduskterminalworldgensurvey
```

指定批次通过后仍须运行默认套件，但默认套件不代表已覆盖 expo、native 或客户端验收。
新增命名空间须同步 `@GameTestHolder`、模板副本及运行参数。
四个命名空间的 `ddt_empty` 均为 16×16×16。
主命名空间另有 32×32×32 的 `ddt_large`，用于大实体或长距离建造。
模板 `size` 必须是三个整数的 NBT 列表，不能是会被误读为零尺寸的整数数组。
`GameTestInfrastructureTests` 检查原始标签、运行时尺寸与真实测试边界。
需要露天条件的用例须显式声明 `skyAccess=true`，否则生成屏障顶面。

`run/gametest/world` 在多轮运行间保留，不能自动删除既有测试世界。
隔离验证通过 `-Pgametest_directory=<新目录>` 指定新的运行目录，保留原目录与存档。
外部 c2me 使用 `./gradlew prepareGameTestC2me` 安装，版本与依赖校验均复用 `c2meCompat`。
准备依赖与运行测试时必须指定同一目录；该任务不会清除目录中的其他模组。
框架只按模板真实边界清理，越界方块、实体与静态过程必须由测试自行恢复。
`CubeField` 边长 17，会超出默认模板；场地之间还存在水平 5 格、纵向 6 格的预留间隔。
不能据此假定场不会影响相邻测试，须使用独立 batch 并在失败路径同样清理。
`Experiment065Tests#withField` 的 `finally` 清理可供参考。

### 已知的失败与卡死

整轮应全部通过，以汇总与退出码判断结果，成功时退出码为 0，失败时为失败数。
故障注入产生的预期错误日志不能单独作为整轮失败或通过依据。

#### 主线程卡死取证

原版只在单刻超过两秒时打一行 `Can't keep up! Is the server overloaded?`，不带栈。
卡在存盘、卡在区块加载等待或卡在别的模组的死锁上时，日志里只剩 `Saving and pausing game...`，事后无法定位。

`debug/ThreadWatchdog` 补的就是那一份栈：服务端每 tick 末尾打心跳，看门狗每秒检查一次，
超过阈值没有推进就把全部线程栈写进游戏目录的 `ddt-thread-dump-<时间>.txt`，并在日志里单独贴出服务端线程那一段。
存盘同样跑在服务端线程上，所以卡存盘一样会触发。每段卡死只写一份文件。

阈值由系统属性 `ddt.watchdogMs` 给出，`0`（缺省）表示关闭，下限 1000 毫秒。

```bash
./gradlew runClient -Pddt_watchdog=3000
```

`server` 运行配置不注入该属性，专用服需要自己加到 JVM 参数里。

这个工具第一次启用就抓到了真问题：雨天刷怪压制在区块生成线程上反向加载区块，
生成线程与主线程互等（栈与结论见 [雨天](../reference/weather.md#这一路上绝不能碰活服的高度图)）。

区块等待超时必须失败，不得绕过实体刻资格。
`GameTestInfo.tick` 仅在结构覆盖区块均能执行实体刻后推进，普通测试超时也从此时开始。
`hasChunk` 只证明已加载，不能证明实体会执行 tick。
`GameTestChunkWaitMixin` 在原版刻末尾检查 15 秒墙钟停滞期限，刚就绪的区块优先走正常路径。
期限按停滞计而不按总时长计：服务端每进图一个区块即重置，连续 15 秒没有任何区块进图才判失败。
一个批次上限是 50 个测试，在随机远点摊开上百个未曾生成的区块，按总时长计会在生成尚在推进时误判。
已加载区块句柄数不能当进展信号：句柄在票据出现时就已计入，生成再久也不会变化。
进度由 `debug/ChunkLoadProgress` 统计，`ChunkEvent.Load` 只计服务端。
期限取 15 秒而不是 5 秒：区块生成跑在共用的 `ForkJoinPool` 上，暮色森林维度的 `BiomeDensitySource` 逐列采样很慢，
传送门那批测试留下的暮色区块会在后续批次期间继续占用线程池，实测有整批区块连续 5 秒以上没有一个完成。
超时将测试标记为失败、只通知一次监听器并推进后续批次，不强行设置 `chunksLoaded`。
装备更新与弹体飞行依赖实际实体刻，不能假定所有断言在 t=0 完成。

先检查模板尺寸和加载范围，不用延长等待或反复执行掩盖基础设施错误。
`GameTestInfrastructureTests` 注入停滞检查的失败路径，检查新区块进图时期限重置，并检查已就绪区块不误报。

### 测试入口

规格由对应专题说明，详细断言以 `src/main/java/com/dawnduskterminal/gametest/` 为准。
此处只保留定位表，不复制每个测试方法。

| 范围 | 测试类 | 规格 |
|---|---|---|
| 世界生成 | `WorldgenTests`、`AquiferTests`、`OverworldOreTests` | [世界生成](../reference/worldgen/README.md) |
| 刷怪表与落点判定 | `ChronoSpawnTests`、`DarkForestSpawnTests` | [群系刷怪](../reference/worldgen/spawning.md#刷怪) |
| 传送门 | `PortalShapeTests`、`PortalTeleporterTests` | [传送门](../reference/portal.md) |
| 流体反应 | `FluidReactionTests` | [流体反应](../reference/portal.md#流体反应) |
| 霜层 | `CanopyFrostMeltTests` | [世界生成](../reference/worldgen/README.md) |
| 面剔除 | `TranslucentFaceCullingTests`、`WroughtIronGlassTests` | [合成与标签](../reference/crafting/README.md) |
| 方块外观 | `BlockStyleTests` | [地形模块](../modules/terrain/README.md) |
| 花盆 | `PottedFlowerTests` | [花盆](../modules/terrain/sunflowers.md#花盆)、[植物](../reference/worldgen/plants.md) |
| 恶魂画 | `PaintingTests` | [恶魂画](../modules/trophy/paintings.md) |
| 游侠雕像 | `RangerFigurineTests` | [游侠雕像](../modules/trophy/ranger-figurine.md) |
| 试验物品 | `Experiment*Tests`、`ExpowheelTests` | [试验物品模块](../modules/experiment/README.md) |
| 115 再生机 | `E115RegeneratorTests` | [115 再生机](../modules/machine/regenerator.md) |
| 模板与挖矿小屋 | `StructureTemplateTests` | [模板与结构检查](#模板与结构检查) |
| 大恶魂泪滴 | `GhastEliteTearTests` | [生物模块](../modules/creature/README.md) |
| 主线程看门狗 | `ThreadWatchdogTests` | [主线程卡死取证](#主线程卡死取证) |
| 布娃娃与遗体 | `FrostfleeeSkeletonTests`、`RangerCorpseTests` 等 11 类 | [布娃娃](../modules/ragdoll/README.md) |

泪滴测试覆盖实际命中、伤害归属、受击冷却、碰撞取消、遮挡与高速体积碰撞。
其他断言包括受击对象过滤、原粒子运动算术、保存重载、寿命上限、虚空清理及视觉协议边界。
受击对象由 `otherMobsTakeTearDamage` 与 `minionsAndOwnerAreImmuneToTears` 固定：小鬼与本体免疫，其余生物受伤。
横向判定的放宽幅度由 `sidewaysMarginWidensPlayerHitVolume` 固定：外扩范围内必须命中，范围外必须落空。
正常世界刻测试验证持续泪雨的存活数量，不能用仅修改移动目标的断言代替真实推进。

泪滴客户端验收须另行比较近处、64 格、160 格与接近 512 格处的画面。
应保持大恶魂区块运行，并以较低客户端视距检查不依赖实体追踪的消息路径。
对照原暮色森林粒子的图标、面片大小、光照、轨迹分布、碎片和音效。
同时检查实体进入追踪范围时没有重复显示，退出世界及换维度后没有残留。
自动构建和服务端测试不代表这些画面已经验收通过。

### 模板与结构检查

`StructureTemplateTests` 检查模板可读性、固定种子布局、资源生命周期及跨区块写入边界。
模板必须是 gzip 压缩 NBT；导出与修改流程见 [结构件](../reference/worldgen/mining-hut-templates.md#件)。
`StructureTemplateManager#get` 可能将读取错误转为空结果，不能把缺件日志当作可接受的验证通过。

`afterPlace` 只可读写当前区块的可写范围，逐件异常隔离不得删除。
支撑、井段上限与回退规则见 [装配](../reference/worldgen/mining-hut-assembly.md#装配)。
不得为了使测试通过而扩大生成期访问边界。
固定种子比较保留件 ID、顺序、位置、旋转和处理器参数。
`BandProcessor` 的高度窗口与 phase 必须经原版 codec 往返，旧存档字段缺省规则见同一专题。

模板实体需保留预期矿车数量，但不得带开发存档的 `UUID` 或 `neoforge:attachments`。
房间实体与含 NBT 的方块不得重复放置，以免复制实体或产生额外掉落物。
测试须真实放置并等待相关实体刻，不能仅以文件可解析代替行为检查。
凹口、楼梯洞口、特殊房楼板、井段、墙框与目录摆位的尺寸规则见世界生成专题。
目录类测试只检查路径和坐标，不在默认场地摆放整套模板而干扰相邻测试。
