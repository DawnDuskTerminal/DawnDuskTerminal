# 群系刷怪与落点

[返回世界生成与群系](README.md)

## 刷怪

原版生物只保留蝙蝠。
其余 `minecraft:*` 的刷怪条目已从全部群系文件里删除，这一步由 `tools/port_tf_spawns.py` 完成。

暮色森林的自然生成按上一节的对应关系并入，脚本用的是同一张表：

| 模组群系 | 并入的暮色森林群系 |
|---|---|
| `forest` | `forest` |
| `birch_forest` | `firefly_forest` |
| `flower_forest` | `dense_forest` |
| `jungle` | `enchanted_forest` |
| `plains` | `clearing` |
| `savanna` | `oak_savannah` |
| `windswept_hills` | `highlands` |
| `dark_forest` | `dark_forest_center` |
| `swamp` | `swamp` 与 `fire_swamp` |
| `snowy_plains` | `glacier` 与 `snowy_forest` |

沼泽与冰川在项目里只有中心群系，因此中心与外围的刷怪表一并并入。
沼泽沿用外围的僵尸，冰川沿用外围的冬狼与雪怪。
沼泽与红树林沼泽均使用本模组的蚊子，生成权重为 10。
原版敌对生物刷怪器选中蚊子时会尝试生成四只，实际数量取决于名额与附近的有效落点。
蚊子仅在地表自然生成，落点包括树叶下的岸地、泥地和传送门流体的液面。
传送门流体露面时发出 15 级方块光，因此蚊子的自然生成不受亮度限制。
地下洞穴、树冠和液体内部均不能作为落点。

表里那些暮色森林的动物表自带 `minecraft:chicken` 与 `minecraft:wolf`，并入它们的群系会连这两条一起拿到。
未配置共享表或专属生物的群系只保留蝙蝠，`deep_dark` 与 `wild_void` 的刷怪表为空。

### 共享表

两份表铺给不在映射表里的同类群系，属于共享表，不是映射：

| 表 | 来源 | 铺给 |
|---|---|---|
| 通用动物表 | 暮色森林 `forest` 那一份 | `taiga`、`old_growth_pine_taiga`、`old_growth_spruce_taiga`、`meadow`、`sunflower_plains`、`savanna_plateau`、`windswept_savanna`、`windswept_forest`、`sparse_jungle`、`bamboo_jungle` |
| 雪地一族 | `glacier` 与 `snowy_forest` 两份合起来 | `frozen_peaks`、`jagged_peaks` |

雪地一族只给温度 −0.7 的两个群系。
这两张不是数据里最冷的一档：极夜系列与 `blue_desert` 是 −1.2，但它们是自建群系，刷怪表另有安排。
其余雪地群系不铺：`snowy_taiga` 为 −0.5、`snowy_slopes` 为 −0.3、`grove` 为 −0.2、`ice_spikes` 为 0.0、`snowy_beach` 为 0.05。
`cherry_grove` 与 `windswept_gravelly_hills` 同样不铺，保持只有蝙蝠。

### 刷得出来的前提

条目写进群系只是一半，另一半是落点判定读的方块标签：

| 标签 | 需要的方块 | 管谁 |
|---|---|---|
| `#minecraft:animals_spawnable_on` | `rosy_grass` | 暮色森林的动物与鸡等原版动物 |
| 狐狸、狼、兔、鹦鹉和青蛙各自的 `*_spawnable_on` 标签 | `rosy_grass` | 对应动物的落点判定 |
| `#twilightforest:penguins_spawnable_on` | `#minecraft:ice` 中的 `frozen_canopy` | 企鹅 |

`rosy_grass` 由 `data/minecraft/tags/block/animals_spawnable_on.json` 追加，
`frozen_canopy` 已在 `data/minecraft/tags/block/ice.json` 里。
缺任何一条，条目写对了也是一只不刷，`ChronoSpawnTests` 把这两条钉在测试里。

### 区块生成用哪一份表

群系表管的是运行时自然刷怪。
区块刚生成时落下的那一包动物走另一条路径，用哪一份表由 `NoiseBasedChunkGenerator#spawnOriginalMobs` 决定。

原版在那一处问的是世界顶端那一格的群系（`getMaxBuildHeight() - 1`，本维度为 319），
依据是主世界顶端与地表同群系。
本维度不成立：顶端各列的采样深度都低于 −1.6，群系源直接返回 `floatrees`。
若照抄原版，河海、海岸与其余空表群系的区块在生成阶段会拿到天门那份动物表，
于是鹿、羊、兔落在河海群系的霞草地上。

落点判定只读方块标签与亮度，不复核落点那一格的群系，因此这一条从群系文件上看不出来。
`mixin/ChunkSpawnBiomeMixin` 把取样点改成该区块中心列的地表群系（`world/ChunkSpawnBiome`），其余照原版。
`gametest/ChunkSpawnBiomeTests` 钉住「顶端是天门、地表不是」这一对条件与取样点的换算。

### 沙人

沙人仅在蓝色沙漠（`blue_desert`）地表的路之沙上自然生成，权重为 10，每组 1 至 2 只。
沙人脚部的高度须与该列的 `MOTION_BLOCKING_NO_LEAVES` 高度图一致，洞穴内的路之沙因此被排除。
自然生成沿用敌对生物的亮度、难度及名额规则。
落点谓词已按晨昏线坐标判定亮度，最终位置检查跳过使用全维度压暗量的寻路评分。
另由 `LocalSpawnLimit` 将每名玩家刷怪区内的沙人数量限制为 8 只。
刷怪蛋与召唤命令不受自然生成名额限制。

### 虚像

`virtual_image` 铺满河海类群系，含全部温度档：
`river`、`frozen_river`、`ocean`、`deep_ocean`、`warm_ocean`、`lukewarm_ocean`、
`deep_lukewarm_ocean`、`cold_ocean`、`deep_cold_ocean`、`frozen_ocean`、`deep_frozen_ocean`。

它的落点判定比别的敌对生物多一条：脚下必须是 `rosy_grass`。
群系表只能表达「哪个群系、多少权重」，方块条件写在
`VirtualImageEntity#checkVirtualImageSpawnRules` 里。
低温的河海群系地表同样由霞草与霞土铺成，因此它们也在列表之内；
落点判定不读亮度，这只生物白天与夜里都刷。

群系那一条另有一道路由否决：实体最终所在那一格的群系若没在 `monster` 表里写它，
`world/VirtualImageSpawns` 在 `PositionCheck` 上判 `FAIL`，
因此落点不会随原版那趟横向游走跑到别的群系。
每次刷怪尝试末尾的额外地表抽样已删除：那是绕开原版刷怪器直接塞一只，每个区块每 tick 都可能成功一次，
名额会在一小片地面上瞬间填满。
现在刷怪完全走原版 `NaturalSpawner`，群系权重、敌对组预算、`maxSpawnClusterSize` 与落点周围的横向游走
都由原版执行，本模组只提供落点谓词与 16 只名额（`world/LocalSpawnLimit`，按原版刷怪区统计，满额即拒绝）。
条目、落点判定、群系否决与数值由 `gametest/VirtualImageTests` 钉住。

运行时另有天气与群系的自定义规则，见 [雨天](../weather.md#露天的自然生成被压掉)。

### 黑森林腹地的双层生成

`DarkForestSpawns` 按生物脚部所在格的群系和脚下方块判定自然生成与区块生成。
在 `dawnduskterminal:dark_forest` 中，活盔甲、国王蜘蛛与巨钳甲虫只能在霞草或霞土上生成。
砷铅铁恶灵与砷铅铁恶魂守卫只能在黑树树叶或硬化黑树树叶上生成。
普通洞穴石面不满足上述任何一组的生成条件。

暮色森林的黑树使用硬化黑树树叶，该方块默认禁止生物生成。
`DarkLeavesSpawnMixin` 仅为本群系的上述两种树冠生物开放该方块。
晴天时，晨昏线上无遮挡的树冠有效天光为 9，超过恶灵的亮度抽样上限 7。
`GhastlingSpawnLightMixin` 在上述树冠落点忽略天光，仍要求方块光为 0。
守卫沿用暮色森林原有的亮度规则。
两种生物仍须通过空间检查，并受露天雨天禁刷规则约束。
自然生成按每名玩家的原版刷怪区计数。
区内位于黑森林腹地的砷铅铁恶魂守卫最多 4 只，砷铅铁恶灵最多 6 只，两类名额独立。

### 常规敌对生物的天光判定

敌对生物的落点判定还要读亮度，本维度这一项由坐标决定：

- 天光上限决定画面亮度，默认昼侧 15、晨昏线 14、夜侧 12，动物与作物读的是它；
- 刷怪判定读「天光减去压暗量」，压暗量按坐标取值，昼侧 0、晨昏线 5、夜侧 11。

两者的差别来自 `fixed_time`：它锁住的是服务端的时刻，服务端算出的压暗量晴天恒为 0，
原版判定因此读到天光本身（12 至 15），高于维度类型给出的抽样上限 7，露天地表一只敌对生物也刷不出来。
`mixin/MonsterSpawnLightMixin` 把这一步的压暗量换成按坐标取的值：昼侧照旧不刷，夜侧约三分之一以外可以刷。
天光上限不动，所以画面亮度、作物生长与动物判定都不受影响。

`ChronoSpawnTests` 的 `theNightSideIsDarkEnoughForMonsters` 钉住昼侧不刷、夜侧能刷这两条，
`theSkyLightCapStillFeedsAnimalsAndCrops` 钉住天光上限必须留在 8 以上。
