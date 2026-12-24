# 材料模块 `material/`

[返回模块文档](../README.md)

合成与炼制用的原料、中间产物，以及苍穹船。

## 内容

| 注册名 | 类 |
|---|---|
| 各类粉尘、宝石、锭、皮革、肉块与权杖弹药 | `modules/material/content/Materials` `ITEMS` |
| `potent_transformation_powder`、`reversed_transformation_powder` | `modules/material/content/Materials` |
| 两种恶魂皮方块 | `modules/material/content/LeatherBlocks` |
| `canopy_boat` | `modules/material/content/CanopyBoat` |

原料与中间产物主要用于合成与炼制，其他用途由物品类与数据包配方定义。
恶魂皮方块与同名方块物品共用注册名和 `block.` 翻译键。

## 注册与入口

- 注册表：`modules/material/registry/MaterialRegistry`，持 `BLOCKS`、`ITEMS` 与 `ENTITIES` 三张表。
- 内容类：`modules/material/content/CanopyBoat` 声明 `ID`；其余三件是集合类，没有统一的 `ID`。

## 机制

| 子目录 | 职责 |
|---|---|
| `entity/` | 苍穹船实体与转换粉投射物 |
| `item/` | 船物品、转换粉物品、恶魂肉物品 |
| `world/` | 转换粉的爆炸与方块转换 |
| `client/` | 苍穹船的渲染器 |

## 详细说明

- [苍穹船](canopy-boat.md)：放置、液体承载、乘员保护与船体渲染。
- [转换粉](transformation.md)：原料制备、投掷过程与双向映射。

其他配方见 [合成与标签](../../reference/crafting/README.md)。
设计依据见 [世界观与内容设定](../../设定/README.md)。
