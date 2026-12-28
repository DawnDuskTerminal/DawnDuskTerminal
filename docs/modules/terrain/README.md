# 地形模块 `terrain/`

[返回模块文档](../README.md)

地形方块、矿石与植被：调色板所用的整块石材、石材衍生的装饰方块、各类植物与霜层。

## 内容

| 类 | 说明 |
|---|---|
| `TerrainProperties` | 模块内方块共用的属性构造（石材、原木、台面、树叶、树苗、草方块、泥土、雪层） |
| `modules/terrain/content/TerrainStones` | 苍穹石、赭石、绿片岩、切制绿片岩、榴辉岩、紫苏岩、暮光石、粉砂岩与橙大理石 |
| `modules/terrain/content/RosyGround` | 霞草方块、霞土与霞耕地 |
| `modules/terrain/content/Sands` | 路之沙与无意识之沙 |
| `modules/terrain/content/ChaosStone`、`modules/terrain/content/BlazingBlock` | 混沌石、炽热块 |
| `modules/terrain/content/TowerWood`、`modules/terrain/content/Countertops` | 塔木四块、黑木台面 |
| `modules/terrain/content/SkygatePine` | 天门松木家族 |
| `modules/terrain/content/Sunflowers`、`modules/terrain/content/NightGlowBush` | 花盘与茎、夜光灌木 |
| `modules/terrain/content/FairyDianthus`、`modules/terrain/content/Lichen` | 仙灵石竹、地衣与模仿者 |
| `modules/terrain/content/CanopyFrost`、`modules/terrain/content/ScarletMolybdenumOre` | 苍穹冰与霜、猩红钼矿 |
| `modules/terrain/content/WroughtIronGlass` | 锻铁玻璃与它的活板门 |
| `modules/terrain/ore/content/OverworldOres`、`modules/terrain/ore/content/OwnOres` | 主世界矿石的调色板移植与本模组自有矿石 |

## 霞草方块、霞土与霞耕地

霞草上方的亮度达到 9 时，每次随机刻会按原版草方块的范围尝试四次扩散。
只有霞土能被转化，原版泥土保持不变。
上方完全遮光或被满格流体覆盖时，霞草会枯萎为霞土。
单层雪和单层苍穹霜均可保留草皮，并显示覆雪外观。

上方为空气时，对霞草使用骨粉可生成草丛和群系花卉。
羊采食霞草后会留下霞土，采食是否改变地面遵循生物破坏规则。
霞草和霞土都可以用锄头开垦为霞耕地，也可以用锹压成原版土径。
用水瓶对霞土使用可将其转化为泥巴。

霞耕地沿用原版耕地的灌溉范围和作物生长规则，湿度达到 7 时显示湿润的垄面。
晨昏线维度中的霞耕地通过 `ChronoRain.isExposed` 判断能否获得雨水灌溉。
霞耕地受踩踏、被实心方块覆盖或在没有作物时干涸，均会退化为霞土。
挖掘霞耕地可获得一块霞土。
上述行为的测试入口为 `RosyGroundTests`。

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

## 塔木连接纹理

镶边塔木、封装塔木梁、錾制塔木梁与警示塔木各自连接同种方块，也能连接相邻的塔木机关。
四种方块的六个面均按同一规则选择 47 格图集中的边与角。
只有塔木侧的纹理随邻格变化，机关保留自身的外观与连接规则。

暮色森林的消失、重现、锁定、建造与反建系列均可连接，包括建造与反建产生的方块。
砷铅铁反应堆、恶魂陷阱、封装射焰方块与封装烟雾器也可连接。
本模组的二型建造与反建系列、锁定方块、无人机构建方块和 115 再生机均可连接。
试验物品 052、065、069 与 076 分别沿用反应堆或反建器的外观或功能，也参与连接。
重现方块与锁定方块缩小时，邻接的塔木恢复边框。
机关名单与连接规则见 `TowerWoodConnections`。
警示塔木的顶面保留原有警戒纹，底面和四个侧面沿用封装塔木梁的连接纹理。
侧面每格的最上方另有两像素高的黑黄警戒线。

## 塔木符文

一般物品栏收录 17 种装饰符文，均可用熔炉烧炼获得。
其中 16 种以对应的机关方块为原料，每次烧炼耗时 200 刻，产出一枚符文。
暮色森林的坚固消失方块没有物品形态，因此坚固消失符文由消失符文再次烧炼获得。
反建符文、建造符文二型、反建符文二型及试验物品 052、065、069 的符文属于 T2 及以上等级。
博览之环配方通过 `#dawnduskterminal:tower_runes/tier_2_or_higher` 判定符文是否符合等级要求。
试验物品 076、构建方块、临时构建方块与反建方块仍可连接塔木，但没有对应的符文。
符文可以独立放置，也可以右键镶嵌在上述四种完整塔木上。
每块塔木只能镶嵌一枚符文，六个面显示同一图案。
生存模式下，空手即可瞬间取下符文并获得对应物品，再次挖掘才会破坏塔木。
独立方块与镶嵌状态均无机关功能。

`TowerRuneSprites` 在图集加载时去除机关侧面的木衬底和警戒线。
手持物品显示单张侧面图案，独立方块与塔木表层复用同一图案。
资源包可以在 `textures/block/tower_rune_<名称>.png` 提供独立的符文贴图。

## 详细说明

- [地形方块与矿石](palette.md)：地表规则、群系映射与矿石注册的分工。
- [向日葵、月葵与鬼花](sunflowers.md)：花盘、掉落、花盆、鬼花行为、射弹与武器。
