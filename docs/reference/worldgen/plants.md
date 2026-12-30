# 植被与地衣

[返回世界生成与群系](README.md)

## 月木

月木（`dawnduskterminal:lunar_tree`）仅在蓝色沙漠的陆地上生成，树枝与根系可越过群系边界。
每个 24×24 区块的区域有一个候选区块，分离参数为 8。
可在晨昏线维度的极夜区域使用 `/locate structure dawnduskterminal:lunar_tree` 定位。
整棵树由月木原木（`dawnduskterminal:lunar_log`）组成，没有树叶和树苗。
月木原木提供 7 级方块光照，表面使用满亮度光照值，并保留方块面的方向明暗。
原木使用原始贴图，以暮色森林塔木的三维噪声在浅青、浅蓝和白色之间连续取色。
原木无朝向属性，沿用原版石头的镜像与水平旋转模型变体。

初始直径为 5 至 9 格，地上与地下共用同一套递归分枝算法。
主干较短，在近地处分成三至四条粗枝，各枝绕树干轴线独立选择方位，偏转角为 18° 至 75°。
树冠和根系由直线段组成，粗枝沿长度长出多条侧枝。
侧枝独立抽取相对母枝的偏角，可上扬、横伸或向下延伸。
支枝继续分叉，末段沿主轴每格放置一个原木，斜向相邻的原木可沿棱或角相接。
树高、根深和分叉层数由生长过程决定。
根系可覆盖矿石、流体、地下结构和基岩，抵达世界下限后截断。
挖除替代最底层基岩的原木可能使玩家坠入虚空。

结构件保存基点、随机种子与初始直径，各区块根据同一骨架生成本区块内的方块。
`./gradlew lunarTreeCheck` 检查种子复现性、树高趋势、末端直径及整树的连通性。
传入 `-PlunarSamples=1000` 可对每种直径各抽取 1000 棵，统计未按世界边界裁切的尺寸。

## 模仿者

模仿者沿用原发光地衣的多面附着特征，在原有群系的洞壁、洞顶和地面生成。
每区块尝试 104 至 157 次，候选点须位于生成地表以下至少 13 格。
普通岩石宿主限于苍穹石和紫苏岩，模仿者也可附着于晨昏线生成的矿石。
附着于真矿时，模仿者使用该矿石的贴图。
若多个附着面均为真矿，则按下、上、北、南、西、东的顺序选择。
附着面均无真矿时，初始宿主决定使用浅层或深层伪装池。
世界按 8×8×8 格划分区域，模仿者依据所在区域的坐标从伪装池中选取矿石。
同一区域内使用同一伪装池的模仿者共用矿石贴图，跨越区域边界的相邻模仿者仍可能使用不同贴图。
模仿者不发光。
安装 Jade 的客户端会在准星提示中显示所选矿石的名称。
生存模式下挖除时，主手工具扣除 64 至 128 点耐久，耐久附魔不减少这项损耗。
创造模式下可用中键取得模仿者物品，并将其放置在朝上的面上。
该物品不会出现在创造模式物品栏中，挖除模仿者也不会产生掉落。

## 天衣

天衣是地衣片的天空版本，沿用原发光地衣的多面附着特征，只在天门群系（`dawnduskterminal:floatrees`）生成。
其配置特征 `dawnduskterminal:sky_lichen` 与模仿者同形，方块为 `dawnduskterminal:sky_lichen`。
放置特征登记在 `floatrees` 的植被装饰步，不写高度带：天门群系由气候深度低于 −1.6 选中，
这条判据本身就把范围限在高空，无需再叠一层 y 判据。
每区块尝试 16 次，候选位置先由 `in_square` 取列，再由 `minecraft:heightmap` 的 `WORLD_SURFACE_WG` 贴到该列地表，
因此落在空岛顶面；末尾的 `minecraft:biome` 过滤器丢弃群系不是天门的候选点。
附着面由方块标签 `dawnduskterminal:sky_lichen_supports` 限定，含模仿者的宿主标签与霞草方块。
天衣的贴图自带色相，不注册取色器，渲染时不做额外着色。

## 夜光灌木

`dawnduskterminal:night_glow_bush`（夜光灌木）是蓝色沙漠里的一丛小灌木，摆法与分布都照原版枯死的灌木。
贴图不是新画的：把原版 `minecraft:block/dead_bush` 的 16×16 复制进项目，按亮度把四档棕色换成仙灵石竹的配色
（最暗是薄荷绿 `(64,255,194)`，最亮是白），落在 `textures/block/night_glow_bush.png`。

**光照 7**（`NightGlowBushBlock.LIGHT`），并且贴图满亮度渲染（`Properties#emissiveRendering`），
所以它在夜里也是一丛亮着的灌木。它不生长：没有 `randomTicks()`，也不接受骨粉。

**它与仙灵石竹共用同一套按坐标的色相带**：模型父在 `minecraft:block/cross` 上，`cross` 指
`night_glow_bush_hues`（带图），另加一条 `particle` 指原图；选档的包装器与两种仙灵石竹是同一个
（`client/model/HueBandModel`）。
选档规则见 [仙灵石竹](fairy-dianthus.md)。
它的物品图标父在 `item/generated` 上，没有色相带，所以背包里是贴图原样。

**花盆形态**：夜光灌木能种进原版花盆，方块是 `potted_night_glow_bush`（`NightGlowBush#POTTED`）。
它是原版 `FlowerPotBlock`，不挂方块实体；模型父在 `minecraft:block/flower_pot_cross` 上，`plant` 贴带图。
没有物品形态，敲掉掉空花盆与夜光灌木，见 `loot_table/blocks/potted_night_glow_bush.json`。

**摆放条件与原版枯死的灌木同一套**：底面判定用的是同一个方块标签 `#minecraft:dead_bush_may_place_on`
（沙类、陶瓦、土类），脚下被挖掉时随之消失。方块属性也照抄原版：可被替换、无碰撞、一碰即碎、草类音效、
随机 XZ 偏移。

**分布与原版枯死的灌木完全一致**：`configured_feature/night_glow_bush.json` 是 `random_patch`，
`tries` 4、`xz_spread` 7、`y_spread` 3，内层 `simple_block` 只往空气里放；
`placed_feature/night_glow_bush.json` 是 `in_square` + `heightmap WORLD_SURFACE_WG` + `biome`。
这两份文件逐字对应原版的 `patch_dead_bush`，只换了要放的方块。它挂在 `biome/blue_desert.json` 的
`vegetal_decoration` 层末尾，紧挨着仙灵石竹。

`NightGlowBushTests` 断言两件事：光照 7 且不生长；沙能托住、石头不能托住，且脚下消失时灌木随之消失。

## 植物着色

草方块与树叶的两套 tint 都由 `world/ChronoPlantTints` 决定，客户端取色器只负责把群系换成 ID。
规则同时看**路径与命名空间**：只有 `dawnduskterminal:*` 下的副本会变，主世界的同名群系
（`minecraft:sparse_jungle`、`minecraft:river` …）一律原样交回（`ChronoPlantTints.isChrono`）。
只看路径会顺手改掉主世界，`ChronoPlantTintsTests.overworldBiomesKeepTheirOwnTint` 钉住这一条。

规则有三条：

- `sparse_jungle` 的草与树叶走暮色森林彩虹树叶那套公式，但把周期去掉了：原公式是
  `hash(x) ^ 255`、`hash(z) ^ 255` 之类按坐标取色，32 格一回，远看就是一块块方砖。
  现在改成三倍频值噪声（`RAINBOW_SCALE` 48、`RAINBOW_HUE_GAIN` 2.4、`RAINBOW_OCTAVE_RATIO` 2.07），
  色相连续变化，`ChronoPlantTintsTests` 直接断言「相隔 1 格与相隔 512 格的颜色差没有分别」（没有可见周期）。
- 两条河与九个海洋类群系（共 11 个路径）的草与树叶固定为 `portal_fluid` 的雾色 `0x7F159E`，
  原色不参与计算；海滩不算在内。
- 黑森林的树叶单独给一个暗红色 `0xE94E14`，其余群系原样。

规则写在副本的路径上，因此这些群系必须留在 `palette_biomes` 标签里，`ChronoPlantTintsTests` 对此作出断言。
蓝色沙漠的两种仙灵石竹与夜光灌木不参与群系着色。
其色相由 `ChronoPlantTints#fairyDianthusBand` 按坐标计算，详见 [仙灵石竹](fairy-dianthus.md)。

## 恶地、沙漠与白地

恶地一族与沙漠沿用原版热档的气候点。
沙漠使用原版地表深度条件，沙子替换为不醒沙，砂岩替换为粉砂岩。
白地和白地树林分别占据极昼第 10 格和第 11 格。
两地的环境气温均为 2.0，均无降水，群系草色和树叶色均与红草树林相同。
白地草方块的白色表皮不接受群系染色，下方为霞土。
白地皮草有单格和双格两种高度，每种高度各有九种外观。
白地皮草的叶片有卷曲、直立散开和顶端呈眼球状等形态，血色深浅也有差异。
使用骨粉可以将白地皮草催长为高白地皮草。
白地树林每区块尝试生成六棵绯红叶血树和四棵橙红叶血树。
血树的树干高 5 至 13 格，采用原始桦树林的树高分布。

每区块有 1/24 的概率尝试生成一簇试验物品115柱，另有 1/12 的概率尝试生成一簇红石薄片。
每簇尝试生成 8 至 14 根柱，连同顶部共占一至五格。
第一根柱仅放置完整的试验物品115，第二根柱在顶部下方增加一格柱身。
每个顶部有一半概率带有红石，另有 1/16 的独立概率成为外观相同的攻击变体。
变体每十刻在八格内寻找可攻击的玩家、铁傀儡和雪傀儡。
变体仅在弹道无阻挡且能解出四十二度仰角时发射自身。
初速随距离变化，一格约每刻 0.17 格，同高八格约每刻 0.52 格，后者约需 23 刻。
目标中心高出柱顶时初速相应提高；中心高于柱顶过多的目标无法以该仰角抛中，变体不发射。
发射时播放羊毛破坏音效，撞击方块或实体时产生威力为 3 的爆炸。
挖掘红石薄片会掉落一份红石粉。
试验物品115柱与红石薄片均在主物品栏的白地植被旁列出。

### 血橙树

血橙树只在白地树林自然生成，每区块有 1/24 的概率在血树之前尝试生成一棵。
血橙树使用木菌菌柄作为树干，树干高 5 至 6 格，每个叶块有 1/8 的概率带有果实。
叶片采用所在群系的树叶颜色，果实保留自身的橙红色。
生存模式下首次挖掘结果的树叶会掉落一枚试验物品008，原处保留普通树叶。
普通血橙树叶有概率掉落试验物品019，种下后可以长成新的血橙树。

### 木菌

白地与白地树林每区块均有 1/32 的概率尝试生成木菌（`jupitrooms`）。
木菌与血树共用原版直立树干和团状树冠的生成方式。
菌柄总高 7 至 11 格，上方三格伸入树冠。
菌盖顶面与底面分别通过 47 格连接纹理过渡到浅紫色和暗红色的中心。
侧面使用四边可拼接的循环条纹，每个侧面方块有 1/32 的概率出现大红斑。
悬空的外缘向下延伸双面皮肉条带，长条带可以伸入下方第二格，遇到方块时截断。

## 萤火虫森林

`dawnduskterminal:birch_forest` 装载的是暮色森林 `firefly_forest` 的移植结果。
其中的树、结构、灌木、浆果与萤火虫粒子都保持原样；
该群系的 `temperature` 为 0.5，`has_precipitation` 为 `true`。

其 ID 仍为 `birch_forest`，因为占位并不改动注册名，从 ID 即可看出它替代的是哪一格。
显示名在 lang 文件中改为「萤火虫森林」。

## 红草树林

`dawnduskterminal:old_growth_birch_forest` 装载的是上文那份萤火虫森林内容，只把草地与树叶染成红色。
`grass_color` 与 `foliage_color` 给出的是红色，`temperature` 提高到 `0.8`。

该群系同样不改动 ID，显示名在 lang 文件中改为「红草树林」。
因此 `birch_tall` 不再被引用，详见 [未引用的放置特征](implementation.md#没人引用的放置特征)。

## 野生暮色神树

时光树、变化树、矿石树和分类树分别参与晨昏线维度的植被装饰。
每种树在每个区块独立进行一次候选判定，概率为 1/800，判定通过后再从该区块选取一列。
落点下方须为霞草或原版草方块，且落点无流体，当地在该高度也不会降雪。
生成沿用暮色森林的树形，并在写入前将功能核心替换为同种原木。
以三个固定种子的 24,000 个区块校准时，共生成 27 棵野生神树和 26 棵高大暮色橡树。

## 黑森林腹地

`dawnduskterminal:dark_forest` 对应的就是暮色森林的 `dark_forest_center`，详见 `tools/port_tf_biomes.py` 中的对照表。

树叶由 `ChronoFoliageColors` 固定染成 `0xE94E14`，草方块则使用暮色森林 `dark_forest_center` 的调色器。

## 天门松

`configured_feature/tree/skygate_pine.json` 描述的是文竹式分层的树。
树干为 20~30 格的直筒，4~8 根枝分布在树干 28% 到 90% 的高度上，每根枝的顶端托着一团压扁的樱花叶团。

树干由模组自有的 `dawnduskterminal:skygate_branching`（`world/SkygateBranchTrunkPlacer`）生成。
原版 `cherry_trunk_placer` 最多只生成三根枝，而且贴附于顶部；
暮色森林的 `branching_trunk_placer` 其分枝则是逐格向上叠加的连排。
两者都无法铺满树干的中下部，因此树干高度在代码中计算。
枝的方向按方位角逐根随机确定，落点取在圆周上，再沿三维 Bresenham 直线走过去。
每步只落一块原木，主轴每步一格、副轴按比例进位。
因此 45 度、30 度这类斜枝也会生长，而且一根枝只占一条线宽。
这套打法与暮色森林苍穹木的 `twilightforest:branching_trunk_placer` 一致（其 `VoxelBresenhamIterator` 同理）；
不应用逐格单轴步进——斜向时每前进一格要落两块原木，枝会显得粗。
抬升量只在起枝时掷一次，枝上不再补竖木。
可调项如下：

| 字段 | 作用 |
|---|---|
| `branches.provider` | 枝使用的方块，`BlockStateProvider`。取 `dawnduskterminal:skygate_pine_wood` |
| `branches.count` | 分枝根数，`IntProvider` |
| `branches.length` | 每根枝在圆周上的伸出半径，`IntProvider` |
| `branches.band` | `{min, max}`，分枝高度带占树干高度的比例 |
| `branches.rise_chance` | 每根枝抬起一段的概率，抬起的高度为 1 到 `steps / 3 + 1` 格，不超过树干顶 |
| `radius_offsets.branch` | 每根枝的树冠水平尺寸偏移，`IntProvider`，逐枝抖动 |
| `radius_offsets.crown` | 树干顶上那团的水平尺寸偏移，固定值，比枝顶大一档用来封顶 |

分枝参数收在 `branches` 一个对象里，不平铺在 `trunk_placer` 下。
1.21.1 的 `RecordCodecBuilder` 最多只能拼到八项，加上 `branches.provider` 之后平铺字段是九项，编不出来。

枝用的不是原木而是天门松木：原木两端的横截面贴图会露在斜枝的侧面上，木用的是原木侧面贴图铺满六面，与苍穹木的做法一致。

树形的断言在 `SkygatePineTests`：树高为 20~30，分枝至少覆盖四个不同的高度，且这些高度同时落在树干的下半部与上三分之一；
离干的位置只准出现天门松木、不得出现原木，也不得竖直叠块，用来钉住「侧枝只占一块厚」。

叶团使用 `minecraft:cherry_foliage_placer`：`height` 取到该 placer 允许的下限 4（原版樱花取 5），垂直尺寸至此确定；
`radius` 随树浮动，再叠加 `radius_offsets`，因此横向尺寸比原版樱花大一圈，并且每团的尺寸并不相同。
需要注意的是，placer 内部的计算为 `i = radius + radiusOffset - 1`，最宽的一层在自下往上第二层，其半径即 `i`。
`radius` 取 3、`branch` 取 -1 时 `i` 只剩 1，叶团会缩成 3x3 的薄片，所以不应继续调低。

挂藤使用原版的 `minecraft:leave_vine`：它在树叶侧面的空位挂出藤，再向下垂落一到四格，恰好形成「藤长在树叶边上」的效果。
该 placer 只有一个 `probability`，含义是**每片树叶的每个侧面各掷一次**，因此密度随树冠大小线性增长。
`0.25`（原版丛林树的取值）在这棵树上会生成几百个藤方块；
`0.01` 实测生成 16 个藤方块、7 条藤，叶约 450 片。
调整密度时应按线性关系换算。

不应使用 `minecraft:trunk_vine`：它挂附于树干，每根原木的每一面都有 2/3 的挂藤概率，二十多格的树干会被挂成藤柱。
本模组曾自行实现过 `sparse_leaf_vine`：按「条数」随机挑树叶再向旁边挂藤。
结果绝大多数随机数落在叶团内部，其旁边并非空气，实际挂出的条数远少于配置值，该实现已被删除。

`minimum_size` 是 `limit 1` / `lower_size 0` / `upper_size 2`，与原版樱花一致；
旧配置的 `limit 20` 加 `upper_size 5` 等于要求树干高处 11x11 的范围全部为空地，树几乎无法生长。

## 向日葵与月葵

`sunflower_plains` 的 `dawnduskterminal:patch_sunflower` 已改为指向本模组的 `dawnduskterminal:sunflower`，
不再生成原版向日葵。它指向的 `dawnduskterminal:sunflower` 配置在
`data/dawnduskterminal/worldgen/configured_feature/sunflower.json`：`radius` 7、`count` 40。

一株由 1~3 格叠成：底段与中段是茎（`sunflower_stem` / `moonflower_stem`），顶段是花盘
（`sunflower` / `moonflower`）。株心的晨昏线参数决定这一株用昼侧还是夜侧那一套；
顶段另有 2% 的概率换成鬼花（`ghoflower` / `lunarghoflower`）。
具体规则见 [鬼花的行为](../../modules/terrain/sunflowers.md#鬼花的行为)。

方块模型只有 `particle` 与两张贴图，没有 element；几何由 `modules/terrain/client/SunflowerRenderer` 按株底坐标现算。
叶片模板在 `assets/dawnduskterminal/sunflower/leaves.json`，整株偏移沿用原版 `offsetType` 的算法，
花盘朝太阳或月亮，方向由 `world/ChronoSun#headDirection` 给出。
