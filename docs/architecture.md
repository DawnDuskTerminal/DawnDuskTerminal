# 架构总览

本模组基于 NeoForge，新增没有昼夜更替的「晨昏线」维度。
太阳高度由玩家坐标在晨昏线法向上的投影决定，不随时间变化。
地形采用移植的主世界生成流程，方块由本模组调色板替换。
Java 路径均相对于 `src/main/java/com/dawnduskterminal/`。
各模块的实现见 [模块文档](modules/README.md)。
构建与故障恢复见 [开发与构建](development/README.md)。

## 目录与模块职责

包名统一为 `com.dawnduskterminal`，各内容模块位于 `modules/` 下，机制目录与 `modules/` 同级。

| 目录 | 职责 |
|---|---|
| `modules/` | 九个内容模块与非内容适配模块 `ysm/` |
| `world/` | 跨模块的世界生成与环境规则：晨昏线、气候、群系源、天气、结构规划的数据部分 |
| `client/` | 跨模块的客户端基础设施：动画运行时入口、渲染批次、维度级视觉效果 |
| `mixin/` | 硬编码补丁，按被改的目标类归属 |
| `registry/` | 跨模块的注册入口：维度、药水、音效、结构、创造栏、方块标签等 |
| `network/`、`server/`、`command/` | 跨模块的网络入口、服务端事件与管理命令 |
| `crafting/`、`compat/`、`config/` | 自定义配方、兼容处理与配置 |
| `advancement/`、`progression/` | 进度判定与首领击杀记录 |
| `structure/` | 结构装配与件类型 |
| `gametest/` | 游戏测试，按被测对象命名 |
| `geckolib3/`、`molang/` | 自带的 Bedrock 动画运行时 |
| `common/` | 跨模块复用的常量与检查入口 |

模块的划分与归属规则见仓库根目录 `AGENTS.md` 的「包结构」一节。

## 入口与注册

`DawnDuskTerminal` 在构造函数中依次调用各 `ModXxx.register(modBus)`，再注册 `ModNetwork::registerPayloads`
与 COMMON 配置 `DdtConfig.SPEC`。
`FMLCommonSetupEvent` 补上流体反应与药水的发射器行为，客户端额外调用 `DdtClient.init`。
服务端与客户端的事件监听都在主类里一次性挂完，不分散到内容类。
配置定义、默认值与兼容键见 [配置项](development/configuration.md)。

每个注册类别对应一个 `ModXxx` 类并使用 `DeferredRegister`，资源 ID 一律由 `DawnDuskTerminal.id(path)` 生成。
`DeferredRegister` 的条目在字段初始化时收集，因此每个内容类都必须被调用一次 `touch()`。

## 内容模块

| 目录 | 内容 | 文档 |
|---|---|---|
| `experiment/` | 编号 001 至 115 的试验物品及其方块、界面与音效 | [试验物品模块](modules/experiment/README.md) |
| `food/` | 七种可疑蛋糕 | [食品模块](modules/food/README.md) |
| `machine/` | 塔木机器、两种场与「热情的暮光」流体 | [机器模块](modules/machine/README.md) |
| `equipment/` | 六套材料装备与独立武器 | [装备模块](modules/equipment/README.md) |
| `terrain/` | 调色板地形方块、矿石与植被 | [地形模块](modules/terrain/README.md) |
| `material/` | 原料与中间产物、转换粉、苍穹船 | [材料模块](modules/material/README.md) |
| `trophy/` | 三尊首领奖杯、十幅恶魂画、游侠雕像与盔甲雕像 | [奖杯模块](modules/trophy/README.md) |
| `creature/` | 六种生物与液面异常 | [生物模块](modules/creature/README.md) |
| `portal/` | 三条传送线路、传送门流体、瀑布与容器 | [传送门模块](modules/portal/README.md) |

模块内类数不超过 12 时扁平放置，超过 12 时按 `block/`、`item/`、`entity/`、`registry/`、`client/` 分层。
各模块的注册表位于 `modules/<模块>/registry/`，跨模块共享的注册表留在 `registry/`。

## 维度与群系源

维度定义在 `data/dawnduskterminal/dimension/chrono.json`，群系源为 `dawnduskterminal:palette`。
`PaletteBiomeSource` 使用原版气候参数预设、晨昏线温度映射与追加气候点选择群系，再映射到本模组群系。
极带按 32 格切分，格子与群系成员的对应见 `world/PolarBandLayout`。
`noise_settings/chrono.json` 的 `default_fluid` 必须是 `dawnduskterminal:portal_fluid`，有多个 Mixin 依靠它识别维度。

## 世界生成补丁

数据包够不到的部分由 Mixin 接管：含水层与矿脉的调色板、天光上限、生物群的取色、结构的排除与排序。
数据包无法覆盖的原版硬编码由 Mixin 接管，详见 [世界生成补丁](reference/worldgen/implementation.md#世界生成补丁)。

## 客户端与渲染

`DdtClient.init` 挂客户端监听、模型层、着色器与渲染器。
跨模块的渲染基础设施在 `client/`：动画运行时入口、native 网格内核的 Java 侧、维度级雾与天空。
各模块的渲染器放在 `modules/<模块>/client/`。
`modules/ysm/` 为每个宿主提供双端共用的资源绑定，`YsmPackUser` 统一同步包选择、动作与外观。
模型原件按实体分包，布局见 [Bedrock / YSM 动画运行时](development/ysm/runtime.md#当前的文件布局)。

## 维度背景音乐

`client/ChronoMusic` 监听 `SelectMusicEvent`，沿用原版的背景音乐播放间隔。
原版准备播放下一首乐曲时，客户端才从 `ModSounds.musicPools` 返回的组别中等概率抽取一组。
原版声音管理器再从组内等概率选取一首乐曲。
有专属曲目的区域内，环境专属组、通用组和暮色森林组的入选概率各为三分之一。
在 Y = 0 的基岩隔层及其他没有专属曲目的区域，通用组和暮色森林组的入选概率各为二分之一。
通用组包含 `06_demo`、`encounter`、`field`、`onefish` 和 `theforest`。
暮色森林组直接引用暮色森林原有的九首背景音乐，保留各曲的原始音量，不复制音频文件。

除 Y = 0 外，`world/ChronoMusicRegion` 按下表顺序匹配玩家脚部所在的方块，以确定环境专属组。

| 条件 | 环境专属曲目 |
|---|---|
| Y ≥ 128 | `skygate`、`voyage`、`journey` |
| Y < 0 | `lift`、`parafox` |
| 0 < Y < 128 且位于地下 | `under1`、`under2` |
| 极昼系列，含白地及极昼海岸 | `sun`、`sun2` |
| 极夜系列，含蓝沙沙漠及极夜海岸 | `ash`、`smoke`、`pluto` |
| 雪地群系的地表 | `winter`、`santa` |
| 温和地表 | `lunalunar` |

浅层地下包括三种洞穴群系，以及头顶与高空带之间有至少三格连续岩土覆盖的位置。

雪地曲库按群系标签 `#dawnduskterminal:snowy_surface` 匹配，天气和脚下方块均不影响判定。
该标签收录雪原、积雪针叶林、雪林、积雪沙滩、积雪山坡、冰刺之地、冰封山峰、尖峭山峰、冻河和冻洋。
极夜系列优先于雪地标签，极夜雪滩仍使用极夜曲库。

温和地表曲库仅按群系标签 `#dawnduskterminal:calm_surface` 匹配。
该标签收录 11 个气候温和且没有自然敌对刷怪条目的地表群系，排除黑森林、红草树林和河海等群系。

首次到访仅按玩家所在的实际极昼群系判定，独立于常规选曲的高度条件和按坐标投影判定的极昼进度。
服务端在玩家附件 `visited_polar_dawn` 中保存到访记录，玩家死亡重生后仍保留该记录。
收到 `FirstSunPayload` 后，客户端将当前背景音乐在 6 秒内渐出，随后播放首访音乐。
若当时没有背景音乐，则立即播放首访音乐。
首访事件 `music.first_sun` 直接引用 `music.polar_dawn`，仅从极昼专属组中等概率抽取一首乐曲。
`./gradlew chronoMusicCheck` 检查各组曲目、音频解码和渐出过程。
`FirstSunTests` 检查各组的抽取名额、雪地与温和地表的群系名单、温和地表的刷怪表及到访记录的保存与复制。

## Mixin

`dawnduskterminal.mixins.json` 分别声明公共与客户端补丁。

按主题分组列于下，各补丁的效果写在对应专题里。

- 世界生成：`ChronoNoiseChunkMixin`、`ChronoCarverMixin`、`LavaAquiferPaletteMixin`、`NoiseChunkVeinPaletteMixin`
- 结构：`StructureExclusionMixin`、`FeatureSorterMixin`、`HollowTreeShaftMixin`、`HeightmapPlacementMixin`
- 天光与取色：`LightEngineSkyLightMixin`、`MonsterSpawnLightMixin`、`BiomeColorsPlantMixin`
- 流体与方块更新：`FluidReactionSuppressMixin`、`FluidStateUpdateSuppressMixin`、`LevelSetBlockReactionMixin`
- 传送门与瀑布：`PortalFrameMaterialMixin`、`TwilightPortalCatalystMixin`、`PortalWaterfall*Mixin`
- 客户端观感：`ClientLevelTimeOfDayMixin`、`ClientLevelSkyColorMixin`、`LevelRendererSkyAlignMixin`

`FluidStatusAccessor`、`DensityNoiseAccessor`、`PortalFrameAccess` 等仅为取值暴露。

## 结构与废弃矿井

本模组的结构由结构集与群系标签控制。
`structure/StructureExclusions` 只列出允许在晨昏线生成的外部结构，启动时检查这些注册项。
倒木、营地、树篱迷宫和小型空心矿山使用[独立的随机分布规则](reference/worldgen/structures.md#暮色森林结构的独立选址)。
`ModStructures` 注册 `dawnduskterminal:mining_hut` 与 `dawnduskterminal:mineshaft`。
件类型必须注册，否则既有区块中的结构无法反序列化。
巨型暮色橡树下的竖井件类型是 `hollow_tree_shaft`，由 `world/structure/` 下的类实现，挂在暮色森林的结构上，
规则见 [树下的竖井](reference/worldgen/structures.md#树下的竖井)。
挖矿小屋的模板尺寸和编辑约束见 [挖矿小屋模板](reference/worldgen/mining-hut-templates.md)。

## 事件与网络

服务端事件集中在 `server/DdtServerEvents`：会话起停、玩家进出与换维度、刻推进、伤害与击杀记录、淋雨与极寒。
跨模块网络负载在 `network/ModNetwork` 统一登记，模块内负载放在 `modules/<模块>/network/`。
游戏测试的空模板为 16×16×16，大实体与长距离建造使用 `ddt_large`。
运行和隔离要求见 [游戏内测试](development/testing.md#游戏内测试)。

## 已知遗留

`portal_sickness` 保留注册但不再施加，方向由 `stability` 决定。
`portal.cooldown_ticks` 与 `portal.entity_debuff` 保留用于兼容既有配置，当前没有读取方。
语言键 `death.attack.dawnduskterminal.portal` 与 `message.dawnduskterminal.searching` 当前未使用。
删除注册、配置键或存档字段须单独评估兼容性，不随文档精简实施。
