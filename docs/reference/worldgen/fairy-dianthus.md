# 仙灵石竹的生成与行为

[返回世界生成与群系](README.md)

## 仙灵石竹

蓝色沙漠的表面长两种新的多方块植物：`dawnduskterminal:fairy_dianthus_small`（小仙灵石竹，1~3 格）与
`dawnduskterminal:fairy_dianthus`（大仙灵石竹，主柱 4~12 格，中下部 0~2 根分支柱）。

两者都不生长：方块没有 `randomTicks()`，也不实现 `BonemealableBlock`。
两者都发光：光照 10（`lightLevel`），并且贴图**满亮度渲染**——`Properties#emissiveRendering`，
NeoForge 的区块网格会把这两块方块的顶点光照钉在 15。
放置规则与其他植物一样：脚下是沙类或土类，或者**同一种**仙灵石竹的下一格；脚下被挖掉时整根断开。
两种植物互不相认——矮的立在高的上、高的立在矮的上都不成立（`AbstractFairyDianthusBlock#canSurvive` 比的是 `== this`）。
**只有高的那一种有碰撞箱**；矮的是可以走过去的。

**稀疏度**按原版沙漠来：`placed_feature/fairy_dianthus.json` 是 `count` 1 + `rarity_filter` 12，
也就是平均每 12 个区块只掷一次点（原版沙漠仙人掌是 6 / 13）。
每次掷出的点长成一簇，簇的参数在 `configured_feature/fairy_dianthus.json`：`radius` 5、`small_count` 12、`large_count` 2，
所以平均每 12 个区块一簇、约 14 根柱子：单簇够大，整体仍然稀疏。

**一簇的几何**由 `modules/terrain/world/FairyDianthusFeature` 一次摆完：

- 先在同一片（同一个圆心、同一个半径）里撒 `small_count` 根矮的，每根 1~3 格；
- 再从同一个圆心、同一个半径里取 `large_count` 个位置长高的——所以高仙灵石竹的分布**必然落在矮的那片之内**，反过来不成立；
- 主柱高度取 4~12；分支柱从主柱的**下半段**伸出（`y <= 主柱高度 / 2`），只与主柱相邻（水平距离正好 1 格，不额外延伸），
  分支柱的顶端一定低于主柱顶端；
- 同一格允许分出多根分支：摆分支时是在**当前状态**上再加一个连接，不拿默认状态覆盖。

高度图取 `MOTION_BLOCKING` 而不是 `WORLD_SURFACE_WG`：两者在世界生成时都准，但只有前者随方块更新，
所以同一份代码在游戏测试里对着刚铺好的沙台也能取到正确高度。

**方块状态**：`part`（`stem` / `branch` / `turn`）加四向布尔（`north/east/south/west`）。
`part` 决定竖柱用哪一份模型，四向布尔决定连接柱。

**竖柱的贴图是连接纹理**：`fairy_dianthus.png` 左上角是 3 列 × 2 行的六个连接变体，每列一条完整的侧面（8 像素宽）。
它不是「东南西北各一块」，而是「这个面的左右两侧有没有分支」：

| 位置 | 像素范围 | 含义 |
|---|---|---|
| 第一行第一个 | x 0~8，y 0~16 | 这个面的左右都没有分支 |
| 第一行第二个 | x 8~16，y 0~16 | 这个面的右边有分支 |
| 第一行第三个 | x 16~24，y 0~12 | 这个面的左边是主柱（十二格高，给转向件用） |
| 第二行第一个 | x 0~8，y 16~32 | 这个面的左边有分支 |
| 第二行第二个 | x 8~16，y 16~32 | 这个面的两边都有分支 |
| 第二行第三个 | x 16~24，y 16~28 | 这个面的右边是主柱 |

「左右」按站在方块外面看这个面算（与 vanilla `FaceInfo` 的顶点顺序一致）：北面的左边是东、东面的左边是南、
南面的左边是西、西面的左边是北。每个面取哪一条，取决于**该面左右两侧**有没有连出去的分支；
转向件则看主柱在它哪一侧（`main_left` / `main_right`），其余面用「没有分支」那条；
十二格高的那两条贴图是十六格那两条的镜像，所以转向件用它们时左右要反过来（生成脚本里对调的只有 `turn` 一支）。

竖柱因此不是一个模型加状态，而是**按状态生成的一整套模型**：`tools/generate_fairy_dianthus_models.py`
按上面的规则生成 19 份竖柱模型（`stem` 一份、`branch` 十五份、`turn` 一份、`drop` 一份、`hang` 一份）与
`blockstates/fairy_dianthus.json` 的 multipart 条目；`tools/check_fairy_dianthus_connection.py` 反过来
把每份模型的面换算回贴图区名字，
并确认六条贴图区在 PNG 里整块不透明（漏空一眼就能看出来）。
改贴图布局时先改生成脚本里的 `TILES`，再重跑脚本，不要手改模型。

**连接柱与转向件的朝向由模型旋转给出**：示例里连接柱是 8×4×8 的盒子绕 X 轴转 90°。
元素的 90° 旋转 vanilla 不支持，但**方块模型**级的 `x` / `y` 旋转支持（原版 `small_amethyst_bud`
就是「模型朝上、靠 `x: 90` 转到正面」）。所以连接柱按示例**未旋转**的位置写（8×4×8，y 0~4、z 4~12），
UV 取贴图里对应那条的横带，再由 blockstate 的 `x: 90` 加各方向的 `y` 转到位：南 `x: 90`、北 `x: 90, y: 180`、
东 `x: 90, y: 270`、西 `x: 90, y: 90`。这样几何与 UV 一起被转。

**拐角只有一份模型，四个方向靠 `y` 旋转**：`turn` 与 `drop` 都按「连接朝南」写一份，blockstate 里
南 `y: 0`、西 `y: 90`、北 `y: 180`、东 `y: 270` 转过去（与连接柱同一套角度）。
转向件的两端**不对称**：上端是那块 8×8 截面 `(24,0)-(32,8)`，下端是示例里的底面视图 `(0,0)-(8,8)`。
碰到「底面朝世界固定方向」时改的是**朝向**——整份模型跟着连接做 `y` 旋转，不是换贴图。

**向下拐角是转向件的竖直镜像**（y → 16 − y）：几何换到格底（0~12 像素），面按镜像规则整份推导——
四个侧面留在原方向、uv 上下对调 `[u1, v2, u2, v1]`；**上下面互换**再各自对调，
所以拐角的上端拿到的是转向件下端那块底面视图，下端是镜像的截面。
vanilla 不校验 uv 顺序（`BlockFaceUV#getV` 只按顶点号取 `uvs[1]` / `uvs[3]`），对调即镜像，不用另画贴图。

**侧面依附关系**：转向件与向下拐角都必须靠着它们连着的那一格（`FairyDianthusBlock#canSurvive` / `isSupport`）。
主柱被挖掉时整根分支柱一起断；反过来主柱不依赖分支柱，它自己立在下面那格上。
**下垂柱的支撑在上面**：`canSurvive` 只看上面那一格（`Part.DROP` 或 `Part.HANG`），
`updateShape` 在 `UP` 方向变化时重判，所以拐角一没，下面整列跟着断。
`getShape` 与 `getCollisionShape` 都是「柱子 ∪ 连接柱」，转向件的柱子按抬起后的 `TURN_STEM`（y 4~16）算、
向下拐角按 `DROP_STEM`（y 0~12）算，
所以分支那几格的瞄准框与碰撞箱都比光秃秃的柱子宽，也不会框住没东西的那几像素空气。

**向下的分支**：**只抽到一根分支时**，大仙灵石竹有 **5%** 的概率
（`FairyDianthusFeature.DOWNWARD_CHANCE`）在同一个分支点的
**对侧**再挂一根向下的分支。判定用的是「真正摆成了几根」而不是抽签抽到几，所以分支点确实存在才可能挂。

几何：主柱那一格补一个朝外的连接，对侧相邻那格摆一个**向下拐角**（`part=drop`，转向件的竖直镜像，
柱子占 0~12 像素、连接柱仍在 y 4~12），再从拐角往下接 1~3 格**下垂柱**（`part=hang`，四面都是普通柱子贴图）。
往下不是空气的地方挂不起来，这时连拐角也不摆——不会留下孤零零一个拐角，也不会在主柱上留连接。

**手动挂**：创造模式手持 `dawnduskterminal:fairy_haniwa` 对着大仙灵石竹主柱的侧面右键，就在那一侧挂一根
向下的分支（`item/FairyHaniwaItem` → `FairyDianthusBlock#placeDownwardBranch`）。几何与生成器同一套，
下垂柱长度也照同一个掷法掷 **1~3 格**（不是固定 3 格），下面放不下就按实际能放下的格数挂；
生存模式、点上下两面、这一侧已经有连接、或外面没地方，一律不动。

几何是 `FairyDianthusFeature#placeDownward` 一个方法摆完的，游戏测试直接调它，不依赖那 5% 的运气。

**挖掉任意一格**（拐角或任意一根下垂柱）会把整列一起拆：`playerWillDestroy` 里上下各扫一遍收集整列，
逐格 `removeBlock`。挂在 `playerWillDestroy` 而不是 `playerDestroy` 是因为后者在创造模式下不调用，
而「整列一起断」在创造模式里同样要发生。

掉落：整列只掉**一个** `dawnduskterminal:fairy_haniwa`（仙灵埴轮），不走战利品表，
也不会同时再掉繁缕菜。被主柱自然带断（主柱被挖、拐角失去侧面支撑）时不掉——那是「断了」不是「挖下来」。

**矮的那一种的偏移是一列一个，且由坐标决定**：`FairyDianthusSmallBlock.OFFSET`（0~3）选出
`fairy_dianthus_small{,_1,_2,_3}` 四份模型，各自把柱子挪 1 像素。整根柱子共用同一个值——向上接的那一格从
下面那格继承（`getStateForPlacement`），生成器给整根柱子写同一个值。

`offsetFor` 是**坐标的纯函数**（位置哈希），不用随机源：客户端预测与服务端结算得到同一个值，
所以放下去不会先显示原位再跳一下；同一格永远同一个值，重进存档也一样。

**音效是仙人掌那套**：原版 `Blocks.CACTUS` 用的是 `SoundType.WOOL`，这里照抄。

**物品栏**：两种物品的 `models/item/*.json` 直接父到基础状态的方块模型（`stem_0000`、`fairy_dianthus_small`），
方块模型自己父到 `minecraft:block/block` 拿到手里的展示变换。

**玩家摆放**：`item/FairyDianthusItem` 只在「点在高仙灵石竹的侧面」时接分支——
被点那格打上朝该侧的连接（`FairyDianthusBlock#withStub`），相邻那格摆一个朝回主柱的转向件（`#turnBase`）。
其余放置一律走原版 `BlockItem`，不会自动连邻居。

**蓝绿色相按坐标偏移**：蓝色沙漠三种植物的贴图都是正中偏青（色相约 180°，绿与蓝几乎相等），
渲染时按坐标挑一条**烘好的色相带**：`tools/generate_hue_sheets.py` 把每张底图转成
`<名字>_hues.png`（纵向 25 条，每条 5°，共 −60°~+60°），每个像素**只换 HSV 的 h**，
明度 V 与饱和度 S 原样带回。

**不走顶点色**：Minecraft 的方块着色只有「顶点色 × 贴图」这一条路，那是乘法，会把亮度压下去，
也会把接近白的高光推到品红与黄（300°/60°，越过 240°/120°）。所以三种植物的面上**一个 `tintindex` 都没有**，
`BlockColors` / `ItemColors` 也不为它们注册任何取色器。

**档位与色相**：第 0 档是 +60°（180° → **240°**，标准正蓝），第 12 档 0°（底图原样），
第 24 档 −60°（180° → **120°**，标准正绿）。实测每一档的平均色相是 239.9° / 179.9° / 119.9°，
误差在 0.1° 以内；帖图里彩度 ≥40 的像素逐像素误差最大 0.7°（低彩度像素因为 8 位量化可到十几度，
但它们本来就接近灰，看不出来）。

**明度不降**：每一档的平均 V 都是 254.9，与底图一致——转色相不动最大通道，一个通道到 255 之后固定住，
继续转只能去压其余通道，这正是「色相是比例、不是乘数」的结果。
要说明的是 Rec.601 加权亮度（`0.3R + 0.59G + 0.11B`）会随色相变：中性 221 → 蓝端 168、绿端 215。
绿通道权重是蓝的 5.4 倍，所以「同一个明度下绿比蓝亮」是固有事实，任何保色相的变换都躲不开。

**按坐标选哪一档**：`world/ChronoPlantTints#fairyDianthusBand` 用 20 格起的三层值噪声算档号（只吃 x 与 z，
所以整根柱子上下同一档），客户端 `client/model/HueBandModel` 在 `getModelData` 里拿到坐标算出档号，
再在 `getQuads` 里把 V 从「整张带图」缩到 1/25 并平移到那一档。

三种植物的接法：

- 两种仙灵石竹的模型贴 `_hues` 带图（`tools/generate_fairy_dianthus_models.py` 一并生成，
  手写的矮柱子与连接柱也在同一处改过），`particle` 仍指原图，破坏粒子不会被压成带图里的一条；
- 夜光灌木的模型父在 `minecraft:block/cross` 上，`cross` 同样改指带图，另加一条 `particle` 指原图；
- 小仙灵石竹与夜光灌木各有一个没有物品形态的盆栽方块，见下文「花盆形态」，模型同样贴带图。

物品图标里两种仙灵石竹的 `models/item/*.json` 父在方块模型上，也在同一条包装里：
物品拿不到坐标，落到第 12 档（原色），所以背包里显示的就是贴图原样。
夜光灌木的物品图标父在 `item/generated` 上，本来就没有着色。

**花盆形态**：小仙灵石竹与夜光灌木各有一个盆栽方块，`potted_fairy_dianthus_small`（`FairyDianthus#POTTED_SMALL`）与
`potted_night_glow_bush`（`NightGlowBush#POTTED`），都是原版 `FlowerPotBlock`，不挂方块实体。
它们没有物品形态，敲掉掉「空花盆 + 那一株」，见 `loot_table/blocks/potted_*.json`。
小仙灵石竹的盆栽模型自带原版花盆的五个元素与一根从土面伸到 16 像素高的 4×12×4 柱子，
侧面 UV 竖向跨度也是 12（一个 UV 单位对一格，与地面模型同样密度，不得照抄地面模型的 16）；
夜光灌木的模型父在
`minecraft:block/flower_pot_cross` 上；两份的 `plant` 都指带图，`particle` 指原图。
`DdtClient#isHueBanded` 认模型名时先去掉 `potted_` 前缀，因此两者同样由 `HueBandModel` 按坐标选档。

**掉落**：精准采集掉方块本体；没有精准采集时 50% 掉一个 `dawnduskterminal:stellaria_veges`（繁缕菜），
另外 50% 什么都不掉。两份战利品表结构相同：一个池，一个 `alternatives`，先试带精准采集的那一支，
再试 50% 概率的那一支，`survives_explosion` 挂在整个池上。
繁缕菜能吃（饥饿 2、饱和 2 点），也能当燃料（800 tick，相当于半块煤炭，常量在
`item/StellariaVegesItem#BURN_TICKS`，物品注册在 `registry/ModTerrainBlocks#STELLARIA_VEGES_ITEM`）。

`FairyDianthusTests` 盯这几件事：发光 10 且不生长、只长在沙土上、两种植物不能互相托住、
只有高的有碰撞箱且连接柱参与瞄准框与碰撞、普通放置不连接且放出来是基础状态、点侧面只连一根、
矮的那一列共用一个偏移、生成器的几何与「高的在那片之内」、带连接的格子是 `Part.BRANCH`、分支只从下半段出、
两头连接都在。

`FairyDianthusLootTests` 钉住掉落：带精准采集必掉本体、没有精准采集只掉繁缕菜且 400 次掷点落在 35%~65%、
繁缕菜的饥饿与饱和度与燃料值。`FairyDianthusDownBranchTests` 钉住向下分支：拐角在对侧且朝回主柱、
下垂柱只靠上面、下面没地方就整根不摆也不留连接、拐角一没整列跟着断、
挖中间任意一格整列一起拆且只掉一件埴轮、概率常量是 0.05。
`cornerModelsFollowTheConnection` 逐面核对：转向件六个面的 uv（上端截面、下端底面视图）、
向下拐角六个面的 uv（侧面对调、上下面互换后对调），以及 `turn` 与 `drop` 每个 multipart 条目都带 `y` 旋转。
`creativeHaniwaCreatesTheDownwardBranch`、`haniwaDoesNothingOutsideCreativeOrOnTopFaces` 与
`handPlacedLengthIsRolled` 盯右键：创造模式能挂出一根、生存与上下两面不动、
同一格连挂 60 次出现不止一种长度。着色那几条在 `ChronoPlantTintsTests`：
第 0 档色相恰为 240°、末档恰为 120°、相邻档步长相等、档号越界夹住、
取样网格里 25 档里用得上 20 档以上且两端都摸得到、坐标上没有 16/32 格周期。
