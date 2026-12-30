# 世界生成移植、补丁与排查

[返回世界生成与群系](README.md)

## 移植文件

`tools/port_overworld_worldgen.py` 从 Gradle 缓存中的反编译客户端 jar 里抽取原版的
`density_function`、`noise` 与 `noise_settings`，并在改写命名空间后写入本模组。

`density_function/` 目录包含 `overworld/` 子目录。

`noise/` 目录存放移植过来的噪声参数。
其中只有 `noise/temperature.json` 的 `firstOctave` 经过手工调整。

`multi_noise_biome_source_parameter_list/` 目录存放原版主世界与下界的多噪声参数表副本。

`configured_carver/` 目录存放洞穴与峡谷的配置。

`configured_feature/` 与 `placed_feature/` 目录存放移植过来的特征。

移植脚本把群系中的放置特征引用，以及放置特征中的配置特征引用，都改写到 `dawnduskterminal:` 命名空间。

`configured_feature` 内部嵌套的引用不在改写范围之内。
因此 `random_selector` 中 `feature` 与 `default` 两个键指向原版的部分需要手工补齐，详见「已知问题」。

## 标签

`tags/worldgen/biome/palette_biomes.json` 列出全部群系副本。

`tags/block/` 下是本模组的方块标签，供移植过的特征引用。

`data/minecraft/tags/worldgen/biome/` 把副本挂入结构生成与刷怪规则所用的标签。

`data/minecraft/tags/block/` 把模组方块加入原版的石类、土类、沙类与树叶等标签。

`data/twilightforest/tags/worldgen/biome/` 把副本挂入暮色森林结构的群系标签，目前仅有 `valid_hollow_tree_biomes`。

## 世界生成补丁

数据包无法覆盖的原版硬编码由 Mixin 接管，补丁分组见 [架构总览](../../architecture.md#mixin)。

原版 `createFluidPicker` 写死的 `y < -54` 岩浆带不再替换：
`ChronoAquifer` 在 y<0 的非含水带位置直接给空气，那一段落不成方块。
底层岩浆层由 `ChronoAquifer` 给出，详见 [高度](terrain.md#高度)。

`LavaAquiferPaletteMixin` 负责处理深部岩浆含水层。

`NoiseChunkVeinPaletteMixin` 负责处理大矿脉的花岗岩与凝灰岩，详见 [主世界矿石](ores.md#主世界矿石)。

`SkyIslandDensityMixin` 在 `RandomState` 构造时为温度路由中的 `ChronoTemperature` 绑定世界种子。
群系源再合成基础温度，详见 [温度映射与极温气候表](biomes.md#温度映射与极温气候表)。

废弃矿井不再是「在原版结构上叠 mixin」，而是原版两份类的**副本**：`structure/ChronoMineshaftStructure`
与 `structure/ChronoMineshaftPieces` 照原版逐行搬运（只改包名、注册名与下面几处刻意偏离），
`structure/ChronoMineshaftWoods` 负责四套木材。副本自己能做的事绝不叠 mixin：
原版的 `MineshaftHeightMixin`、`MineshaftChestLootMixin` 与四个木材 mixin 都已删除。

与原版相比，木材改为按地表群系选取，详见 [废弃矿井](structures.md#废弃矿井)。
其余改动包括：y 带限制在 `-64 ~ -10`、
群系名单用整张调色板（矿井不再由地下群系决定生不生）、
战利品表换成 `dawnduskterminal:chests/chrono_mineshaft`、箱车挪到铺完地板之后（概率仍按原版的 1/100）、
`wood` 记在 NBT 上、`MineShaftPiece` 的构造函数可见性放开给测试。

识别维度统一依靠噪声设置的 `default_fluid` 是否为 `portal_fluid`。

## 生成缓存

### 温度缓存
`PaletteBiomeSource` 按线程缓存十六个基础温度值，键为 `(quartX, quartZ)`。
晨昏线法向距离与二维温度噪声均只取决于水平坐标。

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
