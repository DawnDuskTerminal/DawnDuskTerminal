# 材料模块 `material/`

[返回模块文档](../README.md)

合成与炼制用的原料、中间产物，以及苍穹船。

## 内容

| 注册名 | 类 |
|---|---|
| 各类粉尘、宝石、锭、皮革、肉块与砷铅铁球 | `modules/material/content/Materials` `ITEMS` |
| `potent_transformation_powder`、`reversed_transformation_powder` | `modules/material/content/Materials` |
| 两种恶魂皮方块 | `modules/material/content/LeatherBlocks` |
| 活性恶魂皮家具 | `modules/material/content/CarminitedLeather` |
| `canopy_boat` | `modules/material/content/CanopyBoat` |
| 不稳定液体的渔获及备用物品 | `modules/material/content/Materials` |

原料与中间产物主要用于合成与炼制，其他用途由物品类与数据包配方定义。
恶魂皮方块与同名方块物品共用注册名和 `block.` 翻译键。

## 注册与入口

- 注册表：`modules/material/registry/ModMaterials`，持 `BLOCKS`、`ITEMS` 与 `ENTITIES` 三张表。
- `CanopyBoat` 与 `CarminitedLeather` 声明各自的 `ID`，其余内容类为集合类。

## 机制

| 子目录 | 职责 |
|---|---|
| `block/` | 活性恶魂皮床与桌子 |
| `entity/` | 苍穹船实体与转换粉投射物 |
| `item/` | 船物品、转换粉物品、恶魂肉物品 |
| `world/` | 转换粉的爆炸与方块转换 |
| `client/` | 苍穹船的渲染器 |

## 不稳定液体的渔获

[弦制钓鱼竿](../equipment/README.md#机制)在不稳定液体的源头和流动部分均可使用。
战利品表位于 `data/dawnduskterminal/loot_table/gameplay/fishing/portal.json`。
每次成功收竿时抽取一个物品。
本模组新增的五种渔获均可食用，每份恢复 2 点饥饿值和 1.2 点饱和度。

| 物品 | 注册名 | 权重 |
|---|---|---:|
| 阿氏刺尻鱼 | `purple_fish` | 20 |
| 纵纹锦 | `rainbow_fish` | 20 |
| 紫纹海刺水母 | `spotted_jellyfish` | 15 |
| 奇拉 | `cheela` | 15 |
| 衔尾虫 | `ouroboros_worm` | 10 |
| 紫颂果 | `minecraft:chorus_fruit` | 7 |
| 末影珍珠 | `minecraft:ender_pearl` | 3 |

`reserved_01` 至 `reserved_04` 是材料栏中的普通备用物品。
备用物品不进入渔获表。

## 活性恶魂皮与绯色钼粒

一块高塔恶魂皮与一粒绯色钼粒可无序合成为一块活性恶魂皮。
暮色森林拆解台和试验物品 051 均可将活性恶魂皮拆解为这两种原料。
九粒绯色钼粒在工作台上排成 3×3 方阵可合成为一枚绯色钼锭。

## 活性恶魂皮家具

玩家取得活性恶魂皮后即可解锁以下五项配方。
制作床和桌子时可混用不同种类的木板。

| 成品 | 工作台上的排列方式 | 数量 |
|---|---|---|
| 床 | 上排放三张皮，下排放三块木板。 | 1 |
| 桌子 | 顶排放三张皮，中列其余两格各放一块木板。 | 1 |
| 门 | 将六张皮排成两列三行。 | 3 |
| 活板门 | 将四张皮排成两列两行。 | 2 |
| 墙 | 将六张皮排成三列两行。 | 6 |

床沿用原版睡眠和重生规则，村民可以认领床头。
桌子占一格，台面可以支撑花盆等方块。
门和活板门均可用手或红石开合。

家具统一使用 16×16 贴图。
床头的枕头直接绘制在 `carminited_leather_bed_head` 上，与床尾的 `carminited_leather_cover` 齐平。
桌面和墙顶使用 `carminited_leather_surface`，表皮贴图均参考白地的乳白色调。
表皮边缘有红色垂条，下方露出连续的红色内层。
床脚、桌柱与底座的侧面使用纵向纤维贴图 `carminited_leather_fiber`。
床、桌子和墙底面的 `carminited_leather_lining` 参考了母机下表面由外向内渐暗的红色组织。

门的上下两段各用一个长方体，窗孔仅由贴图的透明像素形成。
活板门使用单片门板，平放和竖放各有专用贴图，正反面的透明像素相互对齐。
平放时顶面为白色，底面为红色，四边的垂条以零厚度的贴面向下延伸。
竖放时正反两面的下半部均露出红色内层。

## 详细说明

- [苍穹船](canopy-boat.md)：放置、液体承载、乘员保护与船体渲染。
- [转换粉](transformation.md)：原料制备、投掷过程与双向映射。

其他配方见 [合成与标签](../../reference/crafting/README.md)。
设计依据见 [世界观与内容设定](../../设定/README.md)。
