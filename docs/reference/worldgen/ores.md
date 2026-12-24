# 矿石与矿脉

[返回世界生成与群系](README.md)

## 易矿

易矿（`dawnduskterminal:transfore_ore`，方块在 `ChronoOreRegistry`）是本模组自己的矿，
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

**它们不进创造模式物品栏**：创造栏的条目由 `CreativeTabRegistry` 逐个点名，这十二块只作为世界生成的产物存在，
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
