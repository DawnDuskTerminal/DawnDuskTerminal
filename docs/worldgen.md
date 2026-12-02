# 世界生成

维度的 id 为 `dawnduskterminal:chrono`，生成类型为 `minecraft:noise`。
群系源为 `dawnduskterminal:palette`，地形设置为 `dawnduskterminal:chrono`。

该维度的实现思路是：将原版主世界的世界生成整份移植进本模组的命名空间，再将其中的方块替换为本模组的调色板方块。
相关的数据文件均位于 `src/main/resources/data/dawnduskterminal/` 目录下。

## 维度类型

维度类型的定义写在文件 `dimension_type/chrono.json` 中。

其中 `fixed_time` 为 12000，即将时间锁定在黄昏，维度内不存在昼夜变化；
`bed_works` 为 true，即允许睡觉，但睡眠只重置重生点。
`coordinate_scale` 为 1.0，`has_skylight` 为 true，而 `has_ceiling` 与 `has_raids` 为 false。
`ambient_light` 为 0.0。
`height` 与 `logical_height` 都是 384，`min_y` 为 -64。
`effects` 指向 `minecraft:overworld`，因此天空与雾色沿用原版特效。
`monster_spawn_light_level` 是 0 到 7 的 uniform。

## 地形设置

地形设置的定义写在文件 `worldgen/noise_settings/chrono.json` 中。

其中 `default_block` 是 `dawnduskterminal:canopy_stone`，`default_fluid` 是 `dawnduskterminal:portal_fluid`，等级为 0。
`aquifers_enabled` 是 true，`sea_level` 是 63，`ore_veins_enabled` 是 true。
`lava` 噪声指向 `dawnduskterminal:aquifer_lava`。
`noise` 的 `height` 为 384，`min_y` 为 -64。
`noise_router` 取自移植后的原版主世界路由。
`surface_rule` 是一张按群系分支的大表，其默认产物是 `canopy_stone`。
`spawn_target` 沿用原版主世界。

### 石岸的砾石

石岸群系（`stony_shore`）的地表规则保持原版移植后的形态：噪声判据在顶面挑出成片的砾石，
斑块之外的顶面是 `canopy_stone`，洞顶一律退回 `canopy_stone`。

唯一的改动是把两条地表分支（水面以上与水面以下各一条）里的砾石产物换成 `orange_marble`。
原版的砾石斑块因此在石岸表现为大理石斑块，判据、分支结构与 `canopy_stone` 兜底都不动。

这条改写由 `tools/port_overworld_worldgen.py` 的 `apply_stony_shore_surface` 完成。
该函数按 `result_state` 的方块名精确匹配砾石，分支内其余方块不受影响。
重跑移植脚本即可复现，不属于需要手工补回的那一类。

## 地形方块的随机纹理与音效

石类方块的方块状态是一串随机变体，客户端按方块位置挑一条，所以同一片石头不会看出重复。
关键在于**侧面**：整块绕 Y 轴转多少度，四个侧面都还是同一张贴图、同一个朝向——纯旋转不会让侧面变。
侧面要变，只有换上 `minecraft:block/cube_mirrored_all` 那套把 UV 翻过来的镜像模型。
两组的差别只在旋转档数：

| 写法 | 原版原型 | 变体 | 方块 |
|---|---|---|---|
| 有向随机 | `minecraft:block/stone` | 模型 + 镜像模型各转 0/180，共 4 条 | 苍穹石、绿片岩、暮光石、粉砂岩、榴辉岩 |
| 无向随机 | 沙子四档旋转再加镜像 | 模型与镜像模型各四档，共 8 条 | 紫苏岩、路之沙、不醒沙、混乱石 |

有向那组是横向层理的贴图，按原版 `stone` 抄：只转 0/180，镜像把层理左右翻过来，合起来四种朝向；
不做 90/270，是因为层理转 90° 会立起来，与这种石头对不上。
无向那组是噪点贴图，没有层理可翻，怎么转都成立，于是四个 90° 档各配一份镜像全开，
八条里侧面有正反两种——纯旋转的四条在侧面像素上完全一致，这也是为什么必须带镜像。

镜像不额外出贴图：`<方块>_mirrored` 模型父在 `minecraft:block/cube_mirrored_all` 上，`textures.all`
仍指这一块自己的那张 png，由父模型把 UV 翻过来。

赭石与橙大理石不在上面两栏里，都是单变体：两者的贴图都是可平铺的周期图，
旋转与镜像都不产生新的像素排布，随机变体只会白占状态条目。

霞土（`rosy_dirt`）照原版 `dirt` 走第三条路：四条纯旋转（`y` 0/90/180/270），**只转不镜像**。
它的贴图是噪点，侧面翻不翻看不出来，所以这一条不提供镜像模型，侧面按「不管」处理。
霞草方块本来就有这四条，写在它的 `snowy=false` 那一组里。

音效按原版对齐：紫苏岩一档（紫苏岩本体、赤钼矿、狄拉克矿与六块 `charnockite_*_ore`）用
`SoundType.DEEPSLATE`，与深板岩一致；苍穹石一档与其余石类用 `SoundType.STONE`。
矿石的音效跟着宿主石走，`ModChronoOres` 里由 `HostTier` 一处给定。

`BlockStyleTests` 盯这几件事：两组的变体数与旋转档（有向 4 条只转 0/180，无向 8 条四档各配镜像，
两组都必须带镜像模型并复用同一张贴图），霞土的四条纯旋转（且不得有镜像模型），以及紫苏岩一族的音效。

## 移植文件

`tools/port_overworld_worldgen.py` 从 Gradle 缓存中的反编译客户端 jar 里抽取原版的
`density_function`、`noise` 与 `noise_settings`，并在改写命名空间后写入本模组。

`density_function/` 目录包含 `overworld/` 子目录。

`noise/` 目录存放移植过来的噪声参数。
其中只有 `noise/temperature.json` 的 `firstOctave` 经过改动，详见「温度噪声频率经过手工调整」。

`multi_noise_biome_source_parameter_list/` 目录存放原版主世界与下界的多噪声参数表副本。

`configured_carver/` 目录存放洞穴与峡谷的配置。

`configured_feature/` 与 `placed_feature/` 目录存放移植过来的特征。

移植脚本把群系中的放置特征引用，以及放置特征中的配置特征引用，都改写到 `dawnduskterminal:` 命名空间。

`configured_feature` 内部嵌套的引用不在改写范围之内。
因此 `random_selector` 中 `feature` 与 `default` 两个键指向原版的部分需要手工补齐，详见「已知问题」。

## 易矿

易矿（`dawnduskterminal:transfore_ore`，方块在 `ModChronoOres`）是本模组自己的矿，
挖下来掉 `dawnduskterminal:transfore`，烧成暮色森林的转换粉。属性照苍穹石那一档的矿石抄：

| 项 | 值 |
|---|---|
| 硬度 / 爆炸抗性 | 2.5 / 9 |
| 音效 / 地图色 | `SoundType.STONE` / `MapColor.STONE` |
| 工具 | `#minecraft:needs_iron_tool` 与 `#minecraft:mineable/pickaxe` |
| 经验 | 0（掉材料而不是方块本身，与粗矿那一类一致） |

放置特征为 `dawnduskterminal:ore_transfore`，配置特征是同名的 `minecraft:ore`：

- 只挂 `dawnduskterminal:stone_ore_replaceables` 一张标签，也就是上层那一档宿主石
  （苍穹石、赭石、绿片岩、榴辉岩）。高度带整体在 y10 以上，不会落进紫苏岩那一档；
- 高度带 y10~280，形状是 `trapezoid`，两端稀、中间密；
- 每区块 20 次、矿脉尺寸 8（作者调过一版：初版是 2 次、4 格）；
- `discard_chance_on_air_exposure` 为 0，露出洞壁的矿不会被刷掉。

五十七份调色板群系的特征表里都挂了这条放置特征（紧跟 `ore_dirac` 之后），
`gametest/TransforeTests` 因此既查特征 JSON 的次数与两端，也遍历加载后的 `Biome` 注册表，
要求每一个 `dawnduskterminal:` 群系都引用了它——漏一份群系，或者写了一个不存在的特征 ID，都会红。


## 主世界矿石

维度里的六种主世界矿石（铜、铁、金、红石、青金石、钻石）全部由本模组自己的方块生成，不再铺原版矿石。
六种各有一对调色板副本，按宿主石分成两档：

| 档 | 方块命名 | 硬度 | 爆炸抗性 |
|---|---|---|---|
| 上层（苍穹石） | `canopy_stone_<矿石>_ore` | 2.5 | 9 |
| 深层（紫苏岩） | `charnockite_<矿石>_ore` | 5.0 | 9 |

硬度与爆炸抗性照抄宿主石，取自 `ModTerrainBlocks` 里 `CANOPY_STONE` 与 `CHARNOCKITE` 的同一组属性。
两档的分界就是两张方块标签：`dawnduskterminal:stone_ore_replaceables`（苍穹石、赭石、绿片岩、榴辉岩）
与 `dawnduskterminal:deepslate_ore_replaceables`（紫苏岩、暮光石）。
每条特征对两张标签各挂一个目标，所以石头里长出来的是上层那一档，深层的石头里是紫苏岩那一档。

其余属性逐项照原版矿石：需要正确工具、玄武岩音色，音效与地图色按宿主石取
（苍穹石一档是石头音效，紫苏岩一档是深板岩音效），并挂进 `#minecraft:needs_iron_tool`
与 `#minecraft:mineable/pickaxe`。红石矿用 `RedStoneOreBlock`，点亮时发光 9；
青金石矿与钻石矿分别是 2~5 与 3~7 点经验，其余三块经验为 0。

战利品表写在 `data/dawnduskterminal/loot_table/blocks/` 下，逐条对着原版矿石的表抄：
精准采集掉本体，否则掉原料（铜、铁、金三块掉粗矿），数量区间、时运公式与爆炸衰减都与原版一致。

**它们不进创造模式物品栏**：创造栏的条目由 `ModCreativeTabs` 逐个点名，这十二块只作为世界生成的产物存在，
想要带在身上只能精准采集。`OverworldOreTests.overworldOresStayOutOfTheCreativeTabs` 钉住这一条。

方块状态、方块模型、物品模型与战利品表都由 `tools/generate_overworld_ore_assets.py` 按同一张六种矿石的表生成。
改矿石种类时改脚本再重跑，不要手改这四份 JSON。

### 生成

每种矿只有一条放置特征（`dawnduskterminal:ore_<矿石>`），共六条，各指向同名的配置特征。
原版「上带 / 下带 / 埋藏」那几种变体已合并成一条，因此也不再有空气暴露上的区别：
六份配置特征的 `discard_chance_on_air_exposure` 全部是 0，露出洞壁的矿不会被刷掉。

次数按原版每区块尝试的六成取整，铁另按作者调定的 33 落地；高度带六种互不相同。

| 矿石 | 原版特征与次数 | 本维度 | 矿脉尺寸 | 原版高度带 | 本维度高度带 |
|---|---|---|---|---|---|
| 铜 | `ore_copper` 16 + `ore_copper_large` 16 | 19 | 10 | -16 ~ 112 | -32 ~ 200 |
| 铁 | `ore_iron_upper` 90 + `ore_iron_middle` 10 + `ore_iron_small` 10 | 33 | 9 | 80 ~ 384（中带 -24 ~ 56，小簇 -64 ~ 72） | -64 ~ 176 |
| 金 | `ore_gold` 4 + `ore_gold_lower` 0~1 | 3 | 9 | -64 ~ 32 | -64 ~ 128 |
| 红石 | `ore_redstone` 4 + `ore_redstone_lower` 8 | 7 | 8 | -64 ~ 15（下带 -96 ~ -32） | -64 ~ 112 |
| 青金石 | `ore_lapis` 2 + `ore_lapis_buried` 4 | 4 | 7 | -64 ~ 64 | -64 ~ 144 |
| 钻石 | `ore_diamond` 7 + `ore_diamond_medium` 2 + `ore_diamond_buried` 4 | 8 | 8 | -64 ~ 16 | -64 ~ 96 |

六种合计从每区块 177.5 次尝试降到 74 次（铁按 33 计入）。
每一段内部是 `uniform`，六段互不相同，深浅次序与原版一致：钻石的顶最低（96），
往上依次是红石 112、金 128、青金石 144、铁 176、铜 200；只有铜不从基岩起算（-32）。
`ore_diamond_large` 那条每 9 区块一次的大矿簇并进了钻石这一条。
`OverworldOreTests.oreFeaturesKeepTheReducedCountsAndTheirOwnHeightBands` 逐条核对次数与两端，
并断言六个上界互不相等——写成同一个范围会直接失败。调次数时 JSON 与那张表要一起改。

原版的形状（上带、中带与小簇叠出来的双峰）没有保留：三种并成一种之后要表达「偏深」，只能靠段的上界。
段内因此是均匀的，深层的密度比主世界低，这是「次数减四成」（铁更少）与「高度带放宽」同时要求的必然结果。

`tools/port_overworld_worldgen.py` 会把这些文件写回原版数值，重跑之后要按本表再改一遍。

### 三废石与暮光石

赭石、绿片岩、榴辉岩与暮光石由四条「石头变体」特征铺设（`ore_granite`、`ore_diorite`、
`ore_andesite`、`ore_tuff`），每条各上下两层。次数同样按六成取整：

| 放置特征 | 原版 | 本维度 |
|---|---|---|
| `ore_granite_upper` `ore_diorite_upper` `ore_andesite_upper` | 每 6 区块一次 | 每 10 区块一次 |
| `ore_granite_lower` `ore_diorite_lower` `ore_andesite_lower` | 2 | 1 |
| `ore_tuff` | 2 | 1 |

上层三条正好 -40%；下层三条只能取整数（2 的六成是 1.2，落到 1），实际是 -50%。
同一个群系里这两层合起来从每区块 2.17 次尝试降到 1.10 次，即 -49%。
暮光石只有一条特征，按 -50% 落地。

### 暮色森林群系

十二份暮色森林内容的副本（forest、birch_forest、plains、savanna 等）原本引用暮色森林自己的
`twilightforest:legacy_redstone_ore`、`legacy_diamond_ore` 与 `legacy_lapis_ore`，那三条放的是原版矿石方块。
这些引用已换成上面那六条特征，与其余群系共用同一套次数与高度带。

### 蛇形大矿脉：只换方块，不动频率

原版大矿脉由 `OreVeinifier` 生成，方块状态写死在枚举常量里，数据包够不到。
`ChronoVeinPalette` 把其中的方块全部换掉：花岗岩换赭石、凝灰岩换暮光石，
矿石方块换成上面那两档副本（十二块原版矿石全部覆盖，石头一档进苍穹石，深板岩一档进紫苏岩）。
粗矿块（`RAW_COPPER_BLOCK` 与 `RAW_IRON_BLOCK`）保持原样。

**矿脉自身的生成概率与高度带一个数都没改**：铜脉 `0 ~ 50`、铁脉 `-60 ~ -8` 都还是原版那一套，
这条路径也进 `OverworldOreTests.vanillaOresBecomeThePaletteOres`，只管方块对不对，不管频率。

晨昏线维度不生成绿宝石矿。
虫蚀石仍由 `ore_infested` 引用原版配置特征生成。

## 模仿者

模仿者沿用原发光地衣的多面附着特征，在原有群系的洞壁、洞顶和地面生成。
每区块尝试 104 至 157 次，候选点须位于生成地表以下至少 13 格。
普通岩石宿主限于苍穹石和紫苏岩，模仿者也可附着于晨昏线生成的矿石。
附着于真矿时，模仿者使用该矿石的贴图。
若多个附着面均为真矿，则按下、上、北、南、西、东的顺序选择。
附着面均无真矿时，初始宿主决定浅层或深层伪装池，坐标决定所选矿石。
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

## 调色板群系源

`PaletteBiomeSource` 注册为 `dawnduskterminal:palette`。
维度配置引用原版主世界气候预设与模组群系标签。
群系源读取温度、湿度、大陆性、侵蚀、深度与怪异度，再调用原版最近匹配算法。
其中温度叠加晨昏线偏移，其他五项沿用维度采样器。
原版匹配结果按同名路径替换为模组群系。
例如 `minecraft:plains` 映射为 `dawnduskterminal:plains`。

气候深度低于 −1.6 时优先使用天门群系，维度顶端那一格因此恒为天门。
区块生成阶段刷动物取表所用的群系另见 [群系对照](biomes.md) 的「区块生成用哪一份表」一节。
其余位置根据最终温度在原版表和对应的极温表中选择。
带界与河海的规则见「温度映射与极温气候表」。

群系副本通过特征表铺设本模组的方块。
地形方块则由噪声设置中的地表规则决定。
暮色森林占位副本的内容来源见 [群系对照](biomes.md)。

### 蓝沙沙漠在极夜

`dawnduskterminal:blue_desert` 是自建群系，地表为蓝色的 `road_sand`。
气温按雪地设定：`temperature` 为 `-1.2`，`has_precipitation` 为 `true`；
该群系的特征表中没有仙人掌、枯灌木与沙漠水井（原版沙漠的特征表中带有这三项），只保留绿洲的甘蔗与南瓜。

蓝沙沙漠使用冷端的雪原气候原型，具体分布由大陆性、侵蚀等参数共同确定。
`ChronoFreezeFeature` 通过 `#dawnduskterminal:no_surface_frost` 在蓝沙和极带标记地表跳过霜片生成。
水面冻结仍按群系条件判定。

### 仙灵石竹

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

**一簇的几何**由 `world/FairyDianthusFeature` 一次摆完：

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
- 夜光灌木的模型父在 `minecraft:block/cross` 上，`cross` 同样改指带图，另加一条 `particle` 指原图。

物品图标里两种仙灵石竹的 `models/item/*.json` 父在方块模型上，也在同一条包装里：
物品拿不到坐标，落到第 12 档（原色），所以背包里显示的就是贴图原样。
夜光灌木的物品图标父在 `item/generated` 上，本来就没有着色。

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

### 夜光灌木

`dawnduskterminal:night_glow_bush`（夜光灌木）是蓝色沙漠里的一丛小灌木，摆法与分布都照原版枯死的灌木。
贴图不是新画的：把原版 `minecraft:block/dead_bush` 的 16×16 复制进项目，按亮度把四档棕色换成仙灵石竹的配色
（最暗是薄荷绿 `(64,255,194)`，最亮是白），落在 `textures/block/night_glow_bush.png`。

**光照 7**（`NightGlowBushBlock.LIGHT`），并且贴图满亮度渲染（`Properties#emissiveRendering`），
所以它在夜里也是一丛亮着的灌木。它不生长：没有 `randomTicks()`，也不接受骨粉。

**它与仙灵石竹共用同一套按坐标的色相带**：模型父在 `minecraft:block/cross` 上，`cross` 指
`night_glow_bush_hues`（带图），另加一条 `particle` 指原图；选档的包装器与两种仙灵石竹是同一个
（`client/model/HueBandModel`），规则见上文「仙灵石竹」。
它的物品图标父在 `item/generated` 上，没有色相带，所以背包里是贴图原样。

**摆放条件与原版枯死的灌木同一套**：底面判定用的是同一个方块标签 `#minecraft:dead_bush_may_place_on`
（沙类、陶瓦、土类），脚下被挖掉时随之消失。方块属性也照抄原版：可被替换、无碰撞、一碰即碎、草类音效、
随机 XZ 偏移。

**分布与原版枯死的灌木完全一致**：`configured_feature/night_glow_bush.json` 是 `random_patch`，
`tries` 4、`xz_spread` 7、`y_spread` 3，内层 `simple_block` 只往空气里放；
`placed_feature/night_glow_bush.json` 是 `in_square` + `heightmap WORLD_SURFACE_WG` + `biome`。
这两份文件逐字对应原版的 `patch_dead_bush`，只换了要放的方块。它挂在 `biome/blue_desert.json` 的
`vegetal_decoration` 层末尾，紧挨着仙灵石竹。

`NightGlowBushTests` 断言两件事：光照 7 且不生长；沙能托住、石头不能托住，且脚下消失时灌木随之消失。

### 植物着色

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
蓝色沙漠那三种植物（两种仙灵石竹与夜光灌木）不参与群系着色：它们的色相来自坐标而不是群系，
规则单独写在 `ChronoPlantTints#fairyDianthusBand`，见上文「仙灵石竹」一节。

### 恶地、沙漠与白地

恶地一族与沙漠沿用原版热档的气候点。
沙漠使用原版地表深度条件，沙子替换为不醒沙，砂岩替换为粉砂岩。
白地使用原版平原气候点，选格温度高于 1。

白地地表铺设粉砂岩，其矿石与洞穴配置源自恶地副本。
白地自身的环境气温为 2.0，且无降水。

### 萤火虫森林

`dawnduskterminal:birch_forest` 装载的是暮色森林 `firefly_forest` 的移植结果。
其中的树、结构、灌木、浆果与萤火虫粒子都保持原样；
该群系的 `temperature` 为 0.5，`has_precipitation` 为 `true`。

其 ID 仍为 `birch_forest`，因为占位并不改动注册名，从 ID 即可看出它替代的是哪一格。
显示名在 lang 文件中改为「萤火虫森林」。

### 红草树林

`dawnduskterminal:old_growth_birch_forest` 装载的是上文那份萤火虫森林内容，只把草地与树叶染成红色。
`grass_color` 与 `foliage_color` 给出的是红色，`temperature` 提高到 `0.8`。

该群系同样不改动 ID，显示名在 lang 文件中改为「红草树林」。
这样一来，`birch_tall` 这个特征就没有任何引用者，详见下文「特征移植」。

### 黑森林腹地

`dawnduskterminal:dark_forest` 对应的就是暮色森林的 `dark_forest_center`，详见 `tools/port_tf_biomes.py` 中的对照表。

树叶由 `ChronoFoliageColors` 固定染成 `0xE94E14`，草方块则使用暮色森林 `dark_forest_center` 的调色器。

### 天门松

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

### 向日葵与月葵

`sunflower_plains` 的 `dawnduskterminal:patch_sunflower` 已改为指向本模组的 `dawnduskterminal:sunflower`，
不再生成原版向日葵。它指向的 `dawnduskterminal:sunflower` 配置在
`data/dawnduskterminal/worldgen/configured_feature/sunflower.json`：`radius` 7、`count` 40。

一株由 1~3 格叠成：底段与中段是茎（`sunflower_stem` / `moonflower_stem`），顶段是花盘
（`sunflower` / `moonflower`）。株心的晨昏线参数决定这一株用昼侧还是夜侧那一套；
顶段另有 2% 的概率换成鬼花（`ghoflower` / `lunarghoflower`），规则见 [鬼花](ghoflower.md)。

方块模型只有 `particle` 与两张贴图，没有 element；几何由 `client/SunflowerRenderer` 按株底坐标现算。
叶片模板在 `assets/dawnduskterminal/sunflower/leaves.json`，整株偏移沿用原版 `offsetType` 的算法，
花盘朝太阳或月亮，方向由 `world/ChronoSun#headDirection` 给出。

## 温度映射与极温气候表

设到晨昏线的有符号法向距离为 d，朝昼侧为正。
将 d 除以 5000 得到法向偏移，与原版主世界温度噪声相加后，将最终选格温度限制在 [−2, 2]。
原版温度噪声在全域以系数 1 参与，使用原版温度参数和坐标偏移。

原版主世界气候表的温度端点为 −1 和 1。
量化温度在该范围内时使用原版表，超出时分别使用高温表或低温表。
高温表的温度区间取 [1, 2]，低温表取 [−2, −1]。

极温表只继承水面、河流、洞穴与蘑菇岛：`warm_ocean`、`frozen_ocean`、`deep_frozen_ocean`、
`river`、`frozen_river`、`dripstone_caves`、`lush_caves`、`deep_dark`、`mushroom_fields`。
海岸带（大陆性 −0.19 至 −0.11）另外把 `stony_shore` 与 `snowy_beach` 换成极带石岸与雪滩。
其余原版陆地格一律不进极温表。

内陆地表由 `PolarBandLayout` 的 16 格铺满，每侧一套。
温度固定在带内、深度固定为地表 0，真正能切的只有大陆性、湿度、侵蚀与怪异度四条轴：
大陆性只切陆地段 [−0.11, 1]，怪异度按绝对值切。四条轴各自取三颗种子合并样本上的条件中位数，
切点写在 `PolarBandLayout` 里；每刀把当前节点对半切，16 格因此各占该侧陆地约 1/16（实测 3.5%~9%）。
格号是四位二进制，依次对应大陆性、湿度、侵蚀、|怪异度| 是否大于切点。
怪异度接近 0 的谷地窄带（|怪异度| ≤ 0.05）留给继承的河流，低 |怪异度| 的半边因此拆成 ± 两片；
窄带里没有河的位置由最近邻落回低 |怪异度| 那一格。

白地落极昼第 10 格（干燥、内陆远、高侵蚀、低 |怪异度|），蓝沙沙漠落极夜第 8 格，与两者最平坦的定位一致。
1.21.1 的选格是最近邻（`Climate.RTree` 的平方区间距离），因此格子必须互不重叠：重叠即平局，
胜者由树的遍历顺序决定。`WorldgenTests#polarBandCellsSelectTheirBiomes` 用各格中心断言这一点。


## 标签

`tags/worldgen/biome/palette_biomes.json` 列出全部群系副本。

`tags/block/` 下是本模组的方块标签，供移植过的特征引用。

`data/minecraft/tags/worldgen/biome/` 把副本挂入结构生成与刷怪规则所用的标签。

`data/minecraft/tags/block/` 把模组方块加入原版的石类、土类、沙类与树叶等标签。

`data/twilightforest/tags/worldgen/biome/` 把副本挂入暮色森林结构的群系标签，目前仅有 `valid_hollow_tree_biomes`。

## 世界生成补丁

数据包无法触及的原版硬编码由 mixin 接管，逐条说明见 `architecture.md`。

原版 `createFluidPicker` 写死的 `y < -54` 岩浆带不再替换：
`ChronoAquifer` 在 y<0 的非含水带位置直接给空气，那一段落不成方块。
底层岩浆层由 `ChronoAquifer` 自己给出，见「高度」一节。

`LavaAquiferPaletteMixin` 负责处理深部岩浆含水层。

`PillarsFluidBlockMixin` 使石柱洞穴保持干燥。

`NoiseChunkVeinPaletteMixin` 负责处理大矿脉的花岗岩与凝灰岩，见「主世界矿石」。

温度的晨昏线偏移不在此处实现，而是由群系源处理，详见「温度映射与极温气候表」。

废弃矿井不再是「在原版结构上叠 mixin」，而是原版两份类的**副本**：`structure/ChronoMineshaftStructure`
与 `structure/ChronoMineshaftPieces` 照原版逐行搬运（只改包名、注册名与下面几处刻意偏离），
`structure/ChronoMineshaftWoods` 负责四套木材。副本自己能做的事绝不叠 mixin：
原版的 `MineshaftHeightMixin`、`MineshaftChestLootMixin` 与四个木材 mixin 都已删除。

刻意偏离只有这些：木材按地表群系选（见「废弃矿井」一节）、y 带限制在 `-64 ~ -10`、
群系名单用整张调色板（矿井不再由地下群系决定生不生）、
战利品表换成 `dawnduskterminal:chests/chrono_mineshaft`、箱车挪到铺完地板之后（概率仍按原版的 1/100）、
`wood` 记在 NBT 上、`MineShaftPiece` 的构造函数可见性放开给测试。

识别维度统一依靠噪声设置的 `default_fluid` 是否为 `portal_fluid`。

## 结构

`structure/StructureExclusions` 是白名单，只放行这些结构：

- 原版：废弃传送门、沉船、前哨站、沙漠神殿、雪屋、废弃矿井；
- 暮色森林：树洞、倒下空心木、蘑菇城堡、营地、树篱迷宫、空心矿山。

`StructureExclusionMixin` 负责排除不在白名单之内的结构。

同一文件中的 `UNMAPPED` 与 `LANDMARKS` 记录未放行的暮色森林结构与地标，它们仅服务于日志，不影响行为。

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

#### 树下的竖井

二分之一的巨树在树干底下再接一口竖井（`structure/HollowTreeShafts`）。
井口就是树干内部那节空腔的地板，也就是树根所在的那一层的<b>下一格</b>。
井底按 Y 坐标取：在 `[4, 井口 y - 16]` 上均匀分布。
下界 4 是基岩层之上第一格——地表规则把 y=0 铺满基岩、y=1 到 y=3 逐层变稀
（`docs/设定.md` 的「野生空置域」一节），井格到 4 为止，一块基岩都不碰；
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
该 mixin 把返回的 `GenerationStub` 包一层，等树干与枝条摆完再问一次 `HollowTreeShafts`。
玩家用 `hollow_oak_sapling` 在维度里种树走的是 `generateFromSapling`，件一次装好，
因此那里换一份多带一件的 `StructureStart`；暮色森林的 `StructureTreeGrower` 随后按包围盒逐区块摆件，
井只占树干自己那几列，落不出已加载的区块。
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

目前偏移只在 `PaletteBiomeSource#getNoiseBiome` 中执行一次。
两个采样器在同一坐标给出的原版温度数值相同（仅仅是缓存包装不同），偏移又只存在于这一处，因此最终群系不可能再出现分叉。
`NoiseChunkTemperatureMixin` 与 `HollowTreeSurfaceBiomeMixin` 已被删除。
`ChronoTemperature` 也不再包装任何 `DensityFunction`。

### 网格屋群

`dawnduskterminal:grid_rooms` 是模组唯一的自定义结构，由 Java 生成而不是 jigsaw。
拼图要求件之间包围盒不相交，而这里的相邻房间共用同一列原木，天然重叠；
另外「墙只在外圈」「凹角两面自己带墙」这类判断依赖整张图，拼图的池子只能按件预枚举。
1.21.1 的 `JigsawPlacement` 确实会把所有已摆件的空间累积成 `VoxelShape` 再判重叠（兄弟分支也查），
但上面这些全局条件它表达不了。

结构类型 `dawnduskterminal:grid` 见 `structure/GridStructure`，布局规划见 `structure/GridFrame`。
去皮原木是房间的框架，相邻两个房间共用同一条框架，所以格子步进是「边长减一」。
`GridFrame` 里的 S=5、L=7 都是框架到框架的净跨度；首末行列固定 S，中间一律 L，
相邻两侧的边长因此必然相等。

一层的形状是**大矩形减四个角的切块**：每个角取两个 0–1 的随机数，分别乘该矩形在 x、y 方向的边长，
就是这两条边各缩进多少（0 表示这一角不挖，两边都收得动才落下这一角）；四个角互不相干。
每个切块按阶梯语法落地：内角件 + 一条摆 `rect` 的臂 + 最外一格 `small`，臂外那一整块切掉。

房间件本身只存地板、四角原木与家具，没有墙：墙全部由 `wall/` 件长在真正露在外面的那一面。
楼板与天花板是两套件：平层楼板用 `floor/<体型>`，天花用 `ceiling/<体型>`。
掉落口与绳梯把楼板那一行并进自己的房间件，不再单独成件；内角格用共用的 `floor/inner_corner`、
`ceiling/inner_corner`。
两套纹不一样（天花是倒扣台阶，地板是平铺板材），地板不会回落到天花板件。

### 件

件按**家族目录**放：一个家族就是一整套件（分类目录齐全），件 id 是
`dawnduskterminal:<家族>/<分类>/<件名>`，比如 `dawnduskterminal:grid_rooms/room/rect/furn_04`。
家族名写在结构 JSON 的 `templates` 字段里（必填），由 `GridStructure#piece` 拼出来。

```
data/dawnduskterminal/structure/
  ddt_empty.nbt                 测试共享模板，不属于任何结构家族
  grid_rooms/                   家族：本结构这一套件
    air/ base/ ceiling/ edge/ parapet/ post/ wall/
    floor/  平层楼板，按体型共用：floor/large、floor/rect、floor/small、floor/inner_corner
    room/   按体型分目录：large/ rect/ small/ inner_corner/
```

`room/` 再按体型分一层（`large` / `rect` / `small` / `inner_corner`），件名就是角色，
**只有重名的角色才带序号**：`room/rect/furn_01..07`、`room/small/rope_01..02`，
独一件的直接叫 `empty`、`stair`、`chest`、`corner`。
井口不单独成件：绳梯房的**地板那一行**就是井口，往下那一截由 `wellDown` 在 `afterPlace` 里现铺
（见「装配」末尾），所以房间件与它自己是同一套坐标，不存在「两处必须同名」。

`grid_rooms` 与 `grid_rooms_upper` 是同一个家族的两段高度，共用这一套件；换材质的变体另开一个家族目录、
只改 `templates` 字段。**家族目录名会跟着结构 start 存进区块**（件路径是字符串），改造目录等于改名，
老存档里未探索区块的那些房子会掉件（`place` 只记一行 warn）。

每个 y 段各成一件，件里不拖自己用不到的行走。落笔点相对**该楼层的地板行**（层高 5：地板 `+3`、天花 `+8`）。

下表里的路径都省略了家族前缀。

原来的 `foot/*`（墙脚）已经并进 `base/<体型>`：露出边数是确定的（`rect` 1 条、`small` 2 条相邻、
`large` 与内角件 0 条），所以 `base` 用和房间同一个朝向摆放，本地东那一列（`small` 还有本地南）
就是脚。`base/rect` 因此是 6×3×7、`base/small` 是 6×3×6。

| 目录 | 内容 | 件高 | 落笔点 |
|---|---|---|---|
| `room/<体型>/<角色>` | 四角原木 + 家具（件里也存着空气，但装配时不用它清内空，见「装配」） | 4 | `+4` |
| `room/large/drop`、`room/small/drop_0N` | 掉落口：**自带带洞的楼板**（最低那一行），件从地板行起 | 5 | `+3` |
| `room/inner_corner/corner` | 凹角整件：两面墙、檐口、凹口；楼板与天花板用按体型共用的那两件 | 4 | `+4` |
| `room/rect/stair` | 楼梯下段，**自己带着带洞的天花板**（最后一行落在 `+8`，就是上一层的地板那一行），最后一遍才落 | 5 | `+4` |
| `room/small/rope_0N` | 绳梯房间：地板上开洞，洞口那一列是绳或「梯子 + 活板门」，往下由 `wellDown` 接着铺 | 5 | `+3` |
| `base/<体型>` | 地基，外墙脚也画在这件里 | 3 | `+0`，只在下面没有房间时摆 |
| `ceiling/<体型>`、`ceiling/inner_corner` | 天花板平面（含横梁），只有一行 | 1 | `+8` |
| `floor/<体型>`、`floor/inner_corner` | 楼板；凹角格那份在凹口那一列存结构空位 | 1 | `+3` |
| `air/<体型>` | 5×3×5 / 5×3×7 / 7×3×7 的纯空气，清每一格的室内四行、天花板上面、地板下面 | 3 | 按世界 y 裁 |
| `air/notch` | 1×7×1 的凹口那一列，最后一遍按件里的内容重写：橡木那族整列空气，塔木那族在楼板/天花板那一行是警示塔木 | 7 | `+4` |
| `wall/<large 或 small>_<door 或 plain>_<n>` | 两列：压在框架线上的墙身 / 外装饰 | 5 | `+4` |
| `parapet/<5 或 7>` | 女儿墙，同长度的变体共用一份；两列（框列 + 外沿） | 2 | `+9` |
| `edge/<5 或 7>` | 墙底下那一条地板外伸；只剩最外那一列 | 1 | `+3` |
| `post/column` | 1×1×1 去皮原木柱的锚点，往下的部分由 `afterPlace` 接 | — | — |
| `post/well` | 1×1×1 的一格绳：绳梯房井口下面那一小段，往下由 `afterPlace` 照横截面铺 | 1 | — |
| `post/well_ladder` | 2×1×1：一格梯子（局部 `1,0,0`）+ 并排一格橡木活板门（局部 `0,0,0`） | 1 | — |

件名里的角色段是给装配看的，不需要解析模板内容：

| 角色 | 含义 | 受什么约束 |
|---|---|---|
| `empty` | 空地，只有四角原木与地板 | 门后、楼梯顶、楼梯两端必空（本层两端与上一层两端共四格），楼梯正上方那一格也必空；其余按权重 |
| `furn` | 普通家具房间 | 按权重 |
| `chest` | 宝箱房，箱子是件里自带的方块 | 每座至少一间（先挑格），只有 `rect` 有这件 |
| `rope` | 绳梯，从下层上到本层（占下层室内最上面三格） | 下层重叠格必须全是空地房，或下方没有建筑 |
| `drop` | 地板上有洞，直接掉到下层 | 有下层，且下层重叠格全是空地房 |
| `stair` | 楼梯下段：本层 `+4..+8` 斜上去，`+8` 那行是带洞的天花板 | 有上一层，且能找到位置、体型、朝向都对得上的格 |

**哪个体型能出哪个角色，只由「那个体型目录下有没有这个角色的件」决定**，代码里没有硬编码矩阵：
每个角色都有 `roomsOf(体型, 角色).isEmpty()` 的守卫，放一件 `room/rect/rope_01`，`rect` 就立刻能出绳梯房。

角色的抽取概率按体型各一套（`GridStructure.ROOM_WEIGHTS`），顺序是空地 / 家具 / 宝箱 / 掉落口 / 绳梯 / 楼梯：

| 体型 | 空地 | 家具 | 宝箱 | 掉落口 | 绳梯 | 楼梯 |
|---|---|---|---|---|---|---|
| `large` | 45 | 42 | — | 6 | 3 | 4 |
| `rect` | 15 | 70 | 3 | 3 | 4 | 5 |
| `small` | 20 | 65 | — | 3 | 9 | 3 |

宝箱房比三种跨层件更稀；空房间在 `large` 最多、`rect` 最少。
宝箱房**每座房子至少一间**，靠挑格子的次序保证：一层里先挑宝箱房（`pickChest`），
再挑楼梯，最后挑门，剩下的格子按权重抽（见「装配」）。
一座房子只占一次，其余宝箱房仍按权重抽；所有层都没挑到时 `ensureChestRoom` 兜底，
拿一间 rect 房换掉（先空地后家具）。
每层仍有一部**强制**的上下楼（底层一部绳梯、有上一层时一部楼梯），否则多层房子会接不上；
强制的那部不看权重，权重只管「额外还能不能再挂一部」

**凹角件的凹口**（局部 `6,6`）分三处处理：

- `room/inner_corner` 存空气：这一段本来就不该有东西。
- `floor/inner_corner` 存结构空位（`minecraft:structure_void`）：它铺在楼板平面上，
  而那个位置正好是下层天花板。`BandProcessor` 对结构空位一律不落笔，
  于是这一格由下层的天花板留着，底层则是地形原样——第二层及以上的场合靠的就是这条。
  因此内角格的空气那一遍不能连地板行一起清（见「装配」）。
- `ceiling/inner_corner` 是 `ceiling/large` 把凹口那一角挖掉：否则天花板会在凹口补回一根原木。

写得到这一列的有三类：这一格自己的天花板件与女儿墙件、紧邻两格画在共用框架线上的框架、
以及上一层的地板。凹角件在凹口那一角摆的方块（塔木那族是警示塔木）就压在框架线上，
所以凹角格排在一层的最后落笔（`GridStructure#innerCornersLast`），它的件才盖得住邻居的框架。
天花板还分两批：普通格先摆、墙随后、凹角格最后——墙件最上一行（`+8`）是錾制/封装塔木梁，
与天花板在同一行，比普通格的天花板落笔晚。

整座结构摆完之后还有一遍 `placeNotches`，用家族自己的 `air/notch` 把那一列从楼面往上再写一遍，
由件决定这一列长什么样：橡木那族整列空气，塔木那族在楼板/天花板那一行是警示塔木——
楼板与上一层天花板是同一行，那一行也就是两块警示塔木共用的位置。
这一遍排在件列表最后，同一个区块里谁后摆都一样。

件的来源是建造存档里的整件，导出时按上表的 y 段一段段另存（切分脚本是一次性的，不留在仓库里）。
改件之后照上表重新截一段、拷回 `structure/grid_rooms/` 即可；凹角那三处按本节说明处理。

件文件必须是 **gzip 压缩的 NBT**。`StructureTemplateManager.readStructure` 走的是
`NbtIo.readCompressed`，裸 NBT 会抛 `ZipException: Not in GZIP format`；而 `get` 把异常吞成空的
`Optional`，`place` 只记一行日志就跳过那一件，症状是这类件在整个维度里都不出现，存档本身不报错。
结构方块的 SAVE 写出来的本来就是 gzip（`save` 用 `NbtIo.writeCompressed`），用脚本另存时也要压缩。
`StructureTemplateTests` 把所有件过一遍，见 `docs/development.md`。

#### BandProcessor

`structure/BandProcessor` 管三件事：

1. 按世界 y 裁区间：`air/` 清空件只有 3 行，要清 4 行就按件高分段（`clearBand`），每段裁到自己那一段。
2. 一件分两遍落笔：先只落空气（`Phase.AIR`）把地形挖开，再只落实体方块（`Phase.SOLID`）。
   顺序反过来的话，后摆那件的空气会把前一件摆在框架线上的家具（树皮、栏杆、门）擦掉。
3. 结构空位（`minecraft:structure_void`）一律不落笔。原版只在拼图里认这个块，
   本模组自己往 `StructurePiecesBuilder` 里塞件，所以在这里补上同一条语义。

**这三个参数必须进编解码器。** 件是跟着结构 start 一起写进区块的，玩家分次探索时 start 从磁盘读回来再落笔；
只写 `processor_type`、把 `min_y` / `max_y` / `phase` 丢掉的写法，读回来就全变成「无窗口 + ALL」——
清空件会多写两行空气、把上一层的天花板擦掉，同一份种子在不同探索顺序下长出的房子就不一样
（一次性生成与分次探索的结果对不上，找起来极其费劲）。`StructureTemplateTests`
用原版 `StructureProcessorType.SINGLE_CODEC` 来回编解码钉住这条；旧存档缺这几个字段时按默认值读回，
不会把整座结构丢掉。

### 装配

一层的顺序是「先定摆什么，再落笔」：

1. 算这一层所有露在外面的边（`wallRuns`）。贴着邻居的边不摆墙，房间之间因此敞开；
   被挡住一段时只在最长的那段露边上补一件，不足 5 格留空并报一次告警。
2. 把楼梯正上方那一格记成 `arrivals`：那格强制成空地房（`forcedEmpty`），
   楼梯件最后一行（`+8`）是带洞的天花板，落笔晚于上一层的地板，盖掉它并把洞口挖成空气。
3. 挑宝箱房：`pickChest` 在一格 `rect` 上先占下来，楼梯与门随后绕开它。
   一座房子只占一次，前面的层挑到了后面的层就不再挑。
4. 挑跨层格：先楼梯、再绳/梯（只有底层必修绳梯），详见「上下楼」。
   楼梯还要绕开宝箱房那一格，两端会不会压到它由 `stairHitsChest` 判。
5. 挑门：数量 `max(1, 格数 / 10)`（`DOOR_PER_CELLS`），取不同的格子，**门后的那一格必须是空地**。
6. 剩下的格子按体型的权重抽角色（`ROOM_WEIGHTS`，见「角色」）。

然后按遍落笔：**全部层的清空（纯空气）先做完**，再逐层「空气 → 实体方块」，最后是柱子、绳梯、边框家具、凹口。
末尾还有一遍**楼梯房的天花板行**（`placeStairs`，用 `ALL` 只重写 `+8` 那一行）：
洞口要在上一层的地板落完之后才切得开，而整件重放会把邻居摆在框架线上的墙与家具一起擦掉。
层内普通格先落笔、凹角格最后落笔（凹角的件压在两条框架线上，要盖过邻居的框架）；
天花板件再分两批：普通格先、墙随后、凹角格最后（墙件最上一行与天花板同一行）。

**房间件只落一遍**，而且是实体方块那一遍：室内四行由 `air/<体型>` 清，不靠房间件自己存的空气。
**自带楼板的房间**（掉落口、绳梯）多清一行：空气那一遍从地板行起清（`+2` 而不是 `+3`），
否则平铺楼板或地形会盖在洞口上；实体那一遍件也从地板行起落。
房间里放实体（塔木那间的两辆宝箱矿车）时这条是硬理由：`StructureProcessor` 只管方块，管不到实体，
房间件在空气那一遍里落下就把实体 spawn 一次、实体方块那一遍再 spawn 一次——件里两辆矿车会变成四辆。

- 清空每格两段，各 `ROOF_CLEAR`（4）行：天花板上方 `+9..+12`、地板下方 `-4..-1`。
  提前做完就绝不会擦到已经摆好的东西，也不必给清空算「哪些列要放过」——下层自己的件随后会原样摆回来。
  地板下方那一段**每格都清**：挑空、离房间 3 格以内的格子不长地基与柱子，下面却照样塞着环境方块。
  **只有两段落在房子外面，不清**：顶层天花板以上那一段、底层地板以下那一段。
  清掉它们就是在地里给房子掏出一圈空腔；这栋房子是**埋在地里**的，顶上与底下都该是实心岩层。
  其余各层两段清空都在室内（上一层的室内就是这一层的 `+9..+12`），照清。
- 支撑柱与往下接的柱在 `afterPlace` 里延伸到第一个实心方块：先探再落笔，探到实心才接；
  中途遇到液体、或者探满 24 格（`SUPPORT_MAX_DROP`）还没落地，都不接（不在水面上立柱子）。
- **绳梯房同理**，只是铺的是一整段横截面（`wellDown`）：井口下面先摆一小件
  `post/well`（一格绳）或 `post/well_ladder`（梯子 + 活板门）——绳梯房的地板那一行只有洞，
  活板门那一列从地板下面才开始，所以这一小段得单独成件。往下那一截由 `afterPlace`
  照着它的横截面一格一格复制，撞上实心方块就停。液体与可替换方块都算能走，
  绳/梯自己也算（否则第一格就撞上自己）。**上限与柱子共用一条**（`SUPPORT_MAX_DROP`，24 格）：
  上限之内一路接到地面；超过上限、或者一路都没落脚点，就只铺 3 行（`WELL_ROWS`，
  正好是地基那一层的高度），不在虚空里吊一根到基岩的绳子。这样往下多深都不需要另做件。
  `afterPlace` 每覆盖一个区块就调一次，交进来的 `box` 只是当前区块那一块（整根柱高），
  **所以每根柱子、每条绳梯由它自己所在的那个区块负责接**：整件包围盒会跨好几个区块，
  照着扫就会读到区块外，而世界生成期手里的 `WorldGenRegion` 只认自己那一圈，
  读到圈外直接抛 `Requested chunk unavailable during world generation`，整个区块的生成被打断，
  单人游戏里表现为被集成服务端踢回主菜单。原版的 `WoodlandMansionStructure` 与
  `DesertPyramidStructure` 同样只扫 `box`。
- 这一段只是收尾，件本身早就落完了，所以 `afterPlace` 里每个件各包一层 `try/catch`：
  一个件出意外只让它自己短一截，记一条 warn，不连累同一区块里其余柱子，更不让整个区块的生成作废
  （作废的区块不但踢人，还会在崩溃/紧急保存那条路上留下半成品的结构）。
- 同一件每遍都用同一个朝向，朝向在规划阶段算好存进 `Plan`。

### 上下楼

跨层件的件名带跨度，能落的位置由跨度决定：`drop` 三种跨度都有，`rope` / `ladder` 只有 5×5，
楼梯只有 5×7。每层至少一个：底层必有绳/梯，顶层以外的每层必有楼梯，其余名额只补楼梯与洞口。

| 角色 | 约束 |
|---|---|
| `rope` / `drop` | 下层重叠的格子全是 `empty` 房间（底层没有下层，天然满足） |
| `ladder` | 同上，另外要求下层同跨度（梯子靠墙，不是同一间房就贴不住） |
| `stair` | 上一层必须有一格位置、`kind`、宽、深全一样（`aligned`），那一格强制成空地房；洞口由楼梯件自己的天花板行最后切出。朝向沿用楼梯那一格 |

**配对**：`alignLevel` 把上一层整层平移一段，让某一对同跨度的 `rect` 正好对齐，楼梯因此一定找得到位置。
只比 `kind` 不行：5 宽 7 深与 7 宽 5 深是同一种 `rect`、可以同 `x/z`，但楼梯口与卡口地板转不到一块。

**楼梯两端**：楼梯件沿长边从一头走到另一头，玩家从一端的邻格踏上第一级、从另一端的邻格走出楼梯口。
楼梯格长边两侧的两格在本层、到达格长边两侧的两格在上一层，都由 `markStairEnds` 记成「必须是空地房」。
邻格按「共用一条框架线 + 垂直方向至少重叠两格」找，与 `GridFrame#adjacent` 同一套判据：
一行里的跨度是 5、7、5 混排，往负方向要挪的是**邻格**的跨度减一，拿自己那一格的跨度算就整整差两格。

**互斥**：某一格定了跨层件之后，**同一层**贴边的格子不许再放跨层件（`noClimb`）——
两个洞口挨着会在同一块楼板上连成一片窟窿。上下层不互相挡：洞口开在不同的楼板平面上。

### 朝向

件里的家具都靠着外墙，而外墙在件里固定在同一侧：`rect` 在 east，`small` 在 south 与 east
（`PIECE_WALL_RECT` / `PIECE_WALL_SMALL`，第二面是它的逆时针邻面）。
生成时把这一侧转到格子真正露在外面的那面墙上（`orient`）：

| 形状 | 怎样定 |
|---|---|
| `rect` | 把主面转到露得最长的那条边上；5 宽 7 深的格子只能取 0 / 180，7 宽 5 深的只能取 90 / 270 |
| `small` | 两面墙是个角，先按成对转，凑不出这样的角再退回只看主面 |
| `large` | 没有外墙，家具四向都成立，在规划给的朝向上再随机转一个方向 |
| `inner_corner` | 自带两面墙，照规划给的朝向 |

「哪一面有墙」直接看 `plan.runs`：墙段是 `wallRuns` 先算好的，`orient` 取这一格最长的一段做主墙
（`directionOf` 把边的旋转反推成朝向），不按邻居自己推一遍。

### 多层

层数按权重挑（`STOREY_WEIGHTS`：2 层 50%、3 层 33%、4 层 17%），下限 2，上限是配置里的 `storeys`。
每层各自跑一次 `GridFrame.plan`（种子 `seed + 131k`），矩形长宽、四个角各自挖多深都独立计算，
所以层与层形状不同。矩形大小则逐层只微调：列数与行数各按 `N(0, STOREY_SPREAD)` 取整后累加，再收进 `3..上限`。

层与层之间只有三条规则：

- **地基**：正下方连同外面 3 格的一圈里没有任何房间才长（`roomNear`，查所有更低层），
  柱子也用同一条判据，于是柱子不会贴着邻居的墙面。`large` 本来没有地基与角柱。
  柱子还受结构 JSON 的 `posts` 控制：`false` 时既不摆 `post/column` 锚点，也不往下接
  （塔木那族是浮空建筑，两段都写了 `false`）。
- **女儿墙**：每个墙段都摆（`parapet/<长度>`），位置由墙段自己决定，不按「这一格上方有没有房间」判。

**这几族件是按列摆的，列数决定了落笔角。** 一条边要摆四种件，它们的列数各不相同：

| 件 | 列数 | 本地 x=0 是哪一列 |
|---|---|---|
| `wall/*` | 2 | 框架线（墙身） |
| `parapet/*` | 2 | 框架线（框列） |
| `edge/*` | 1 | 框架线外一格（外伸） |


所以 `placeWall` 里给它们三个不同的落笔角，差在沿外侧方向挪 0/1/2 格；
而且只有「本地 x 与世界坐标同向」的东、南两侧要挪（`Side#forward`），西、北两侧转过 180 度、正好不用挪。
早先这三族件都是三列，最里那一列是纯空气，本来想把室内贴墙那一列的家具擦掉——实测擦不到：
墙的 AIR 遍跑在同层房间的 SOLID 遍之前，而边框家具最后还有一遍 `placeBorder` 重摆。
那一列于是全程是空的，删掉后 `wall` 与 `parapet` 收成两列、`edge` 收成一列。
外墙脚随后并进了 `base/<体型>`（原来那族 `foot/*` 已删）：露出边数是确定的，
`base` 用和房间同一个朝向摆放，本地东（`rect`）与本地南+东（`small`）那两列就是脚。
- **往下接**：有地基的格子把四个角用 `post/column_N` 接到地面；差 3 格以内交给地形适配。
  凹角格的凹口那一角本来就没有地基柱，按件的旋转映射过去后跳过。同一根柱按方块坐标跨层去重。

### 生成高度

`grid_rooms.json` 的 `terrain_adaptation` 是 `none`：结构只摆自己的方块，不在底下或四周补地形。
`beard_thin` 之类会让游戏在建筑轮廓下填一层环境方块，把一个悬空的房子垫成实心。
需要往下接的东西由柱子与绳梯自己延伸（`afterPlace`，只在当前区块那一截里扫，见「装配」）。

这栋房子是**地下**结构，不是地表建筑：设定里基岩层在 y=0，下面是地下区域（`docs/设定.md` 的「地下」一节）。
高度用**两个结构**表达，各自一套结构集、各自的间距与盐，所以两段互不抢丰度：

| 结构 | y 段 | 结构集 |
|---|---|---|
| `dawnduskterminal:grid_rooms` | `-60 .. -30`（y<0 的地下浮岛区） | `random_spread`，salt `8417213`，spacing 32 |
| `dawnduskterminal:grid_rooms_upper` | `8 .. 40`（y>0 的地表以下） | `random_spread`，salt `8417214`，spacing 32 |

两者共用同一份 `type`、同一张群系标签与同一套件；差别只在 `y_min` / `y_max`。

### 塔木屋群

恶魂支线那一套（设定里的「塔木风格的各种小屋、住房、研究室」）：

| 结构 | y 段 | 群系 | 结构集 |
|---|---|---|---|
| `dawnduskterminal:towerwood_rooms` | `-60 .. -30` | `#has_structure/towerwood_rooms` | salt `8417215`，spacing 32 |
| `dawnduskterminal:towerwood_rooms_upper` | `8 .. 40` | 同上 | salt `8417216`，spacing 32 |

群系标签现在是 `dark_forest` 与 `old_growth_birch_forest`（设定里的「黑森林腹地」与「红草树林」还没实装，
后者暂用现在占位的原始白桦树林）。同一份 `type`、同一套装配逻辑，只是 `templates` 指向
`towerwood_rooms` 那一族件（`structure/towerwood_rooms/`）。

这一族与 `grid_rooms` 的差别：女儿墙 1 行、地基带自己的脚；房间件两族一样是 4 行。

两段都写了 `"posts": false`——塔木屋是浮空的建筑，悬空的格子不往下接柱子到地面
（`grid_rooms` 不写这个字段，默认接）。绳梯照旧往下铺。
两族各自一整套件，不再互相借用：塔木那族的件都放自己的 `towerwood_rooms/` 下，
没有 `room/*/rope_*` 就是那一族不出这类房间。
塔木的门是 `wall/large_door_01` 与 `wall/small_door_01`，门洞里那面是重现方块。

`room/rect/furn_06` 是红石机关房，其中两辆宝箱矿车分别位于局部 `(3,2,1)` 与 `(2,3,1)` 的动力铁轨上。
两排漏斗上方各有一段普通铁轨和三段动力铁轨，紧邻红石块的六段动力铁轨以激活状态保存。
结构处理器先放置漏斗及其他支撑方块，再放置铁轨。
铁轨不参与结构破损，连接形状由原版根据邻轨计算。
房间内的宝箱方块使用熔炉房战利品表。

不要把两段塞进同一个结构里掷硬币——那样每一段都只剩一半的结构，等于把丰度砍半。
**新增结构 id 必须同时进 `StructureExclusions.ALLOWED`**：`StructureExclusionMixin` 会压制
不在白名单里的每一个结构，漏登记的症状是该结构在晨昏线维度里一次都不生成。
不读地表高度图。y<0 那一段里，`noise_settings/chrono.json` 把洞穴项用两条 `y_clamped_gradient` 塑形
（`-4..4` 之间从 10 压到 0，`-64..-52` 之间从 0 抬到 1），所以那一段以成片的空腔与浮岛为主，
房子多半悬在空处，最多背后贴着浮岛。世界生成阶段拿不到方块数据，查不到洞穴地板；
地基往下接柱子只在 `afterPlace` 里扫地形，而且只扫当前区块那一截。

规模与层数（`grid_rooms.json` 的 `columns` / `rows` / `storeys`）：
轮廓上限 `8×8` 格，层数上限 3，按权重一层最常见（6）、两层其次（3）、三层偶尔（1）。

### 破损与宝箱

- **破损**：每个实体方块按 `WEATHER_DECAY_PERMILLE`（35‰）的概率随机缺失；
  每座房子再掷一次「要不要长蜘蛛网」（`WEBBED_CHANCE` = 一半），掷中时缺失位置的约四分之一换成蜘蛛网。
  判定用「世界位置哈希 + 这一座房子的盐」，所以同一份存档里反复进出同一区块得到同一副面孔。
  带 nbt 的方块（宝箱）不参与缺失。
- 结构模板通过容器的 `LootTable` 指定战利品表。各表均直接定义物品条目。
  网格屋宝箱使用 `chests/grid_rooms`，塔木小屋宝箱使用 `chests/towerwood_rooms`。
  两种小屋宝箱均各抽取一次苍穹石和紫苏岩，数量各为 1 至 160 块，并抽取六次补给。
  网格屋额外抽取一次奖励，塔木小屋额外抽取四次试验物品。
  塔木小屋的补给池也可抽到试验物品115。
  熔炉房容器使用 `chests/towerwood_furnace`，从石料、燃料、矿产、腐肉和腐肉干中抽取四次。
  **每座房子至少一间宝箱房**：它在挑格子的第一轮就占下一格 `rect`（`pickChest`），
  原来的 3% 权重只是「额外的宝箱房还能不能再出」；一栋仍可能出多间，`large` 与 `small` 没有宝箱件。
  带机关与熔炉的那间（`room/rect/furn_06`）只是普通家具房，跟 `furn_01..05` 一起按权重抽，
  不保证每座都有，也不算「宝箱房」。
  箱子带 nbt，所以不参与破损。
- **柱子只在安全的地方接**：照原版废弃矿井的做法「先探再落笔」——一路往下探到第一个实心方块为止，
  中途遇到液体就整根不接，探到 24 格或基岩还没落地同样不接。
- **绳梯比柱子宽松**：液体算能走，撞到第一个实心方块就停。上限与柱子共用一条（24 格）：
  上限之内一路接到地面，超过上限、或者一路都没落脚点，就只铺地基那一层三行。
  这个维度地下铺满含水层，悬空房子的井口下面十有八九先是水再是石；
  照柱子那套「遇水不接」的话，绳子会停在半空。

### 改件流程

`/ddt pieces` 把件摆成一张网格：每件占一格 14，格子底下垫一层（边框红羊毛、中间玻璃），
井段件（`post/well*`）顶上再垫一格红羊毛（里面是梯子与活板门，半空里没有附着面会掉），
两个结构方块上面各一块告示牌（中文名 / 件路径 / 尺寸）。**同一组排在同一段行里，换组另起一行**。

**网格朝你面朝的方向铺**：行沿你看的方向一格一格远去，列排在右手边，起点在你脚前两格，
所以铺到哪一块由你站着朝哪看决定，不会朝背后长出去。
垫层贴着件底下面**一格**：边框红羊毛、中间玻璃。玻璃是实心的，掉下来的方块有人接住，
又能透过它看见件的底面与最底那一层；件里的洞只有一格深，跳得上来。

件本身**一律不转**：所有件的正面固定朝世界东（件的本地 east）。
结构方块的 SAVE 只按世界里的方块读（`StructureBlockEntity#saveStructure` 走 `fillFromWorld`，
不看 rotation），件转过一次，SAVE 就会把旋转烘进件文件里。
所以要正面朝你只能调站位，不能转件。

**按段分块，一段一行**，顺序固定：

| 顺序 | 段 | 组内顺序 |
|---|---|---|
| 1 | 其余件：`post/`、`air/`、根目录的 `ddt_empty` | 按路径 |
| 2 | `floor/` | 体型 `small` → `rect` → `large` → `inner_corner` |
| 3 | `ceiling/` | 同上 |
| 4 | `base/` | 同上（`inner_corner` 在最后） |
| 5 | `edge/` | 长度 `5` → `7` |
| 6 | `parapet/` | 长度 `5` → `7`，`inner_corner` 在最后 |
| 7 | `room/<体型>` | 每种体型一组，组内按 空地 → 宝箱 → 楼梯 → 掉落口 → 绳梯 → 家具 |
| 8 | `wall/` | 短边一组、长边一组，组内按路径 |

段与组内顺序都由 `sectionRank` / `kindRank` / `roleRank` 算（`GridPlacer`），
同一组只允许连续出现一段，用例 `catalogueOrdersPiecesBySection` 钉住这几条。

三种用法：

| 命令 | 摆什么 |
|---|---|
| `/ddt pieces` | 整个命名空间的全部件（含测试模板 `ddt_empty`） |
| `/ddt pieces <结构>` | 这个结构家族的那一套件，按分类分块 |
| `/ddt pieces <结构> <目录>` | 只摆一个分类，例如 `/ddt pieces grid_rooms room` |

`<结构>` 只接受 `dawnduskterminal:grid` 类型的结构（`grid_rooms`、`grid_rooms_upper`、
`towerwood_rooms`、`towerwood_rooms_upper`），
因为件是代码按目录取名的；jigsaw 结构要从模板池递归推导件，这里不做。
`<目录>` 取 `GridStructure.PIECE_DIRS` 那 9 个名字，补全里有。
摆位的行/列只是坐标计算（`GridPlacer.layout`），不碰世界，所以有两条用例直接问它。

**每件两个结构方块，躺在件对角线两端、各出格一格（y 也一样）**：

| 位置 | 模式 | 用途 |
|---|---|---|
| `min - (1,1,1)` | SAVE | 名字就是件的 id，原点与尺寸都按件的包围盒填好，点 SAVE 直接写对 |
| `max + (1,1,1)` | CORNER | 同一对角的另一端，点 DETECT 时复核盒子 |

两个结构方块**上面各立一块告示牌**（中文名 / 件路径 / 尺寸），朝向跟摆命令的人一致：
用原版「玩家自己放牌子」的换算（`RotationSegment`，四向即 0/4/8/12），所以你站在原点这边看，
每块牌子都正对着你。

两个方块都在件的外面，不会被存进件里；结构方块里的原点与角点都是**相对自己**的坐标。
点 SAVE 写到 `run/<端>/generated/dawnduskterminal/structures/<路径>.nbt`，
拷回 `src/main/resources/data/dawnduskterminal/structure/<家族>/` 即可。件的原点由结构方块的范围保持；
改动超出包围盒时先改大结构方块的范围。

`GridFrame` 的不变量由 `src/test/java/.../GridFrameTest` 检查，跑 `./gradlew frameCheck`，
已挂进 `check`，因此 `./gradlew build` 会一并跑。检查项：边长只取 5 或 7、格子不重叠、
相邻两侧边长相等、`large` 不贴轮廓、内角件落在 7×7 格上、同种子可复现。
`./gradlew frameCheck -PframeShow` 会把前几个种子的平面图打出来。

### 温度缓存
`PaletteBiomeSource` 按线程缓存十六个已偏移的温度值，键为 `(quartX, quartZ)`。
原因是晨昏线维度的温度与 y 无关，`noise_settings/chrono.json` 的 `y_scale` 与 `shift_y` 都是 0。

原版 `LevelChunkSection#fillBiomesFromNoise` 的循环顺序是 x 在外层、y 在中层、z 在内层。
十六个槽位可以同时容纳一个区块的全部水平群系采样位置。
当采样器或晨昏线变化时，整个缓存表失效。
因此不会跨区块混用数值，也不会持有旧 `NoiseChunk` 的函数图。

同一处查询按持有者身份直映射到调色板副本，不再逐次展开 `Holder#unwrapKey` 并拼出资源位置。

### 二维噪声的缓存
`y_scale` 为 0 的噪声与 y 无关，包一层 `minecraft:flat_cache` 后由 `NoiseChunk` 按区块列缓存，
每个区块只算 5×5 个角点。
`overworld/jagged`（十六个振幅）与群系源的 `vegetation` 各自属于这一类。
前者在 `sloped_cheese` 的 `interpolated` 子树内按角点求值，未缓存时每个区块约一千次，
折算下来是密度图里最贵的一项二维噪声。
后者由 `Climate.Sampler` 每次群系查询都会取用，未缓存时每个区块一千五百余次。

温度不在此列：群系源已按列缓存偏移后的温度，再套 `flat_cache` 只会多算一遍。

## 高度

地形高度范围为 -64 到 320。

地表使用移植的原版密度函数，普通大洞穴包含原版石柱。
地下岛采用独立的基础密度，插值之后再用三维噪声切分岩层。
高度偏移同时作用于岛体和切层密度，使岩体接近基岩时增加，接近底部时减少。
最低一层初始填充为空气，加载后流体也不会向该层蔓延。
地下湿度使用水平噪声决定含水带的位置与厚度。
湿度降低时，含水带向中部逐渐收窄，使水体倾向于沿水平方向展开。
含水带内仍由原版含水层判定是否填充及填充何种流体。
区块生成时按列缓存含水带的高度范围。

地表规则将零高度附近的原始岩块替换为基岩。
洞穴雕刻器避开隔层与维度底层。

底层岩浆层是 y=0 到 y=9：这一带除实心块以外的位置全部填热情的暮光。
y=0 仍是隔层，所以流体实际出现在 y=1 到 y=9 的空腔里；野生空置域在判定最前面，保持净空。
流体由 `ChronoAquifer` 直接给出，不经过原版含水层，因此不排 postprocessing，生成时不产生流动 tick。
雕刻器在这一带挖出的洞道同样落成流体，与原版岩浆面以下一致。
野生空置域以圆形为基础，通过连续噪声移动边界，生成方块时逐格判定净空。
净空判定（`wall < 0`）决定哪一格是空气；群系判定只认洞壁附近：壁内 24 格、壁外 8 格之内才算 `wild_void`，
再往里的洞腔交给普通气候群系。
壁壳的厚度写在 `WildVoidDensity` 的 `BIOME_SHELL`，与净空判据共用同一套壁面函数，因此群系边界始终贴着可见的洞壁。
洞壁附近的岩肩与凹槽使用地表共享的 `base_3d_noise`。
候选位置的数量和位置由种子决定，洞体相交时保留所有候选并合并其净空。
洞壁仅在局部形成沿水平方向延伸、垂直较薄的岩肩。

候选体按必要上界筛选：洞壁位移把水平位移分别平移 0.12h 与 0.20h，`h` 为超出四格的高度，
越过该上界的位置必然落在洞壁外圈之外，此时壁面函数只会返回外圈值，跳过与否结果相同。
这条上界恒小于原基准半径，因此不会放进原本被排除的候选体。

### 空岛判据与云层

`sky_island_density` 使用原有三维噪声和高度渐变形成岛体。

格点的空岛密度为正且大于 `overworld/base_3d_noise` 时，将其识别为空岛。
两个 JSON 使用 `dawnduskterminal:sky_island_marker`，以便从种子化后的函数树中识别。
晨昏线在 `RandomState` 构造时保存函数对，后续云层装饰复用这两个函数。
云层装饰从当前服务端世界的 `RandomState` 获取判据，不会沿用其他种子的函数。
抓不到任一标记时，该实例的判据一律返回 false，不影响其他生成状态。

`SkyIslandClouds` 在 `FEATURES` 末尾给每个空岛列挂云，即 `ChunkGenerator.applyBiomeDecoration` 的 `TAIL`。
范围是岛底下 1 到 9 格、横向 ±4 格，
逐格算「距离衰减 + 三维噪声」，超过门槛就放 `twilightforest:wispy_cloud`。
它不看这一列在岛上的位置：边缘、平直与向下鼓出来的一律同一条判据。
形状完全由世界坐标上的噪声决定，相邻区块各算各的也不会错位。
厚度达到 3 的岛列另有概率把最底一层换成云，保证岛体至少留两格。

列顶读取的是 `WORLD_SURFACE_WG` 高度图。
这套高度图在 `CARVERS` 之后不再被 `ProtoChunk.setBlockState` 更新，因此停留在纯地形的高度上，树叶与草不会把列顶撑高；
若换成 `WORLD_SURFACE`，则会把树计算在内。

该处理不看群系，只看判据：晨昏线维度中任何群系的空岛都走同一条路径。

### 竖直遮挡下的各层地表

高度图只给一列最上面那一层。空岛带里一层压着一层：上片压着下片，下片又被地面压住，
岛自身的下沿也被上沿压住。被压住的层因此收不到候选点，整片光秃。
本维度 152 个放置特征里有 90 个按高度图落点，这 90 个的放置链最后一步都是 `minecraft:biome`，
而该过滤器要求落点那一格所属群系确实铺这条特征，所以哪怕把候选点挪到被压住的层上也会被丢弃。

`mixin/HeightmapPlacementMixin` 把 `HeightmapPlacement#getPositions` 交出来的那一个位置
换成一串位置：顶端原样保留，其下每走出的一层各交一个。不写数据、不新增放置类型，
原方法的其余部分一概不动。这样 `floatrees` 一类直接引用暮色森林 `placed_feature` 的群系也一并覆盖，
而那些文件我们改不了，重跑 `tools/port_overworld_worldgen.py` 也会把手调过的数值写回原版。

语义与 `minecraft:count_on_every_layer` 一致：计数按层算，每层各得一份，
而不是把顶端那一份摊给各层。区别只有两点：这里按高度图的判据取层，且只走空岛带里的浮空体。

逐层的判据在 `world/UnderIslandSurface`，按代价从低到高排列，任一条不成立该层就不出：

| 闸门 | 该层不出的条件 |
|---|---|
| 列顶 | 低于 `ISLAND_MIN_TOP_Y`（140） |
| 维度 | 噪声设置的 `default_fluid` 不是 `portal_fluid` |
| 空腔 | 上一层的浮空体下方没有一段 `MIN_GAP`（4 格）以上的连续空气 |
| 地表 | 下方没有地面，或者落点泡在流体里 |
| 归属 | 该层所属群系并不铺这条特征 |

空腔的找法是把上一层以下整段跳过：先找浮空体下方第一段长度达到 `MIN_GAP` 的连续空气，
再按同一种高度图的判据往下取第一个命中的方块，其上第一格才是下一层的落点。

主地形内部的洞底不算一层：往下走的每一步都要求那段空腔整体在 `BODY_FLOOR_Y`（128）以上，
因此走出地面这一层就终止，洞穴与空置域都翻不进来。
山体同样不受影响：实心列走不到空气，`findGround` 返回 `NONE`。
`SkyIslandClouds` 的空岛带两项常量由本类共用，改一处两处一起动。
`gametest/UnderIslandSurfaceTests` 用合成方块列钉住上述每条闸门与叠层顺序，不铺区块。

## 已知问题

`data/dawnduskterminal/tags/worldgen/biome/` 下的旧标签只保留 `palette_biomes` 一项。

### 引用指向哪个注册表

`random_selector` 的两个位置看起来相似，但指向的注册表不同：

| 形态 | 指向 |
|---|---|
| `{"feature": "X", "placement": [...]}` 里的 `X` | `configured_feature` |
| 裸字符串 `"default": "X"` 或不在内联对象里的 `"feature": "X"` | `placed_feature` |

移植脚本只改动了「群系 → 放置特征」与「放置特征 → 配置特征」两层，`configured_feature` 内部的引用未被改动。

后果不是报错，而是静默出现。
模组副本把树下的土换成了 `dawnduskterminal:rosy_dirt`，原版那一份则不会替换，
所以同一片林子里一半的树长在霞土上，另一半长在原版泥土上。

该问题已经补齐，具体有两项：

- 内联对象中指向原版的配置特征引用已改为模组副本。
- 裸字符串所指向的原版放置特征在模组中补上了对应的 `placed_feature` 副本，再把引用指向该副本。
  这类特征有 11 个，例如 `birch_bees_0002`、`oak_bees_002`、`jungle_tree`。

模组目前剩下 `swamp_oak` 一个 `configured_feature` 副本没有任何引用者。

`birch_tall` 也应当计入，但它有一份属于自己的 `placed_feature` 引用着。
那份 `placed_feature` 已经没有群系需要，工具的字符串匹配识别不出这种间接孤儿。

`tools/check_worldgen_refs.py --list-dead` 会打印上述判定结果。

该命令同时会打印 `swamp_oak` 与 `birch_tall` 这两个名字。

### 没人引用的放置特征

有 18 个放置特征副本没有任何群系引用：
`ore_coal_lower`、`ore_coal_upper`、`ore_copper`、`ore_copper_large`、`ore_gold`、`ore_gold_extra`、
`ore_gold_lower`、`ore_iron_middle`、`ore_iron_small`、`ore_iron_upper`、`bamboo_light`、
`dark_forest_vegetation`、`flower_flower_forest`、`flower_swamp`、`red_mushroom_swamp`、
`trees_swamp`、`forest_flowers`、`patch_grass_forest`。

这些特征位于原版主世界的群系中，而本维度的群系特征表已经整份换成暮色森林内容，脚本为 `tools/port_tf_biomes.py`。
因此煤、铜、金、铁四种矿在本维度不会生成，改由暮色森林的浆果矿与本模组自有的矿替代。

这是设计上的选择，并非 bug；
但副本本身属于移植残留，是否删除尚未确定。

## 修改地形的注意事项

改动世界生成后，建议删除 `run/<端>/world` 并重新生成。

天光会被烘焙进区块，因此改动天光后，旧存档需要重新计算。

`AquiferTests` 与 `WorldgenTests` 会对调色板与流体作出断言，改动之前应先查看相关测试。



