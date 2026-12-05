# 地形模块 `terrain/`

[返回模块文档](../README.md)

地形方块、矿石与植被：调色板所用的整块石材、石材衍生的装饰方块、各类植物与霜层。

## 内容

| 类 | 说明 |
|---|---|
| `TerrainProperties` | 模块内方块共用的属性构造（石材、原木、台面、树叶、树苗、草方块、泥土、雪层） |
| `modules/terrain/content/TerrainStones` | 苍穹石、赭石、绿片岩、切制绿片岩、榴辉岩、紫苏岩、暮光石、粉砂岩与橙大理石 |
| `modules/terrain/content/RosyGround` | 昼侧草方块与泥土，草方块带 `snowy` 状态 |
| `modules/terrain/content/Sands`、`modules/terrain/content/ChronoBedrock` | 路之沙与无意识之沙、晨昏地壳 |
| `modules/terrain/content/ChaosStone`、`modules/terrain/content/BlazingBlock` | 混沌石、炽热块 |
| `modules/terrain/content/TowerWood`、`modules/terrain/content/Countertops` | 塔木四块、黑木台面 |
| `modules/terrain/content/SkygatePine` | 天门松木家族 |
| `modules/terrain/content/Sunflowers`、`modules/terrain/content/NightGlowBush` | 花盘与茎、夜光灌木 |
| `modules/terrain/content/FairyDianthus`、`modules/terrain/content/Lichen` | 仙灵石竹、地衣与模仿者 |
| `modules/terrain/content/CanopyFrost`、`modules/terrain/content/ScarletMolybdenumOre` | 苍穹冰与霜、猩红钼矿 |
| `modules/terrain/content/WroughtIronGlass` | 锻铁玻璃与它的活板门 |
| `modules/terrain/ore/content/OverworldOres`、`modules/terrain/ore/content/OwnOres` | 主世界矿石的调色板移植与本模组自有矿石 |

## 注册与入口

- 注册表：`modules/terrain/registry/ModTerrain` 持 `BLOCKS`、`ITEMS` 与 `ENTITIES`；
  `modules/terrain/ore/registry/ModChronoOres` 持矿石的 `BLOCKS` 与 `ITEMS`。
- 内容类：每件各自声明 `ID`；`TerrainProperties` 只有静态方法。

## 机制

| 子目录 | 职责 |
|---|---|
| `block/`、`block/entity/` | 方块类与花盘方块实体 |
| `item/` | 需要自定义放置或提示的物品类 |
| `entity/` | 鬼花的射弹 |
| `world/` | 花盘、仙灵石竹与地衣片的特征与生成 |
| `client/` | 花盘与台面模型、树叶与地衣的着色、玉（Jade）提示 |

## 详细说明

- [地形方块与矿石](palette.md)：地表规则、群系映射与矿石注册的分工。
- [向日葵、月葵与鬼花](sunflowers.md)：花盘、掉落、花盆、鬼花行为、射弹与武器。
