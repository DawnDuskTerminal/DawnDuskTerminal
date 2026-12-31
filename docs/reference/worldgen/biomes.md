# 群系选择与占位对照

[返回世界生成与群系](README.md)

## 调色板群系源

`PaletteBiomeSource` 注册为 `dawnduskterminal:palette`。
维度配置引用原版主世界气候预设与模组群系标签。
群系源读取温度、湿度、大陆性、侵蚀、深度与怪异度，再调用原版最近匹配算法。
其中温度由晨昏线法向距离与二维噪声合成，其他五项沿用维度采样器。
原版匹配结果按同名路径替换为模组群系。
例如 `minecraft:plains` 映射为 `dawnduskterminal:plains`。

气候深度低于 −1.6 时优先使用天门群系，维度顶端那一格因此恒为天门。
区块生成阶段使用的动物生成表见 [区块生成用哪一份表](spawning.md#区块生成用哪一份表)。
其余位置根据分带温度在原版表和对应的极温表中选择。
带界与河海的规则见「温度映射与极温气候表」。

群系副本通过特征表铺设本模组的方块。
地形方块则由噪声设置中的地表规则决定。
暮色森林占位副本的内容来源见 [群系占位对照](#群系占位对照)。

### 蓝沙沙漠在极夜

`dawnduskterminal:blue_desert` 是自建群系，地表为蓝色的 `road_sand`。
气温按雪地设定：`temperature` 为 `-1.2`，`has_precipitation` 为 `true`；
该群系的特征表中没有仙人掌、枯灌木与沙漠水井（原版沙漠的特征表中带有这三项），只保留绿洲的甘蔗与南瓜。

蓝沙沙漠使用冷端的雪原气候原型，具体分布由大陆性、侵蚀等参数共同确定。
`ChronoFreezeFeature` 通过 `#dawnduskterminal:no_surface_frost` 在蓝沙和极带标记地表跳过霜片生成。
水面冻结仍按群系条件判定。

## 温度映射与极温气候表

设到晨昏线的有符号法向距离为 d，朝昼侧为正。
基础温度为 `T = d / 3500 + 0.15 × N(x / 1280, z / 1280)`，全域使用同一公式，结果不钳制。
N 是单层二维 Simplex 噪声，由世界种子和 `dawnduskterminal:temperature_detail` 派生。
噪声坐标以方块为单位，1280 是采样尺度，飞地的实际大小随位置变化。
该噪声替代原版温度噪声，同时影响普通群系的选格与两侧极带的分界。
分带温度为 `B = T + 0.18 × clamp(怪异度, −1, 1)`。
群系源复用已采样的怪异度，边界在百格尺度上起伏，两侧均可出现飞地。

量化后的 B 在 [−1, 1] 内时使用原版表。
群系源先取 `p = clamp(T, −1, 1)`，再以 `0.35 × p + 0.65 × p³` 作为普通表的匹配温度。
三次映射扩大了晨昏线附近的温区，不参与极带判定，也不改变太阳高度。
B 高于 1 时使用高温表，低于 −1 时使用低温表。
极温表内的各格共用同一温区，匹配时分别取 1 和 −1。
怪异度仍参与原有的选格，分带所加的扰动不传入普通表。

无扰动时，两侧极带的分界距晨昏线均为 3500 格。
最近极带陆地的距离中位数目标为 2625 格，实际距离随种子和考察范围变化。
`PolarBandSurveyTests` 沿晨昏线向两端各取 8192 格，以 32 格为步长向两侧搜索。
测试只统计每侧的 16 种极带陆地，分别比较 32 个种子的最近距离中位数。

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


## 群系占位对照

### 约定：占位不改注册名

群系副本的 ID 始终等于它所顶替的原版群系。
若需了解某一格原本是什么群系，查看 ID 即可得知；
玩家看到的名字由语言文件决定，待定稿之后再统一修改。

因此移植暮色森林群系时，实际做法是在 `birch_forest.json` 中装入 `firefly_forest` 的内容，
而不是新建 `firefly_forest.json`。
只有完全没有同名原版格子的自建群系才使用新 ID：
`floatrees`、`white_land`、`blue_desert` 与极昼／极夜系列。

### 选格

普通温区使用原版主世界气候表，选格后按同名路径映射到模组群系。
普通沙漠沿用原版炎热档的匹配温度下限 0.55。
分带温度高于 1 或低于 −1 时，群系源使用相应的极温表。
极温表只继承水面、河流、洞穴与蘑菇岛，海岸带保留极带石岸与雪滩；
内陆地表由 `PolarBandLayout` 的 16 格铺满，每侧一套。

| 分带温度 | 内容 |
|---|---|
| 高于 1 | 极昼 16 格（含白地） |
| 高于 1 | 继承：`warm_ocean`、`river`、`mushroom_fields`、三类洞穴 |
| 高于 1 | 海岸带：`polar_dawn_stony_shore` |
| 低于 −1 | 极夜 16 格（含蓝沙沙漠） |
| 低于 −1 | 继承：`frozen_ocean`、`deep_frozen_ocean`、`frozen_river`、`mushroom_fields`、三类洞穴 |
| 低于 −1 | 海岸带：`polar_dusk_snowy_beach`、`polar_dusk_stony_shore` |

详见 [温度映射与极温气候表](#温度映射与极温气候表)。

### 装了暮色森林内容的副本

这些副本的来源脚本是 `tools/port_tf_biomes.py`。
该脚本保留副本的 `carvers`，将原版放置特征和暮色灯柱指向本模组的移植版本。
其余暮色森林放置特征直接引用原定义。

| 原版 ID | 装的暮色群系 | 原占位名称 | 当前显示名 |
|---|---|---|---|
| `dark_forest` | `dark_forest_center` | 黑森林 | 黑森林腹地 |
| `birch_forest` | `firefly_forest` | 萤火虫森林 | 萤火虫森林 |
| `flower_forest` | `dense_forest` | 繁花森林 | 繁密暮色森林 |
| `jungle` | `enchanted_forest` | 丛林 | 魔法森林 |
| `swamp` | `fire_swamp` | 沼泽 | 火焰沼泽 |
| `plains` | `clearing` | 平原 | 暮光平原 |
| `savanna` | `oak_savannah` | 热带草原 | 橡木热带草原 |
| `snowy_plains` | `glacier` | 雪原 | 暮色冰川 |
| `windswept_hills` | `highlands` | 风袭丘陵 | 荆棘高地 |
| `forest` | `twilightforest:forest` | 森林 | 暮色森林 |

表格最后一行的 `forest` 不在该脚本的对照表之内，是手工移植的结果。
这十个群系采用设定稿中的名称，注册 ID 保持不变。
构建时，`biomeLangCheck` 会核对中英文群系名称与群系定义，拒绝缺失、多余、重复或空白的名称键。

### 建筑类地物

群系的 `features` 决定水井、德鲁伊小屋、地基遗迹、地牢等地物的生成途径。
结构的放行范围不影响这些地物。
晨昏线不生成原版沙漠水井、含煤化石和含钻石化石，暮色森林的两种水井仍按原有规则生成。
原始松木针叶林、原始云杉针叶林与风袭丘陵的 `forest_rock` 改用暮光石。

萤火虫森林、红草树林和天门使用本模组的 `lamppost_placer`。
灯柱沿用暮色森林的区块筛选概率 1/2、高度图、结构避让及群系检查。
灯柱可立在霞草、白地草方块和原版草方块上，柱身为一至四格苍穹木栅栏。
柱顶以 90% 的概率选择萤火虫罐，以 10% 的概率选择蝉罐。
树冠下的悬挂虫罐仍由树木装饰器放置。

### 已换内容但未安装暮色群系

| 原版 ID | 内容 | 显示名 |
|---|---|---|
| `old_growth_birch_forest` | 萤火虫森林那份移植再染红 | 红草树林 |

染色方式是把 `grass_color` 与 `foliage_color` 取红色，并把 `temperature` 提到 0.8。

### 自建群系

这些群系没有同名的原版格子，只能使用新 ID。

| 模组 ID | 显示名 | 位置 | 说明 |
|---|---|---|---|
| `floatrees` | 天门 | 全维度 | 不经过替换表，采样深度低于 -1.6 时直接返回，早于 delegate |
| `white_land` | 白地 | 高温，热端最平坦的原型（沙漠） | 白地草方块，恶魂支线 T2 |
| `blue_desert` | 蓝色沙漠 | 低温，冷端最平坦的原型（雪原） | `road_sand`，无霜片，有仙灵石竹与月木 |

白地的 `temperature` 为 2.0，蓝沙沙漠为 −1.2。
白地与白地树林在降雨时使用恶魂之泪雨图。
每个执行区块刻的区块每刻有 1/1024 的概率随机选择一列尝试落泪。
每名非旁观玩家每半秒额外获得一次尝试，横纵坐标各偏移至多 6 格。
泪滴在地表或屋顶上方 32 至 56 格生成。
仅在正在进行实体刻的白地地表上空生成泪滴，泪滴受屋顶遮挡。
白地的史莱姆区块可自然生成恶魂史莱姆（Ghaslime），每次尝试额外进行一次 1/12 的概率判定。
自然生成的个体为大型或中型，生命值分别为 48 点和 12 点。
中型个体分裂后生成独立的恶魂幼体（`ghaslime_hatchling`），生命值为 3 点。
幼体沿用原版恶魂的飞行、转向和摔落判定。
仅小型个体死亡时掉落一枚砷铅铁球。
各体型均会避让流体，落地时产生高塔恶魂皮方块粒子。
各体型均可发射砷铅铁火球，允许生物破坏地形时，爆炸会在附近留下砷铅铁火焰。
极夜侧留在 −1 以下，是极寒缺氧判据的取值来源；该字段只影响降水类型与冻结积雪，不参与选点。

极昼平原（`polar_dawn`）与极夜平原（`polar_dusk`）是被拆分的对象，已删除，见下一节。

#### 极昼 / 极夜系列（工作名）

极昼 16 张、极夜 16 张，另加海岸带 3 张（`polar_dawn_coast_shore`、`polar_dusk_coast_beach`、
`polar_dusk_coast_shore`），合计 35 张自建极带群系。
内陆 16 格的 ID 后缀直接写出二分情况，四段依次是大陆性、湿度、侵蚀、|怪异度| 落在切点的哪一侧：

| 段 | 取值 | 含义 |
|---|---|---|
| 大陆性 | `near` / `far` | 近海（≤ 切点）/ 内陆（> 切点） |
| 湿度 | `dry` / `wet` | 干燥 / 湿润 |
| 侵蚀 | `low` / `high` | 侵蚀值低 / 高 |
| \|怪异度\| | `valley` / `ridge` | 谷地（≤ 切点）/ 山脊（> 切点） |

例如白地（`white_land`）是"内陆、干燥、高侵蚀、谷地"那一格，
`polar_dusk_near_wet_low_ridge` 是"近海、湿润、低侵蚀、山脊"那一格。
16 格按这四条轴各自二分切开，切点见 `PolarBandLayout`；
新增群系复用 `tools/templates/` 的昼夜内容模板，气候格子由布局给出。
混凝土粉末标记的深度由 `stone_depth` 限制。
标记地表通过 `#dawnduskterminal:no_surface_frost` 排除霜片覆盖。
`tools/generate_polar_biomes.py --check` 校验生成配置。

| 格号 | 极昼群系 ID | 极夜群系 ID | 地表方块（昼 / 夜） |
|---|---|---|---|
| 0 | `polar_dawn_near_dry_low_valley` | `polar_dusk_near_dry_low_valley` | 红 / 白 |
| 1 | `polar_dawn_near_dry_low_ridge` | `polar_dusk_near_dry_low_ridge` | 橙 / 浅灰 |
| 2 | `polar_dawn_near_dry_high_valley` | `polar_dusk_near_dry_high_valley` | 绿 / 淡蓝 |
| 3 | `polar_dawn_near_dry_high_ridge` | `polar_dusk_near_dry_high_ridge` | 黄 / 青 |
| 4 | `polar_dawn_near_wet_low_valley` | `polar_dusk_near_wet_low_valley` | 棕 / 蓝 |
| 5 | `polar_dawn_near_wet_low_ridge` | `polar_dusk_near_wet_low_ridge` | 白 / 紫 |
| 6 | `polar_dawn_near_wet_high_valley` | `polar_dusk_near_wet_high_valley` | 品红 / 洋红 |
| 7 | `polar_dawn_near_wet_high_ridge` | `polar_dusk_near_wet_high_ridge` | 淡蓝 / 粉 |
| 8 | `polar_dawn_far_dry_low_valley` | `blue_desert` | 黄绿 / `road_sand`（原样） |
| 9 | `polar_dawn_far_dry_low_ridge` | `polar_dusk_far_dry_low_ridge` | 粉 / 黑 |
| 10 | `white_land` | `polar_dusk_far_dry_high_valley` | 白地草方块 / 绿 |
| 11 | `polar_dawn_far_dry_high_ridge` | `polar_dusk_far_dry_high_ridge` | 白地树林 / 橙 |
| 12 | `polar_dawn_far_wet_low_valley` | `polar_dusk_far_wet_low_valley` | 青 / 黄 |
| 13 | `polar_dawn_far_wet_low_ridge` | `polar_dusk_far_wet_low_ridge` | 紫 / 红 |
| 14 | `polar_dawn_far_wet_high_valley` | `polar_dusk_far_wet_high_valley` | 蓝 / 棕 |
| 15 | `polar_dawn_far_wet_high_ridge` | `polar_dusk_far_wet_high_ridge` | 黑 / 灰 |

格号同样是四位二进制，依次对应四段是否"大于切点"。
白地落极昼第 10 格、蓝沙沙漠落极夜第 8 格，都是"内陆、干燥、高侵蚀、谷地"那一格。
混凝土粉末只有 16 色，同一侧会出现重色；群系身份以 ID 为准，标注只作调试用。

格子的分布与丰度见 `PolarBandLayout` 与 `WorldgenTests#polarBandCellsAreEvenlySpread`。
音乐风格按 `polar_dawn_` / `polar_dusk_` 前缀落档，不逐条列举，改名不会失配。

上述自建群系由仓库直接维护。
重新运行世界生成移植脚本后，应保留极温群系的调色板标签和维度现有地表规则。

### 换皮

其余副本沿用同名原版群系的内容，并更换地表方块与矿石特征。

- 沙漠 `desert`
- 恶地族 `badlands` `eroded_badlands` `wooded_badlands`
- 雪地族 `snowy_beach` `snowy_slopes` `snowy_taiga` `ice_spikes` `frozen_peaks` `jagged_peaks` `grove`
- 海洋族：`ocean`、`deep_ocean`、`cold_ocean`、`deep_cold_ocean`、`lukewarm_ocean`、
  `deep_lukewarm_ocean`、`frozen_ocean`、`deep_frozen_ocean`、`warm_ocean`
- 河流与岸 `river` `frozen_river` `beach` `stony_shore`
- 其余：`sunflower_plains`、`meadow`、`cherry_grove`、`mushroom_fields`、`stony_peaks`、
  `windswept_forest`、`windswept_gravelly_hills`、`windswept_savanna`、`bamboo_jungle`、`sparse_jungle`、
  `mangrove_swamp`、`taiga`、`old_growth_pine_taiga`、`old_growth_spruce_taiga`、`savanna_plateau`、
  `deep_dark`、`dripstone_caves`、`lush_caves`

蓝沙沙漠保留独立群系 ID，并沿用低温沙漠模板。
其生态配置移除了仙人掌、枯灌木与沙漠水井。

石岸 `stony_shore` 的地表规则沿用原版形态，只把砾石斑块换成橙大理石 `orange_marble`。
详见 [石岸的砾石](terrain.md#石岸的砾石)。

`sunflower_plains` 的 `dawnduskterminal:patch_sunflower` 已改为指向本模组的 `dawnduskterminal:sunflower`，
不再生成原版向日葵。
详见 [向日葵与月葵](plants.md#向日葵与月葵)。

### 预留的群系名称

以下名称仅保留在设计文档中，尚无对应的群系定义或翻译键。

- `day`：昼区平原。
- `normal`：晨昏平原。
- `night`：夜区平原。
- `refusal_ocean`：拒绝之海。
- `dawn_zone`：晨区。
- `dusk_zone`：昏区。
- `solidcanopy_ocean`：凝固苍穹的海洋。
- `earth_light`：地光。
- `sky_island`：空岛。

极昼／极夜系列的各张群系同样在语言文件里设了键，属于自建群系，见前文的自建群系表。

### 附录：原版方块到模组方块

以下为地表调色板的命名对照，所列方块均定义在 `ModTerrainBlocks` 中：

| 原版 | 模组 | id |
|---|---|---|
| 草方块 | 霞草 | `rosy_grass` |
| 泥土 | 霞土 | `rosy_dirt` |
| 石头 | 苍穹石 | `canopy_stone` |
| 花岗岩 | 赭石 | `ochre_block` |
| 闪长岩 | 绿片岩 | `greenschist` |
| 安山岩 | 榴辉岩 | `eclogite` |
| 深板岩 | 紫苏岩 | `charnockite` |
| 凝灰岩 | 暮光石 | `twilight_stone` |
| 沙子 | 路之沙 | `road_sand` |
| 红沙 | 不醒沙 | `unconscious_sand` |
| 砂岩 | 粉砂岩 | `siltstone` |
| 水 | 不稳定液体 | `portal_fluid` |
| 岩浆 | 热情的暮光 | `enthu_fluid` |
| 冰 | 凝固的苍穹 | `frozen_canopy` |
| 雪 | 苍穹霜 | `canopy_frost` |

苍穹霜片（`canopy_frost`，最多 8 层的雪层）的掉落：

| 手里的工具 | 掉落 |
|---|---|
| 精准采集 | 自身，几层掉几个 |
| 铲子（没有精准采集） | 苍穹霜球 `canopy_frost_ball`，几层掉几个 |
| 其它（含空手、爆炸、活塞等非玩家来源） | 什么都不掉 |

改这张表之前它没有任何工具条件，于是被非玩家来源破坏时也会掉出霜层本身。
