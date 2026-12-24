# 奖杯模块 `trophy/`

[返回模块文档](../README.md)

三尊首领奖杯、十幅恶魂画与一尊可发射的游侠雕像。

## 内容

| 注册名 | 类 | 说明 |
|---|---|---|
| `hydra_trophy`、`ur_ghast_trophy`、`snow_queen_trophy` | `modules/trophy/content/Trophies` | 三尊首领奖杯，稀有度 `RARE`、防火 |
| `painting_ghast_1` … `painting_ghast_9`、`painting_ghast_2_sub` | `modules/trophy/content/Paintings` | 十幅画各自的实体类型 |
| 同上 | `modules/trophy/content/Trophies` | 十幅画的物品形态，一件只放自己那一幅 |
| `forest_ranger_figurine` | `modules/trophy/content/RangerFigurine` | 游侠雕像，红石触发后甩出抛物线并落地变回方块 |

画的物品与实体共用注册名，`PaintingVariantRegistry` 记录每幅画的变体键及其物品。
游侠雕像的方块与飞行实体也共用注册名，实体在 `modules/trophy/entity/RangerFigurineEntity`。

## 注册与入口

- 注册表：`modules/trophy/registry/TrophyRegistry` 持 `BLOCKS`、`ITEMS` 与 `ENTITIES` 三张表。
- 内容类：`modules/trophy/content/Trophies` 与 `modules/trophy/content/Paintings` 是集合类，没有统一的 `ID`。

## 详细说明

- [恶魂画](paintings.md)：变体与贴图、放置流程、原版兼容边界与测试。
- [游侠雕像](ranger-figurine.md)：红石发射、抛物线、铁砧伤害与测试。
- [世界观与内容设定](../../设定/README.md)：首领与画的内容设定。
