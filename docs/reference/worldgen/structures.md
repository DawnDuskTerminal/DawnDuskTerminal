# 结构生成、矿井与暮色橡树

[返回世界生成与群系](README.md)

## 结构

本模组命名空间中的结构由结构集和群系标签决定生成范围，无须另行登记。
新增结构类型或结构件类型仍须在 `ModStructures` 中注册。
原版与其他模组可通过共用的海洋、丛林等群系标签匹配晨昏线群系。
`StructureExclusionMixin` 在本维度检查外部结构的注册名，避免未选用的结构借此生成。
`StructureExclusions` 允许普通、丛林、山地和沼泽废弃传送门、两种沉船以及高大暮色橡树。
这些外部结构在服务端启动时接受注册检查。
水井、林间遗迹和地牢等由群系直接放置，详见[地物规则](biomes.md#建筑类地物)。
挖矿小屋另见 [挖矿小屋模板](mining-hut-templates.md) 与 [挖矿小屋装配](mining-hut-assembly.md)。

### 暮色森林结构的独立选址

以下结构均以 `dawnduskterminal` 为命名空间，使用同名的结构集和独立的随机分布规则。
间距和分隔均以区块计，修改 `worldgen/structure_set/` 下的同名文件即可调整密度。

| 结构 | 注册名 | 间距 | 分隔 | 群系限制 |
|---|---|---:|---:|---|
| 倒下的空心木 | `fallen_trunk` | 7 | 5 | 沿用高大暮色橡树的群系范围，排除黑森林 |
| 营地 | `camp` | 18 | 14 | 森林、萤火虫森林、红草树林、蘑菇岛、热带草原和平原 |
| 树篱迷宫 | `hedge_maze` | 32 | 8 | 沿用营地的范围，以繁花森林替换红草树林 |
| 小型空心矿山 | `small_hollow_hill` | 24 | 6 | 与树篱迷宫相同，按主地表群系判定 |
| 中型空心矿山 | `medium_hollow_hill` | 34 | 8 | 与小型空心矿山相同 |
| 大型空心矿山 | `large_hollow_hill` | 59 | 15 | 与小型空心矿山相同 |

前三项复用暮色森林的结构类型和结构件。
原版随机分布接管选址，暮色森林原维度的地标网格保持不变。
倒木按 80% 的频率筛选候选区块，与高大暮色橡树候选区块保持一个区块的避让范围。
营地对倒木和高大暮色橡树的候选区块分别设置两个区块和一个区块的避让范围。
倒木结构与群系中的空心原木、小倒木分别生成。

`HedgeMazeComponentMixin` 仅在晨昏线中将普通箱和布料箱指向本模组的两张战利品表。
`chests/hedge_maze` 保留普通箱原有的物品抽取，另为西瓜炮和南瓜炮各设一个独立的战利品池。
每个普通箱对每门炮各抽取一次，单项概率均为 30%，同时获得两门的概率为 9%。
西瓜炮附带 4 至 8 个西瓜，南瓜炮附带 4 至 8 个南瓜。
`chests/hedge_cloth` 沿用原布料箱的物品分布。
树屋继续引用暮色森林的原表。

### 地下空心矿山

`ChronoHollowHillStructure` 在主地表下开挖拱顶矿室，保留地表轮廓。
三种规格的候选区块密度之比约为 6∶3∶1，与暮色森林的矿山选取权重一致。
实际生成数量还取决于地形和群系。
矿室基座、内部装饰与开挖区域均在 Y＝0 以上。
选址时检查中心岩柱，开挖时逐列检查地板支撑和至少五格顶盖。
遇到流体、方块实体、受保护方块或支撑不足的列时跳过该列。
结构件的注册名标识矿山规格，旧存档中的小型矿山沿用原有注册名。
结构件保存装饰种子，按相对坐标重建钟乳石、石笋、刷怪笼和宝箱。
各区块只写入本区块内通过检查的位置。
自然刷怪名单和刷怪笼的生物权重均取自暮色森林同规格的矿山。

| 规格 | 包围盒尺寸（宽×高×深） | 对应的暮色森林战利品表 |
|---|---|---|
| 小型 | 31×16×31 | `twilightforest:hill_1` |
| 中型 | 65×23×65 | `twilightforest:hill_2` |
| 大型 | 97×30×97 | `twilightforest:hill_3` |

每根含矿或萤石的钟乳石有一半概率改用苍穹石，保留原有形状和长度。
按暮色森林的默认配置，约 10% 的钟乳石含有矿石或萤石。
三种规格的矿室均位于 Y＝0 以上，普通钟乳石和地面石笋均由苍穹石构成。
每根矿柱从全部九种以苍穹石为背景的矿石中等概率选取一种。
其中包括铜矿石、铁矿石、金矿石、红石矿石、青金石矿石、钻石矿石、钼铅矿、卡里德矿和易矿石。
矿柱与模仿者共用 `ModChronoOres.canopyStoneOres()`，不受各矿种常规矿点高度带的限制。
紫苏岩背景的矿石不参与抽取。
宝箱使用 `dawnduskterminal:chests/` 下与矿山同名的战利品表，物品和权重按表中对应的来源逐项展开。

### 废弃矿井

废弃矿井是原版两份类的副本，不叠 mixin：`structure/ChronoMineshaftStructure` 与
`structure/ChronoMineshaftPieces` 照原版逐行搬运，只改包名、注册名与下面几处刻意偏离。
`data/dawnduskterminal/worldgen/structure/mineshaft.json` 的 `type` 指向 `dawnduskterminal:mineshaft`，
四个件类型也各自注册在 `ModStructures` 下。

**群系名单就是整张调色板**：`data/dawnduskterminal/tags/worldgen/biome/has_structure/mineshaft.json` 只写一条
`#dawnduskterminal:palette_biomes`，等于把维度里可能出现的每一个群系都放行。

理由是群系判定取的是**结构起点那一格**的群系：`Structure#isValidBiome` 拿 `getNoiseBiome(起点)` 去查这张名单，
而矿井的起点落在 y `-64 ~ -10`，那一层是洞穴群系（滴水石洞、繁茂洞穴、深暗）。
名单只要挑过一部分群系，矿井就变成「由地下群系决定生不生」，与地表群系、与木材套组全都对不上。
`data/minecraft/tags/worldgen/biome/mineshaft_blocking.json` 那份原版覆写也已删除：它把
`dawnduskterminal:deep_dark` 塞进了「不生矿井」表，件落在深暗里会被整块跳过。

**木材按地表群系选**（`structure/ChronoMineshaftWoods`）：取该区块地表群系，按下表映射到暮色森林的木种。
未列出的情况一律暮色橡木。

| 群系 | 木种 |
|---|---|
| `dark_forest`、`old_growth_birch_forest` | 黑木（`dark_wood`） |
| 温度低于 0.15 的寒冷区域 | 苍穹木（`canopy_wood`） |
| 沼泽类（`swamp`、`mangrove_swamp`） | 暮色森林的红树（`twilight_oak` 的沼泽套） |
| 其余 | 暮色橡木（`twilight_oak_wood`） |

**箱车与战利品**

矿井宝箱矿车使用 `dawnduskterminal:chests/chrono_mineshaft`。
紫苏岩抽取一次，数量为 1 至 325 块。
矿井补给抽取六次，包含矿产、照明用品、镐和食物。
额外奖励抽取一次，包含附魔书、转换粉、附魔金苹果、矿石磁铁、月光蠕虫女王和生命符咒 I。
抽中的镐具有随机耐久。
镐与附魔书均按 20 至 30 级进行随机附魔，可获得多项相容的附魔。
所有条目直接定义在 `data/dawnduskterminal/loot_table/chests/chrono_mineshaft.json`。

箱车的抽取挪到了铺完地板之后，概率由 `structure.mineshaft_chest_chance` 决定（默认 0.01，与原版一致）。
原版在铺地板之前抽，判定是「这一格是空气、下面不是空气」；本维度 y `-64 ~ -10` 以成片的空腔与浮岛为主，
件底下多半是空气，那条判定几乎逢抽必失败，箱车因此几乎见不到。
本件的走廊是件自己挖的、地板也是件自己铺的，地板铺完再抽，脚下就一定是木板或原地形——判定修好之后，
原版那 1/100 的概率才真正落在箱车上。

刻意偏离原版的地方：y 带限制在 `-64 ~ -10`、战利品表换成 `dawnduskterminal:chests/chrono_mineshaft`、
箱车挪到铺完地板之后、群系名单用整张调色板、`wood` 记在 NBT 上、
`MineShaftPiece` 的构造函数可见性放开给测试用。

### 塔木装饰门

结构 `dawnduskterminal:towerwood_deco_gate` 使用类型 `dawnduskterminal:towerwood_deco_gate`。
它只包含一份整体模板 `data/dawnduskterminal/structure/towerwood_deco_gate.nbt`，尺寸为 19×13×5。

生成群系为 `dawnduskterminal:old_growth_birch_forest`，结构集使用 `random_spread`，
间距 32、间隔 8、盐 8417217。
落点为区块中心的 `WORLD_SURFACE_WG` 高度；该高度与 `OCEAN_FLOOR_WG` 不一致时跳过，
以免把门放在水面以下。
门的方向由结构随机数从四个水平旋转中选取，落点按旋转后的包围盒水平居中。
高度只取地表高度，不额外铺设地形。

模板 `y=0..5` 的空气存为 `minecraft:structure_void`，放置时由 `BandProcessor` 跳过，
因此门的下半段不会挖去原有地形与植被。
`y=6..12` 的空气保持为 `minecraft:air`，仍会清空上方空间。
结构与模板由 `StructureTemplateTests.towerwoodDecoGateSkipsLowerAir` 检查。

### 塔木瞭望塔

结构 `dawnduskterminal:towerwood_watchtower` 仅在 `dawnduskterminal:old_growth_birch_forest` 生成。
瞭望塔采用随机分布，间距为 16 个区块，最小间隔为 4 个区块，盐为 1926138987。
每个 16×16 区块区域只选取一个候选区块，候选点须同时满足群系与地形条件才能生成瞭望塔。
瞭望塔与塔木装饰门各自抽取候选区块，允许偶然相邻或选中同一区块。
模板尺寸为 15×48×15，每座塔随机选取四个水平方向之一，旋转后塔心仍与区块中心重合。
四分条随塔旋转并保留上下半格，横向空心原木在转过 90° 或 270° 时交换 X 轴与 Z 轴。
原件的 Y=28 对应模板局部 Y=5，生成时对齐区块中心的 `WORLD_SURFACE_WG`。
地下室仅在八边形地基内部清空，外侧地形不变。
中心及四边中点须为干燥地面，四边中点与中心的高差不得超过两格。

每座塔按种子和方块位置独立选择旧化变体。
塔木木板、地下砖与石砖各有 20% 的概率开裂、20% 的概率生苔，其余保持原状。
石砖楼梯与圆石墙只有生苔变体，概率为 20%，原有方位和连接状态保持不变。
18 个花盆分别从已注册的非空盆栽中抽取植物。

地下室的暮色橡木箱使用黑松骑士要塞的普通宝箱表 `twilightforest:stronghold_cache`。
塔内两个黑木箱分别使用 `dawnduskterminal:chests/towerwood_watchtower` 独立抽取战利品。
黑木箱参考黑暗高塔的普通箱与钥匙箱，每箱抽取四次补给、两次金属锭或保管符咒 I、一次稀有奖励。
稀有奖励包括钻石、生命符咒 I 以及附有摔落缓冲 III 或效率 III 的附魔书。
每个黑木箱另从试验物品池独立抽取四次，每次获得一件，编号可以重复。
池中包含 017、020、022、023、024、025、026、027、031、032、033、070 和 115。
每个编号的单次抽取概率均为 1/13。
三只箱子的战利品表均写在结构模板中，放置时各自生成随机种子。

使用 `/place structure dawnduskterminal:towerwood_watchtower` 可测试带有上述处理的结构。
直接放置原始模板不执行生成处理器。

### 塔木仓库

结构 `dawnduskterminal:towerwood_warehouse` 仅在 `dawnduskterminal:old_growth_birch_forest` 生成。
仓库采用随机分布，间距为 16 个区块，最小间隔为 4 个区块，盐为 1926138988。
主体模板尺寸为 20×23×37，绕区块中心随机选择四个水平方向之一。
中心、四角及四边中点均须为干燥地面，外围八点与中心的高差不得超过六格。
主体以刚性拼图结构件参与原版 `beard_box` 地形适配，首层地板与地表对齐，渠底埋入地下一格。

仓库保留首层中央通道和水道上方的空间，三层货位分别为 8、10、10 个。
每个货位按世界种子和位置独立抽取，左右两排的货物朝向过道。
下两层使用拼图模板池 `towerwood_warehouse/cargo`，空位权重为 15，15 种货物的权重各为 2。
顶层横梁限制了后排高度，模板池 `towerwood_warehouse/upper_cargo` 排除药柜和皮革货堆。
顶层空位权重为 13，余下 13 种货物的权重各为 2，各层的空位概率均为 1/3。

样件中未放置物品的黑木箱直接使用 `twilightforest:darktower_cache`。
书架箱和皮革箱沿用该表的三组抽取规则，移除 `twilightforest:useless` 后各从对应物品池抽取四次。
书架箱的追加池包含试验物品 042、043、057、066、058，以及羽毛、书、书与笔、随机附魔书和附魔之瓶。
书架箱每次抽中 042 或 058 的单项概率均为 25%，每次获得 2 至 4 件。
其余八个条目的单项概率均为 6.25%。
皮革箱的追加池包含高塔恶魂皮、生恶魂肉、试验物品 070、生羊肉、白色羊毛和恶魂脚。
使用 `/place structure dawnduskterminal:towerwood_warehouse` 可测试完整仓库。
直接放置 `towerwood_warehouse/main` 模板只会生成空货架。

### 塔木医院

结构 `dawnduskterminal:towerwood_hospital` 仅在 `dawnduskterminal:old_growth_birch_forest` 生成。
医院采用随机分布，间距为 16 个区块，最小间隔为 4 个区块，盐为 1926138989。
主体模板尺寸为 23×18×31，沿用塔木仓库的地形检查和 `beard_box` 地形适配规则。

医院内有 10 台酿造台，每台的三个瓶位分别以 1/3 的概率放置一瓶饮用型药水。
每次从当前世界启用的药水注册项中等概率抽取，筛选规则与原版创造模式物品栏一致。
稳定药水和复方侵蚀药水及其延长型使用各自的专用药瓶。
原料槽与燃料槽保持空置。

医院的四个黑木箱均使用 `dawnduskterminal:chests/towerwood_hospital`，各自独立抽取战利品。
该表移除黑暗高塔普通箱中的 `twilightforest:useless`，每箱再从 15 种医院样品中等概率抽取四次。
使用 `/place structure dawnduskterminal:towerwood_hospital` 可测试完整医院。

### 高大暮色橡树

高大暮色橡树（Robust Twilight Oak）不是 placed_feature。
它就是 `twilightforest:hollow_tree` 结构，即由 `hollow_oak_sapling` 长出的那一棵；
不经过群系特征表，因此仅有白名单放行还不够：它的群系选择器是 `#twilightforest:valid_hollow_tree_biomes`，
而该标签原本只列出暮色森林自身的群系。

`data/twilightforest/tags/worldgen/biome/valid_hollow_tree_biomes.json` 以 `replace: false` 追加七份副本：
forest、birch_forest、old_growth_birch_forest、flower_forest、dark_forest、mushroom_fields 与 savanna。
结构在 `findValidGenerationPoint` 中查询的正是这个 holder set。
一旦标签缺失，巨树就会静默消失，所以 `WorldgenTests.hollowTreesAcceptTheChronoBiomes` 对这一点作出断言。

结构集 `twilightforest:hollow_tree` 的 spacing 为 7，separation 为 5，
其池子中一半的权重属于 `twilightforest:swamp_hollow_tree`，而该结构把群系固定为 `twilightforest:swamp`，
该群系在晨昏线维度中并不存在，因此实际密度大约再减半。

#### 树冠树屋

实际树干七格粗的普通高大暮色橡树，以二分之一概率改用本模组的树屋模板组装。
树冠主体位于树顶，树干随机出现阳台，树根与原有竖井机制保留。
仅影响晨昏线维度后续的自然生成与树苗生长，不改造已有树。
接口、空气边界、随机装饰与测试见 [暮色橡树树屋](twilight-oak-treehouse.md)。

#### 树下的竖井

二分之一的巨树在树干底下再接一口竖井（`world/structure/HollowTreeShafts`）。
井口就是树干内部那节空腔的地板，也就是树根所在的那一层的<b>下一格</b>。
井底按 Y 坐标取：在 `[4, 井口 y - 16]` 上均匀分布。
下界 4 是基岩层之上的第一格，竖井不替换基岩。
按 [野生空置域](../../设定/主要设定.md#野生空置域) 的地层设定，y=0 铺满基岩，y=1 至 y=3 的基岩逐层变稀。
上界 `井口 y - 16` 保证井深不浅于 16 格。
井口离基岩不足 16 格时这一段取不出值，这棵树就不挖井。

井的横截面、井壁与藤全部照抄树干自己的几何。
`HollowTreeTrunk#postProcess` 用 `max(ax, az) + min(ax, az) / 2` 算距离，空腔是 `dist <= radius / 2`，
填原木的地方是 `radius / 2 < dist <= radius`，挂藤的条件是 `dist == radius / 2` **且**落在藤那一面上，
所以井腔取 `dist <= hollow`、井壁取 `dist == hollow + 1`，接上去就是一条连续的通道。
藤是横着三格的一条，不是一个点：距离式取整之后，同一面上正中的一格与左右两格斜邻都满足 `dist == hollow`
（`max(1, 1) + 1 / 2` 取整仍为 1），树干挂的就是这三格，井里少一格就接不上。
藤的朝向也照抄：暮色森林的装饰随机数由 `seed + minX * 321534781 ^ minZ * 756839` 起头，
第一次取用就是 `nextInt(4)`，本模组按同一条公式算出同一边，藤才不会在两段之间错开一面墙。
暮色森林改动这段几何时，以上几行要跟着改。

件的包围盒除了井，还往上多盖 `HollowTreeShafts.mouthClearance(radius)` 层（`radius + 4`，最多 8 层），
因为井口往上那几层树干内部也要清。
树干的高度取自<b>中心那一列</b>的地表，坡地上的树干轮廓里可能还压着高于树根的地形；
暮色森林自己不动它（树干只填外圈原木），于是树洞里贴着原地表会剩下一截霞草与霞土。
轮廓最宽 `2 * (radius + 1) + 1` 格，坡地最多把它抬高 `radius + 1` 格，因此这几层足够。
不顺着整根树干往上扫：井口以下的层照常写，井口以上的层一遇到整层干净就停。
这一段只清井腔（`dist <= hollow`）、不砌壁——那一圈原木归树干自己，清掉就漏了；
叶子（`#minecraft:leaves`）不清，否则树冠就被挖穿。
井口以下那几层才既清井腔又砌井壁。

其余两条逐格规矩是「只替换非空气、非流体方块」与「只落在可写范围里」。
前者让井道穿过洞穴时既不凭空补壁，也不把水抽干或填平；后者是原版 `StructureStart#placeInChunk` 的约定。
井因此是一件独立的结构件（`dawnduskterminal:hollow_tree_shaft`），
被井穿过的每一个区块各自把自己的那一截写完，跨区块的井才落得下去。

补件的时机在 `HollowTreeShaftMixin`。
自然生成的那条路径上，暮色森林在 `HollowTreeStructure#findGenerationPoint` 里装件，
该 mixin 包装返回的 `GenerationStub`，等原件列表规划完后统一交给 `TwilightOakTreehouses`。
未接管的树保留全部原件，仅按原有概率追加竖井。
接管的树保留树根，替换树干、树冠与阳台，并独立判断是否追加竖井。
玩家用 `hollow_oak_sapling` 在维度里种树走的是 `generateFromSapling`，件一次装好。
该入口使用相同的组装逻辑，并换成包含完整包围盒的新 `StructureStart`。
暮色森林的 `StructureTreeGrower` 随后按包围盒逐区块摆件。
只认 `twilightforest:hollow_tree`：`swamp_hollow_tree` 虽然共用同一套件，但它换了木头，井壁不该跟着变。
`WorldgenTests` 用六条用例钉住：横截面与井口清理、空气与流体不动、井底取值范围与二分之一、
补件入口、藤的朝向与那三格（用真的树干件摆一遍再对照）、NBT 往返。

### 偏移仅在一处施加

早先温度偏移包装在 `NoiseChunk.cachedClimateSampler` 之中，只有区块落盘的群系带有偏移；
树洞判定所读取的 `context.randomState().sampler()` 不含偏移，于是两处判出不同的群系，巨树因此生成于沙漠区域内。
当时改用 `HollowTreeSurfaceBiomeMixin` 仅为树洞重新计算一次，其他白名单结构与 `/locate biome` 的结果仍然是错的。

也曾尝试把偏移整体迁移到 `RandomState`，同时包装 `router` 与 `sampler`。
该方案能跑，但性能严重下降：包装器进入了 `NoiseChunk` 的噪声图，
`locate structure` 的耗时从 0.1 秒变成单刻超过 60 秒，直接触发看门狗。

目前 `RandomState` 为温度路由绑定同一套二维噪声，结构与区块采样器共享这套噪声。
两条路径都由 `PaletteBiomeSource` 在选取群系前将噪声与晨昏线法向距离合成一次。
`NoiseChunkTemperatureMixin` 与 `HollowTreeSurfaceBiomeMixin` 已被删除。
`ChronoTemperature` 直接实现二维噪声函数，无需包装原版温度函数。
