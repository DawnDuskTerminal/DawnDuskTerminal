# 食品模块 `food/`

[返回模块文档](../README.md)

本模块提供七种可疑蛋糕。
一块蛋糕由 8 片组成，单片物品既可摆放，也可直接食用。

## 内容

| 注册名 | 类 | 说明 |
|---|---|---|
| `sus_<口味>_cake` | `modules/food/content/SusCakes` `CAKES` | 七种口味的蛋糕方块 |
| `sus_<口味>_cake` | `modules/food/content/SusCakes` `SLICES` | 与上面同名的物品，一件即一片 |
| — | `block/SusCakeBlock` | 蛋糕方块类，按 `omnomnom` 记余片数，靠随机刻自己补片 |
| — | `item/SusCakeItem` | 取片与补片共用的物品类 |

七种口味为血橙、奶酪、樱桃奶酪、拉明顿、帕夫洛娃、菠萝与红丝绒。
`food/` 注册红丝绒蛋糕方块与单片物品，`experiment/` 只注册整块红丝绒蛋糕的物品。

## 注册与入口

- 注册表：`modules/food/registry/SusCakeRegistry`，持 `BLOCKS` 与 `ITEMS` 两张表。
- 内容类：`modules/food/content/SusCakes` 按口味表生成两张映射表，该集合类没有统一的 `ID`。

## 详细说明

- [七种可疑蛋糕与 107](cakes.md)：放置、分片、随机补片、营养、配方与资源。
