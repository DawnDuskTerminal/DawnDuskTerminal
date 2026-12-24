# 易矿与转换粉

[返回模块入口](README.md)

## 原料与配方

开采 [易矿矿石](../../reference/worldgen/ores.md#易矿) 可获得易矿。
矿石的方块 ID 为 `dawnduskterminal:transfore_ore`。
易矿的物品 ID 为 `dawnduskterminal:transfore`，用于一条烧炼配方与两条无序配方。

| 配方 | 摆法 | 产物 |
|---|---|---|
| `transfore_smelting` | 烧炼，200 tick、0.7 经验 | 暮色森林的转换粉（`twilightforest:transformation_powder`） |
| `potent_transformation_powder` | 无序：易矿 + 弦 + 光辉粉 + 稳定药水 | 1 强效转换粉 |
| `reversed_transformation_powder` | 无序：强效转换粉 + 狄拉克 | 1 逆转转换粉 |

几处容易看错的地方：

- 「弦」是本模组那只怪掉的材料（`dawnduskterminal:string`），不是原版的线
- 「稳定药水」是 `dawnduskterminal:stability_potion`，整瓶吃掉，**不退还玻璃瓶**：
  原版药水物品没有 `craftRemainder`，在无序配方里它就是普通原料
- 「狄拉克」是 `dawnduskterminal:dirac` 那件材料，不是狄拉克锭也不是狄拉克矿
- 转换粉写死暮色森林的 ID，因此暮色森林仍是必装依赖

`gametest/TransforeTests` 钉住这条链：矿石真的按战利品表掉易矿（精准采集掉方块本身、空手不掉），
烧炼与两条无序配方都走 `RecipeManager` 核对产物与数量，并按 ID 区分两条配方以防混淆。

## 投掷与转换

强效转换粉与逆转转换粉都是投掷物（`item/TransformationPowderItem`），物理照喷溅药水：
重力 0.05、出手俯仰 -20°、速度 0.5、散布 1.0，可堆叠 16（雪球与鸡蛋那一档）。
投掷物是同一个类 `modules/material/entity/TransformationPowderEntity`，方向由实体类型分——
`dawnduskterminal:potent_transformation_powder` 与 `dawnduskterminal:reversed_transformation_powder`。

`modules/material/world/TransformationBlast` 在命中位置处理半径为 5 格的球形区域。

### 效果与转换方向

| 项 | 强效转换粉 | 逆转转换粉 |
|---|---|---|
| 命中音效 | `twilightforest:item.twilightforest.transformation_powder.use`（暮色森林转换粉那一声，实际转发 `entity.zombie_villager.cure`） | 同左 |
| 粒子 | `glow` ×180 + `totem_of_undying` ×120 | `witch` ×240 |
| 连线 | 落点 → 每个小喷发点，用 `enchant` | 同一条线，用 `dripping_obsidian_tear` |
| 方块 | 晨昏线那一侧 → 主世界 | 主世界 → 晨昏线那一侧 |
| 易碎的苍穹 | → 水（`minecraft:water`） | → 不稳定液体（`portal_fluid`） |
| 群系 | 晨昏线副本 → 同名主世界格；蓝沙 → 沙漠；暮色森林 → 它占的那一格 | 主世界 → 同名副本；沙漠 → 蓝沙 |
| 活物 | 暮色森林那一侧 → 原版 | 原版 → 暮色森林那一侧 |

易碎的苍穹单列一行，因为它不是调色板里的一格：它是「不稳定液体 + 水」的**流体反应产物**
（见 `world/FluidReactions`），没有「另一侧的对应物」，只能拆回两种原料之一——
强效那瓶拆成水，反转那瓶拆成不稳定液体（`TransformationConversion#fragileCanopyMelt`）。

### 粒子与连线

粒子走原版那条 `sendParticles`，与喷溅药水、图腾爆炸同一套：
位置 = 喷发点 + 高斯 × 散布，速度 = 高斯 × `speed`。
但**真正决定一颗粒子怎么动的是它的 provider**，三种粒子对这份速度的接受程度是三套：

| 粒子 | provider | 它拿这份速度做什么 | 我们的参数 |
|---|---|---|---|
| `totem_of_undying` | `TotemParticle.Provider` | `xd/yd/zd` **原样收下**；摩擦 0.6、重力 1.25（往下拉）、寿命 60~72 tick | 散布 0.25、速度 1.0，**单发落在落点**——它自己会飞出去，不参与铺开 |
| `glow` | `GlowParticle.GlowSquidProvider` | **水平的两个分量被丢掉**，自己用 `0.5 − random` 给 ±0.5；只有竖直分量收下并乘 0.2；摩擦 0.96、无碰撞、寿命 8~40 tick | 散布 0.4、速度 1.0（只影响竖直那一点），拆 8 次小喷发 |
| `witch` | `SpellParticle.Provider` | 与辉光同一套：水平丢、自己 ±0.5，竖直收下乘 0.2；重力参数 −0.1（往上飘）、摩擦 0.96 | 散布 0.3、速度 0.5（竖直 0.1 格每 tick），拆 8 次小喷发 |

铺开的两种（辉光、女巫）拆成 8 次小喷发，取点在**半径的一半**以内（`SUB_BURST_REACH_RATIO = 0.5`）：
它们各自还会漂 1~3 格，取点若摊到整个半径，合起来的观感就比作用球还大一圈。
图腾不拆——它本来就在落点炸开、自己飞出去。

连线从落点拉到每个小喷发点，做法照项目里已有的那条线（`ExpowheelEntity#noteConeTarget`）：
沿线每隔 `0.3` 格取一点、每点一颗、`count = 1`，**三个偏移全给 0**。

- 强效用 `enchant`（`FlyTowardsPositionParticle`）：那三个偏移对它来说不是速度而是**落点偏移**，
  非 0 的粒子会从偏移处往回飘，线就散了；给 0 它才正好落在取样点上，再靠自己寿命里下沉的 1.2 格
  慢慢飘落
- 反转用哭泣的黑曜石的滴落 `dripping_obsidian_tear`：挂在取样点上，然后往下滴

`spread × 3`（高斯尾巴）仍要落在作用半径 5 格以内。
`gametest/TransformationPowderTests#particleBurstsUseTheRightIds` 检查粒子种类、分布范围与连线参数。

### 命中与流体判定

命中判定有两条：撞到方块或活物走原版投掷物那条，**碰到液体**由实体自己每 tick 查一次
（液体没有碰撞箱，原版那条看不见它）。所以射进水里会炸在水面那一格，不会一路穿到底。

但**自己那一侧的液体不算落点**：强效那瓶穿过水，反转那瓶穿过不稳定液体——那正是它们各自造出来的东西，
否则往刚造出来的水里再扔一瓶就会炸在半空。判断走 `FluidType`，源与流动两种都算同一种流体。

### 映射与写入

`modules/material/world/TransformationConversion` 集中定义转换关系，来源如下。

- 方块映射取自 [调色板对照表](../../reference/worldgen/biomes.md#附录原版方块到模组方块)。
  映射还包含 `ChronoOreRegistry` 登记的两档共十二种矿石。
  岩浆与热情的暮光（`enthu_fluid`）不参与转换；模组独有的矿（赤钼、狄拉克、carid、易矿）与混乱石、
  炽热的方块没有对应物，转换时原样留着，不会瞎猜一个替身
- 群系照「占位不改注册名」那条约定：副本的 ID 等于它顶替的原版群系，同一 ID 换命名空间即可。
  自建的几个里只有蓝沙有对应：`desert` 的同名副本被改成了自建 ID `blue_desert`，所以沙漠与蓝沙互相换；
  白地、极昼、极夜不参与。
  暮色森林侧按 [占位副本对照表](../../reference/worldgen/biomes.md#装了暮色森林内容的副本) 反向查找。
- 活物照暮色森林自己的数据图 `twilightforest:transformation_powder`（`TFDataMaps.TRANSFORMATION_POWDER`）。
  那张表里每一对都是双向的，代码只按「结果落在哪个命名空间」筛方向：
  强效那瓶只认结果落在 `minecraft:` 的，逆转那瓶只认结果落在 `twilightforest:` 的

几处实现上的约定：

- 方块换过去时把两边**同名**的属性照抄一遍（`copySharedProperties`）：霜层的层数、原木的 `axis`、
  草方块的 `snowy` 都因此保住，五层霜层不会压成一层
- 换液体时不立刻反应：整批写入外面套着 `world/FluidReactionGate`，它让
  `FluidInteractionRegistry#canInteract` 在写入期间一律回 `false`（`mixin/FluidReactionSuppressMixin`），
  于是「新流体挨着旧流体」的那一瞬间不算数，球内不会当场变出一层脆弱的苍穹。
  写完只对**球壳**补一次判定——球内那一格与它外侧那一格都交回 `canInteract`，
  范围外的液体照常与边界那一格自发反应，球心那一片则一动不动
- 群系走原版 `/fillbiome` 那条路（`ChunkAccess#fillBiomesFromNoise` 加 `BiomeResolver`），
  每个 4×4×4 生物群系单元问一次，只动已经载入的区块，改完 `resendBiomesForChunks` 同步给客户端
- 活物替换是「在旧实体位置摆一只新的、把位置朝向动量与自定义名带过去、旧的下线」。
  谁会被换完全由数据图决定：表外的实体（玩家、打出去的飞行物、船等等）没有对应物，天然不受影响，
  代码不额外挑类型

### 测试

`gametest/TransformationPowderTests` 检查以下行为。

- 方块可按表往返并保留同名属性，无对应条目的方块与岩浆不参与转换。
- 群系按两侧映射转换，其中沙漠对应蓝沙沙漠，实体按转换粉的方向筛选。
- 两种转换粉各自生成规定数量与种类的粒子。
- 转换只作用于球内，例如球内暮色大角羊变为原版羊，9 格外的方块不受影响。
- 替换流体后只在球面边界补做反应判定，球内仍为不稳定液体，边界反应生成易碎的苍穹。
