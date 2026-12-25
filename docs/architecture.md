# 架构总览

本模组基于 NeoForge，新增没有昼夜更替的「晨昏线」维度。
太阳高度由玩家坐标在晨昏线法向上的投影决定，不随时间变化。
地形采用移植的主世界生成流程，方块由本模组调色板替换。
各模块的职责见 [模块文档](modules/README.md)。
构建与故障恢复见 [开发与构建](development/README.md)。

## 目录与模块职责

包名统一为 `com.dawnduskterminal`，各内容模块位于 `modules/` 下，机制目录与 `modules/` 同级。

| 目录 | 职责 |
|---|---|
| `modules/` | 十个内容模块与非内容适配模块 `ysm/` |
| `world/` | 跨模块的世界生成与环境规则：晨昏线、气候、群系源、天气、结构规划的数据部分 |
| `client/` | 跨模块的客户端基础设施：动画运行时入口、渲染批次、维度级视觉效果 |
| `mixin/` | 跨模块共用的硬编码补丁；模块专属补丁放在 `modules/<模块>/mixin/` |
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

模组主类在启动时依次调用各注册表、网络负载与配置的注册入口。
流体反应与药水的发射器行为在通用初始化阶段补上，客户端额外初始化一次客户端入口。
服务端与客户端的事件监听都在主类里一次性挂完，不分散到内容类。
配置定义、默认值与兼容键见 [配置项](development/configuration.md)。

每个注册类别对应一个注册类，资源 ID 一律由模组的命名空间入口生成。
每个内容类必须被显式初始化一次，注册条目才会被收集。

## 内容模块

| 模块 | 内容 | 文档 |
|---|---|---|
| `experiment/` | 编号 001 至 115 的试验物品及其方块、界面与音效 | [试验物品模块](modules/experiment/README.md) |
| `food/` | 七种可疑蛋糕 | [食品模块](modules/food/README.md) |
| `machine/` | 塔木机器、两种场与红篝火 | [机器模块](modules/machine/README.md) |
| `equipment/` | 六套材料装备与独立武器 | [装备模块](modules/equipment/README.md) |
| `terrain/` | 调色板地形方块、矿石与植被 | [地形模块](modules/terrain/README.md) |
| `material/` | 原料与中间产物、转换粉、苍穹船 | [材料模块](modules/material/README.md) |
| `trophy/` | 三尊首领奖杯、十幅恶魂画与游侠雕像 | [奖杯模块](modules/trophy/README.md) |
| `creature/` | 六种生物与液面异常 | [生物模块](modules/creature/README.md) |
| `portal/` | 三条传送线路 | [传送门模块](modules/portal/README.md) |
| `fluid/` | 两种流体、装饰瀑布与苍穹罐 | [流体模块](modules/fluid/README.md) |

模块内类数不超过 12 时扁平放置，超过 12 时按 `block/`、`item/`、`entity/`、`registry/`、`client/` 分层。
各模块的注册表位于 `modules/<模块>/registry/`，跨模块共享的注册表留在 `registry/`。

## 维度与群系源

维度定义在 `data/dawnduskterminal/dimension/chrono.json`，群系源为 `dawnduskterminal:palette`。
群系源使用原版气候参数预设、晨昏线温度映射与追加气候点选择群系，再映射到本模组群系。
极带按 32 格切分。
`noise_settings/chrono.json` 的 `default_fluid` 必须是 `dawnduskterminal:unstable_liquid`，多个补丁依靠它识别维度。

## 世界生成补丁

数据包够不到的部分由补丁接管：含水层与矿脉的调色板、天光上限、群系的取色、结构的排除与排序。
详见 [世界生成补丁](reference/worldgen/implementation.md#世界生成补丁)。

## 客户端与渲染

客户端入口挂客户端监听、模型层、着色器与渲染器。
跨模块的渲染基础设施在 `client/`：动画运行时入口、native 网格内核的 Java 侧、维度级雾与天空。
各模块的渲染器放在 `modules/<模块>/client/`。
`modules/ysm/` 为每个宿主提供双端共用的资源绑定，统一同步包选择、动作与外观。
模型原件按实体分包，布局见 [Bedrock / YSM 动画运行时](development/ysm/runtime.md#当前的文件布局)。

## 补丁

补丁清单分公共与客户端两组声明。

按主题分组，各补丁的效果写在对应专题里：

- 世界生成：含水层与矿脉的调色板、噪声洞穴与雕刻器的接管
- 结构：结构排除、特征排序、树下竖井与高度图放置
- 天光与取色：天光上限、怪物生成光照与植物着色
- 流体与方块更新：流体反应与状态更新的抑制、放置方块后的反应
- 传送门与瀑布：门框材料、传送门催化剂与瀑布相关的若干处
- 客户端观感：时间、天空颜色与天空对齐

另有若干只读访问器，作用只是取到原版私有字段。

## 结构与废弃矿井

结构白名单只有一份，启动时校验引用，缺失时记录日志。
注册了 `dawnduskterminal:mining_hut` 与 `dawnduskterminal:mineshaft` 两个结构。
件类型必须注册，否则既有区块中的结构无法反序列化。
巨型暮色橡树下的竖井件类型是 `hollow_tree_shaft`，挂在暮色森林的结构上，
规则见 [树下的竖井](reference/worldgen/structures.md#树下的竖井)。
挖矿小屋的模板尺寸和编辑约束见 [挖矿小屋模板](reference/worldgen/mining-hut-templates.md)。

## 事件与网络

服务端事件集中在服务端事件入口：会话起停、玩家进出与换维度、刻推进、伤害与击杀记录、淋雨与极寒。
跨模块网络负载统一登记，模块内负载放在模块自己的 `network/` 目录。
游戏测试的空模板为 16×16×16，大实体与长距离建造使用 `ddt_large`。
运行和隔离要求见 [游戏内测试](development/testing.md#游戏内测试)。

## 已知遗留

`portal_sickness` 保留注册但不再施加，方向由 `stability` 决定。
`portal.cooldown_ticks` 与 `portal.entity_debuff` 保留用于兼容既有配置，当前没有读取方。
语言键 `death.attack.dawnduskterminal.portal` 与 `message.dawnduskterminal.searching` 当前未使用。
删除注册、配置键或存档字段须单独评估兼容性，不随文档精简实施。
