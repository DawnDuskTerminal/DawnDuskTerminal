# 奖杯模块 `trophy/`

[返回模块文档](../README.md)

本模块包含三尊首领奖杯、十幅恶魂画、可发射的游侠雕像和两种石质盔甲雕像。

## 内容

| 注册名 | `modules/trophy/content/` 下的类 | 说明 |
|---|---|---|
| `hydra_trophy`、`ur_ghast_trophy`、`snow_queen_trophy` | `Trophies` | 三尊首领奖杯，稀有度 `RARE`，具有防火属性 |
| `painting_ghast_1` … `painting_ghast_9`、`painting_ghast_2_sub` | `Paintings` | 十幅画各自的实体类型 |
| 同上 | `Trophies` | 每件物品只能放置对应的画。 |
| `forest_ranger_figurine` | `RangerFigurine` | 游侠雕像受红石信号触发后沿抛物线飞行，落地后恢复为方块。 |
| `canopy_stone_armor_statue` | `ArmorStatue` | 苍穹石盔甲雕像 |
| `charnockite_armor_statue` | `ArmorStatue` | 紫苏岩盔甲雕像 |

画的物品与实体共用注册名，`ModPaintingVariants` 记录每幅画的变体键及其物品。
游侠雕像的方块与飞行实体也共用注册名，实体在 `modules/trophy/entity/RangerFigurineEntity`。

## 注册与入口

- `modules/trophy/registry/ModTrophies` 负责注册方块、方块实体、物品与实体。
- 内容类：`modules/trophy/content/Trophies` 与 `modules/trophy/content/Paintings` 是集合类，没有统一的 `ID`。

## 详细说明

- [恶魂画](paintings.md)：变体与贴图、放置流程、原版兼容边界与测试。
- [游侠雕像](ranger-figurine.md)：红石发射、抛物线、铁砧伤害与测试。
- [盔甲雕像](armor-statue.md)介绍装备操作、下落伤害与活盔甲的唤醒条件。
- [世界观与内容设定](../../设定/README.md)：首领与画的内容设定。
