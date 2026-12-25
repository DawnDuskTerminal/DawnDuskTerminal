# 试验物品模块 `experiment/`

[返回模块文档](../README.md)

编号 001 至 115 的试验物品，以及它们的方块、方块实体、界面与音效协议。

## 注册与资源约定

内容按编号升序注册与展示。
每条内容声明自己的注册名标识，由 `./gradlew contentIdCheck` 检查。
有独立行为的物品单独登记；简单物品分为 32 项有独立图标的物品与 40 项使用 `experiment_temp.png` 占位图标的物品。
物品模型与图标表须与上述分类一致。

试验物品栏按编号显示 001 至 114，115 直接引用暮色森林的试验物品 115。
试验物品栏位于主栏目之后；未声明相对位置的栏目按注册名字母序排列，注册顺序不能保证栏目相邻。
博览轮舞、可疑蛋糕与 115 再生机没有独立试验序号，位于主栏目。
104 的半块不进入创造栏。

| 内容 | 目录 |
|---|---|
| 方块状态 | `assets/dawnduskterminal/blockstates/` |
| 方块模型 | `assets/dawnduskterminal/models/block/` |
| 物品模型 | `assets/dawnduskterminal/models/item/` |
| 方块战利品表 | `data/dawnduskterminal/loot_table/blocks/` |

游戏内测试的隔离要求见 [游戏内测试](../../development/testing.md#游戏内测试)。
模型原件及动画约束见 [Bedrock / YSM 动画运行时](../../development/ysm/runtime.md)。

## 详细说明

| 专题 | 内容 |
|---|---|
| [基础物品与食物](items.md) | 盘子、杯子、植物、可食用方块与 076 反应方块 |
| [拆解与食物加工](processing.md) | 051 拆解台与 004 食物加速熔炉的容器、配方与界面 |
| [武器与手持工具](equipment.md) | 长矛、盾、护甲、飞刃、博览轮舞及其他手持工具 |
| [持续施放与演奏](audio.md) | 055、095 与 056 的施放、网络音效与乐句 |
| [方雷与立方压制场](fields.md) | 052 方雷、砷铅铁火焰及 065、069 压制场 |

107 的整块红丝绒蛋糕见 [可疑蛋糕](../food/cakes.md#试验物品-107)。
与 115 配套的设备见 [115 再生机](../machine/regenerator.md)。
配方见 [合成与标签](../../reference/crafting/README.md)。
设计依据见 [世界观与内容设定](../../设定/README.md)。
