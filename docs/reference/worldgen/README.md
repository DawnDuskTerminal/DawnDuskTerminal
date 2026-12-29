# 世界生成与群系

[返回跨模块参考](../README.md)

维度的 ID 为 `dawnduskterminal:chrono`，生成类型为 `minecraft:noise`。
群系源为 `dawnduskterminal:palette`，地形设置为 `dawnduskterminal:chrono`。

该维度的实现思路是：将原版主世界的世界生成整份移植进本模组的命名空间，再将其中的方块替换为本模组的调色板方块。
相关的数据文件均位于 `src/main/resources/data/dawnduskterminal/` 目录下。

## 维度与生态

| 专题 | 内容 |
|---|---|
| [维度与地形](terrain.md) | 维度类型、地表规则、高度与空岛 |
| [矿石与矿脉](ores.md) | 易矿、主世界矿石副本与蛇形矿脉 |
| [群系选择与占位对照](biomes.md) | 气候选格、极温映射、占位来源与方块对照 |
| [群系刷怪与落点](spawning.md) | 群系刷怪表、生成阶段与夜侧条件 |
| [植被与地衣](plants.md) | 植被特征、天门松、地衣与模仿者 |
| [仙灵石竹](fairy-dianthus.md) | 生成、连接模型、色相与采收 |

## 结构与实现

| 专题 | 内容 |
|---|---|
| [结构生成、矿井与暮色橡树](structures.md) | 结构选址、树篱迷宫、空心矿山、废弃矿井与橡树竖井 |
| [挖矿小屋模板](mining-hut-templates.md) | 模板尺寸、结构件与编辑流程 |
| [挖矿小屋装配](mining-hut-assembly.md) | 布局、层间连通、高度、塔木变体与战利品 |
| [移植、补丁与排查](implementation.md) | 移植、标签、Mixin、缓存与已知问题 |
