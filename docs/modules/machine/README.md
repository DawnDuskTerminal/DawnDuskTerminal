# 机器模块 `machine/`

[返回模块文档](../README.md)

本模块包含塔木机器、反建场、红篝火及其气场、砷铅铁火焰与「热情的暮光」流体。

## 内容

| 注册名 | 类 | 说明 |
|---|---|---|
| `e_115_regenerator` | `modules/machine/content/E115Regenerator` | 试验物品 115 再生机，含方块、方块实体与界面 |
| `antibuilder_type2` | `modules/machine/content/AntibuilderType2` | 反建器二型，产出「反建场」 |
| `antibuildblock_type2` | `modules/machine/content/AntibuildBlockType2` | 反建场里生出的那一格 |
| `towerdev_builder_type2` | `modules/machine/content/TowerdevBuilderType2` | 砷铅铁建造器二型 |
| `towerdev_built_type2` | `modules/machine/content/TowerdevBuiltType2` | 建造器建出来的那一格 |
| `campcarminitefire` | `modules/machine/content/CampCarminiteFire` | 红篝火，含方块实体与食材渲染 |
| `carminite_fire` | `modules/machine/content/CarminiteFire` | 砷铅铁火焰，由试验物品 052 炸出，没有物品形态 |
| `enthu_fluid` | `modules/machine/content/ScorchingTwilight`、`modules/machine/content/ScorchingTwilightFluid` | 流体方块、罐装物品与流体行为 |

## 注册与入口

- 注册表：`modules/machine/registry/MachineRegistry`，持 `BLOCKS`、`ITEMS`、`BLOCK_ENTITIES` 与 `MENUS` 四张表。
- 内容类：每件各自声明 `ID`，注册名一律由它拼出。

## 机制

| 子目录 | 职责 |
|---|---|
| `block/`、`block/entity/` | 方块与方块实体 |
| `inventory/` | 再生机的菜单 |
| `world/` | 反建场的场心登记、红篝火的溢出与消耗度倒转 |
| `client/` | 再生机界面、红篝火食材渲染、流体扩展 |

## 详细说明

- [塔木机器与场](tower-machines.md)：反建器、建造器、红篝火及其登记机制。
- [115 再生机](regenerator.md)：启动条件、再生速率、单槽容器与自动化。
- [方雷与砷铅铁火焰](../experiment/fields.md#方雷与砷铅铁火焰)：052 的爆炸、火焰与余烬。
- [热情的暮光](../../reference/portal.md#两种流体)：分布、流动与接触效果。

配方见 [合成与标签](../../reference/crafting/README.md)。
设计依据见 [世界观与内容设定](../../设定/README.md)。
