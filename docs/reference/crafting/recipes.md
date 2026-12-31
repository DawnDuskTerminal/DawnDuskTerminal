# 方块、装备与试验物品配方

[返回合成与标签](README.md)

## 远程武器

三种武器均在工作台中有序合成，每次产出一件。
下表按从左至右的顺序列出每排的材料，「空」表示该格不放置物品。
玩家取得中央格所需的弓或权杖时，即可解锁对应配方。

| 产物 | 上排 | 中排 | 下排 |
|---|---|---|---|
| 火箭机弩 | 天门松原木、赭石、天门松原木 | 弦、三发弓、弦 | 空、鞣制皮革、空 |
| 棱镜权杖 | 天空切片、澄澈之物、天空切片 | 空、暮光权杖、空 | 空、烈焰棒、空 |
| 血泪 | 炽热之泪、试验物品 072、炽热之泪 | 活性恶魂皮、吸血权杖、活性恶魂皮 | 空、绯色钼锭、空 |

火箭机弩所需的两根弦均为 `dawnduskterminal:string`。

## 恶魂望远镜

玩家取得原版望远镜后即可解锁配方，每次合成一支恶魂望远镜。
左右两格各自接受 `#dawnduskterminal:ghast_leathers` 中的高塔恶魂皮或活性恶魂皮，允许混用。

| 左列 | 中列 | 右列 |
|---|---|---|
| 任意恶魂皮 | 望远镜 | 任意恶魂皮 |
| 空 | 试验物品 088 | 空 |
| 空 | 砷铅铁锭 | 空 |

## 弦制钓鱼竿

取得弦后即可解锁配方。
将两份 `dawnduskterminal:string` 与一根 `minecraft:fishing_rod` 分放在三个合成格中，无须排列顺序。
`StringFishingRodRecipe` 保留原竿的物品组件，包括附魔、诅咒、自定义名称和耐久损耗。

## 夜蛾、死人羽扇与大号角

三种物品均在工作台中有序合成，每次产出一件。
玩家取得中央格所需的物品后，即可解锁对应配方。
下表按从左至右的顺序列出每排的材料。

| 产物 | 上排 | 中排 | 下排 |
|---|---|---|---|
| 夜蛾 | 卡里德、光辉粉、卡里德 | 黏胶史莱姆液滴、月光蠕虫女王、黏胶史莱姆液滴 | 渡鸦羽毛、刺莓、渡鸦羽毛 |
| 死人羽扇 | 三枚魔法地图核心各占一格 | 卡里德、孔雀羽扇、卡里德 | 易矿、尸化精华、易矿 |
| 大号角 | 赭石、漏斗、赭石 | 骑士金属锭、瓦解之号角、骑士金属锭 | 仅在中央放置活根 |

## 书籍与符文

试验物品 042 和 079 各自沿用一个注册名，物品栈以 `dawnduskterminal:book_origin` 组件记录来源。
空白书为 `blank`，宝箱原本为 `chest`，抄本为 `copy`，三者分别堆叠。
受损武器与一本对应的原本或抄本在工作台上无序合成时，恢复全部耐久度并保留附魔等组件。
043、057 和 066 使用 042，095 和博览轮舞使用 079。
塔木仓库书架箱中的 042 由 `minecraft:set_components` 标记为原本。
079 原本暂未加入战利品表。
抄写消耗一本同类空白书和一本原本，产出两本抄本。
下表中的 042 和 079 均可使用原本或抄本，空白书仅供抄写。

| 无序合成的原料 | 产物 |
|---|---|
| 3 张纸、镶边塔木 | 塔木书 |
| 塔木书、042 原本、炽热之泪、渡鸦羽毛 | 2 本 042 抄本 |
| 042、058、喷火符文 | 043 |
| 042、058、恶魂陷阱符文 | 066 |
| 042、058、重现符文、主手攻击伤害至少为 7 的剑 | 057 |
| 074、任意生肉（`#c:foods/raw_meat`） | 2 个 074 |
| 074、纸 | 2 个 077 |
| 3 个 077、活性恶魂皮 | 血肉书 |
| 血肉书、079 原本、炽热之泪、渡鸦羽毛 | 2 本 079 抄本 |
| 079、055、072、任意暮色森林唱片、生命符咒一级 | 095 |
| 079、057、博览之环、生命符咒一级 | 博览轮舞 |
| 反建方块、血鲁珀特 | 反建方块二型 |

合成博览之环时，中央放置 `hui_ingot`，外圈放置八枚[塔木符文](../../modules/terrain/README.md#塔木符文)。
八枚符文中至少有一枚须达到 T2 级，位置不限，种类可以重复。
反建器二型的有序合成布局如下。

| 左列 | 中列 | 右列 |
|---|---|---|
| 封装塔木 | 砷铅铁建造器 | 封装塔木 |
| `hui_ingot` | 反建方块二型 | `hui_ingot` |
| 封装塔木 | 侦测器 | 封装塔木 |

简体中文的锭与同材质装备使用私用区码位 `U+E42D`，字形由左侧的「钅」与右侧的「回」组成。
默认字体通过位图 `dawnduskterminal:font/hui.png` 提供该字形。

## 五 天门松木家族

天门松照苍穹木配齐：原木、去皮原木、木、去皮木、空心原木。
木的六面都用 `block/skygate_pine_log` 张贴图，不单独出一张，与 `minecraft:oak_wood` 的做法相同。

| 文件 | 内容 |
|---|---|
| `recipe/skygate_pine_wood.json` | 4 原木 → 3 木 |
| `recipe/stripped_skygate_pine_wood.json` | 4 去皮原木 → 3 去皮木 |
| `recipe/hollow_skygate_pine_log.json` | 石切机，原木 → 空心原木 |

去皮走 `data/neoforge/data_maps/block/strippables.json`：原木→去皮原木、木→去皮木两条映射都写在那里。

标签分三层，缺一层就会出现「配方不认、斧子不快、僵尸门都拆不动」这类问题。

| 标签 | 内容 |
|---|---|
| `minecraft:logs` 与 `minecraft:logs_that_burn`（方块与物品各一份） | 原木、去皮原木、木、去皮木 |
| `minecraft:stripped_logs`（方块与物品各一份） | 去皮原木、去皮木 |
| `minecraft:mineable/axe` | 上述四块加三块空心原木 |
| `minecraft:climbable` | 攀爬版空心原木；缺了它挂上梯子也爬不动 |
| `dawnduskterminal:skygate_pine_logs`（方块与物品各一份） | 原木家族四块，照暮色森林按树种分标签的习惯 |
| `dawnduskterminal:hollow_logs` | 三块空心原木 |

## 六 空心原木

照暮色森林移植：一块「木头」实际是三个方块，共用一个物品 `hollow_skygate_pine_log`。

| 方块 | 状态 | 说明 |
|---|---|---|
| `hollow_skygate_pine_log_horizontal` | `axis` + `variant`（五种） | 躺着的空心原木，能钻进去 |
| `hollow_skygate_pine_log_vertical` | `waterlogged` | 立着的空心原木，从顶上跳进去 |
| `hollow_skygate_pine_log_climbable` | `facing` + `variant`（三种） | 挂藤或梯子的那面 |

`variant` 的取值：横放那一块是 `empty`、`moss`、`moss_and_grass`、`snow`、`waterlogged` 五种；
攀爬那一块是 `vine`、`ladder`、`ladder_waterlogged` 三种。

- 放置：`item/HollowLogItem` 按点击面分派，点顶面或底面放竖向那块，点侧面放横向那块。
- 挖下来的掉落：`BlockItem#registerBlocks` 把三块都映射回同一件物品，因此不会出现三种掉落物。
- 横向那块往洞里塞苔藓毯、草、雪球分别切到 `moss`、`moss_and_grass`、`snow`，铁锹铲雪、剪刀收苔藓退回 `empty`。
- 竖向那块往洞里塞藤或梯子会整块换成攀爬版，剪掉再换回来。
- 苔藓与积雪直接取暮色森林的贴图：`twilightforest:block/mosspatch`、`moss_overhang`、`snow_overhang`。
  塞苔藓用的是暮色森林的 `moss_patch` 物品，剪刀回收的也是它，因此不需要另画贴图。
- 与暮色森林的差别只剩水的表示：这边直接用 `variant` 或 `waterlogged` 这一档，那边另有一层接口在三种方块之间搬水。
- 攀爬版必须进 `minecraft:climbable` 标签。
  梯子只是模型里的一层薄板，方块本身没有爬行逻辑，标签缺了这一项就只看得到梯子、爬不上去。

`SkygateWoodTests` 断言放置分派与掉落映射，`SkygatePineTests` 断言树上的枝用的是木。

## 七 试验物品的烧炼

烧炼配方位于 `data/dawnduskterminal/recipe/`，命名为 `<试验物品>_smelting.json`。
003、005、009、013 分别烧成铜锭、土、骨粉与砷铅铁锭，其他特殊产物如下。

| 配方 | 输入 | 产物 |
|---|---|---|
| `experiment_060_smelting` | 金探针 | `minecraft:gold_ingot` |
| `experiment_015_smelting` | 试验物品 015 | 通用标签 `c:ingots/silver` 里的第一个物品 |
| `experiment_059_smelting` | 铂催化网格 | 通用标签 `c:ingots/platinum` 里的第一个物品 |

060 是无条件的，另外两条要「这一局里存在那种金属」才成立。

### 产物为什么写标签

原版配方的产物必须是写死的物品 ID，而银与铂不是原版材料：整合包装了什么模组，银锭就是哪一个 ID。
写死某一个模组的 ID，换个整合包就不成立；为每个可能的模组各写一条配方又会撞出重复配方——
同一个输入出现多条匹配，熔炉取哪一条不确定。

所以这两条用本模组自己的配方类型 `dawnduskterminal:tag_smelting`（`crafting/TagSmeltingRecipe`，
序列化器注册在 `registry/ModRecipeSerializers`），配方的 `result_tag` 写通用标签：

```json
{
  "type": "dawnduskterminal:tag_smelting",
  "ingredient": { "item": "dawnduskterminal:experiment_015" },
  "result_tag": "c:ingots/silver",
  "experience": 0.7,
  "cookingtime": 200
}
```

规则只有三条：

- `getType()` 仍然是 `minecraft:smelting`：熔炉与别的模组都按这个类型取配方，取出来当 `SmeltingRecipe` 用，
  所以这个类继承的是 `SmeltingRecipe`，只换掉 `getSerializer()`；
- 标签不存在或者是空的（这一局里没有银、没有铂）时 `matches` 直接回 `false`，对熔炉来说等于这条配方不存在，
  输入物不会被吞掉；
- 标签里有东西时，产物是标签里的第一个物品，`assemble` 与 `getResultItem` 都按它现查。

`gametest/TagSmeltingTests` 钉住三件事：060 一定烧得出金锭；没有银与铂的环境里 015 与 059 匹配不上
（配方本身在数据里，靠标签为空关掉）；把同一条配方的标签换成原版自带的 `c:ingots/gold` 时能烧出金锭，
证明「标签里有东西就烧得出」那一半。

如果某个模组提供了银锭却没有把银锭加进 `c:ingots/silver`，那条配方就烧不出来，需要在那边补标签。

## 八 苍穹船与狄拉克精炼粉

以下配方均位于 `data/dawnduskterminal/recipe/`。

### 苍穹船

| 配方 | 摆法 | 产物 |
|---|---|---|
| `canopy_boat` | 原版船那个 U 形，五块苍穹锭（`"a a"` / `"aaa"`） | `canopy_boat` |

船体与流体承载规则见 [苍穹船](../../modules/material/canopy-boat.md)。

### 狄拉克精炼粉

| 配方 | 内容 | 产物 |
|---|---|---|
| `dirac_mix` | 无序：苍穹锭 + 混乱石 + 狄拉克 + 弦 | `dirac_mix` |
| `dirac_mix_smelting` | 烧炼，200 tick、0.7 经验 | `dirac_ingot` |

狄拉克锭只能通过精炼粉链取得，不提供狄拉克直接烧炼或高炉炼锭的配方。

「弦」是本模组那只怪掉的材料（`dawnduskterminal:string`），不是原版的线。

### 玻璃剑

暮色森林的 `twilightforest:glass_sword` 原本只能靠拆解得到，这里补一条有序配方：

```text
        易碎的苍穹  凝固的苍穹
易碎的苍穹  凝固的苍穹
苍穹剑      锻铁锭
```

对应 `glass_sword.json` 的 `" ab"` / `"ab "` / `"cd "`：`a` 是 `fragile_canopy`，
`b` 是 `frozen_canopy`，`c` 是 `canopy_sword`，`d` 是 `twilightforest:wrought_iron_bar`（锻铁锭）。

`gametest/CanopyBoatTests` 通过 `RecipeManager` 取这四条最终生效的配方，逐条核对产物与每一种原料；
产物是暮色森林的物品也照查，因此那边改 ID 时这里会先红。

## 九 血鲁珀特

血鲁珀特是新加的材料（`dawnduskterminal:blood_rupert`），图标由美术提供，模型走 `item/generated`。
它引出两条支线：钼链与炽热之泪。

| 配方 | 摆法 | 产物 |
|---|---|---|
| `experiment_030` | 无序：血鲁珀特 + 粗钼铅矿 + 炼药锅 | 1 试验物品030 |
| `experiment_030_from_experiment_029` | 无序：试验物品029 + 2 粗钼铅矿 + 炼药锅 | 2 试验物品030 |
| `experiment_030_smelting` | 烧炼，200 tick、0.7 经验 | 绯色钼锭 |
| `blood_rupert` | 无序：血鲁珀特 + 石榴石 + 光辉粉 + 3 恶魂之泪 | 4 血鲁珀特 |
| `fiery_tears_from_blood_rupert` | 无序：血鲁珀特 + 玻璃瓶 + 恶魂之泪 + 炽热的方块 | 1 炽热之泪 |
| `fiery_tears_from_experiment_029` | 无序：试验物品029 + 玻璃瓶 + 恶魂之泪 + 炽热的方块 | 2 炽热之泪 |

几处容易看错的地方：

- 「炼药锅」是 `minecraft:cauldron` 这件**物品**，占无序配方的一格，合成时一并消耗；
  不是把原料丢进炼药锅方块里煮
- 「粗钼铅矿」是挖矿掉落的 `rawscarletmolybdenum`，不是钼铅矿方块本身
- 「光辉粉」指本模组的 `illustrious_powder`
- 「炽热之泪」是暮色森林的 `twilightforest:fiery_tears`，配方里写死这个 ID

两条分支都各有一条配方产出同一件物品（试验物品030、炽热之泪），靠原料里粗钼铅矿的个数区分。
因此 `gametest/BloodRupertTests` 除了核对产物与数量，还核对命中的配方 ID：
两条若混淆，拿试验物品029 的那一叠会被当成单颗那条，白吃一份粗钼铅矿。

试验序号与图标登记规则见 [注册与资源约定](../../modules/experiment/README.md#注册与资源约定)。

## 十 拆解

051 读取暮色森林的 `twilightforest:uncrafting` 配方，文件位于 `data/dawnduskterminal/recipe/`。
机器的燃料、扫描缓存、界面与漏斗规则见 [051：拆解台](../../modules/experiment/processing.md#051拆解台)。

| 配方 | 输入 | 一次吃掉 | 产物 |
|---|---|---|---|
| `experiment_017_uncrafting` | 试验物品017 | 1 | 4 钢叶锭 + 黑树树叶 |
| `experiment_018_uncrafting` | 试验物品018 | 1 | 砷铅铁锭 + 黏土块 |
| `experiment_035_uncrafting` | 试验物品035 | 1 | 绯色钼锭 + 黏土块 |

「黏土块」是 `minecraft:clay`，不是黏土球（`clay_ball`）。

后两条使用 `"AB"` 两格排布，产物位于 3×3 网格第一行前两格；017 使用 3×3 斜排。
字段含义如下。

| 字段 | 含义 |
|---|---|
| `input` | 原料物品 |
| `input_count` | 原料数量，默认 1 |
| `key`、`pattern` | 3×3 产物网格，空白格不产出 |
| `cost` | 暮色森林拆解台收取的经验等级；051 不扣经验，可写 0 |

三件物品均不提供合成配方，以免被优先级更高的反向合成配方覆盖。
`gametest/Experiment051Tests` 检查产物、位置与不可合成约束。

## 十一 易矿与转换粉

易矿的烧炼与两种转换粉的合成配方见 [原料与配方](../../modules/material/transformation.md#原料与配方)。

## 十二 两瓶转换粉的投掷

投掷、命中与调色板映射见 [投掷与转换](../../modules/material/transformation.md#投掷与转换)。

## 十五 锻铁玻璃

`wrought_iron_glass` 无序配方使用 8 个原版玻璃与 1 个 `twilightforest:wrought_iron_bar`，产出 8 个。
方块使用原版 `TransparentBlock`，硬度为 0.3，带 `noOcclusion`，不窒息、不遮挡视线并允许天光穿透。
加入通用 `#c:glass_blocks` 标签，供其他模组识别。
同类方块之间剔除内部面，外露顶面保留，竖直连接纹理依赖该行为。
`gametest/WroughtIronGlassTests` 检查方块语义、标签、面剔除与最终生效配方。

## 十六 切制绿片岩

石切机将 1 个 `greenschist` 加工为 1 个切制绿片岩（`cut_greenschist`）。
配方直接引用绿片岩，不使用标签，也不受 NeoForge 的原版配方覆盖影响。

切制绿片岩使用普通立方体模型，不随机旋转，物品图标沿用方块模型。
方块硬度为 2.5，爆炸抗性为 9，采用石材音效。
采集需要铁镐或更高级的镐，成功采集时掉落自身。

`gametest/BlockStyleTests#cutGreenschistIsAPlainCubeCutFromGreenschist` 检查方块状态、模型、战利品表和石切机配方。
