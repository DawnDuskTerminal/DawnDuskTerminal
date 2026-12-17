# 雨天

[返回跨模块参考](README.md)

这个维度会下雨。

普通雨使用传送门流体色调的雨丝与水花。
露天的步行生物会持续受伤并寻找遮蔽，飞行型弦可以在普通雨中生成并脱离流体活动。
普通雨还会抑制露天的自然生成。

## 白地泪雨

两种白地关闭原版群系降水，由 `ChronoRain#weatherAt` 将这两个群系单独标记为泪雨区。
泪雨与其他区域共用天气周期，不触发普通雨的伤害、避雨、刷怪限制及弦的生成。
天空贴图在原版雨图中交替保留八处明显雨丝的中心，各放置一枚原尺寸的恶魂之泪。
落地水花采用白色，沿用原有四帧的透明度。

白地泪滴属于恶魂同族射弹，穿过恶魂同族并免受其范围伤害。
服务端每刻对每个参与更新的区块以 1/256 的概率随机选取一列。
每隔十刻，每名非旁观玩家还会在水平两轴各自正负六格内增加一次尝试。
选中白地地表后，泪滴射弹从地表上方 32 至 56 格处落下，生成高度受世界上限约束。

## 天气从哪来

原版天气是全服共享的：非主世界维度的天气数据由 `DerivedLevelData` 转发主世界的 `ServerLevelData`，
读的是同一份 `isRaining()`。

写入那一步由每个维度自己的 `ServerLevel#advanceWeatherCycle` 做：维度类型 `has_skylight` 为真
（`dimension_type/chrono.json` 里是 `true`）才推进 `rainLevel`，这个维度正好满足。

于是无需另做一套天气：主世界下雨，这个维度就下雨，`/weather rain` 也照样生效
（命令写的是主世界的天气，其余维度跟着读）。

雨势是渐入渐出的，`rainLevel` 每秒涨落 0.2，`Level#isRaining()` 在它超过 0.2 时才成立。

## 什么算淋雨

只有一条判据，写在 `world/ChronoRain`。

三个条件同时成立才算：维度是 `dawnduskterminal:chrono`、`Level#isRaining()` 为真、
这一格头顶是露天的、所在群系的降水类型是雨（`Biome#getPrecipitationAt`）。

**不能直接用 `Level#isRainingAt`。** 它先查 `canSeeSky`，而 `canSeeSky` 判的是「天光 ≥ 15」；
这个维度的天光被 `LightEngineSkyLightMixin` 按晨昏线压到 12~15（默认中心 14、夜侧 12），
所以露天处 `canSeeSky` 也是假——拿它当判据，雨天会永远不生效（这一条踩过，见下）。

露天改用 `MOTION_BLOCKING` 高度图：`getHeightmapPos(...).getY() <= pos.getY()` 就是「头顶没有方块」。

雪原与沙漠因此天然不算：前者下的是雪，后者没有降水。

这两种情况的判据分别叫 `ChronoRain#isOpenSky` 与 `ChronoRain#rainsAt`，
游戏测试 `ChronoRainTests#chronoRainIgnoresSkyLightCap` 真的进这个维度断言「露天处 `canSeeSky` 是假、
但淋雨判定成立」。

雪的判定单独一条 `ChronoRain#snowsAt`。原版 `Biome.Precipitation` 只有雨、雪、无降水三个取值，
按气温低于 0.15 分档，且 y 超过 80 之后气温随高度继续下降。
因此「此刻在下雨」不等于「这一列落的是雨」：本维度的天气只有雨，寒带看到的却是雪。
凡是要按雨的形态生效的规则都得先问 `rainsAt`——雨天刷出、飞行型的自由飞行、天气收场，三处都问；
`snowsAt` 只用来把「落雪」与「无降水」分开说明，两者同样不给依托。
落雪的列不可能因为抬到地表之上十几格就变成落雨，`StringSpawner` 取出生高度时依赖的正是这个方向。

## 这个维度不积雪

雪层由原版 `ServerLevel#tickPrecipitation` 写下：先问 `Biome#shouldSnow`，判据只有群系温度，与维度无关。
于是雨天过后，雪原、冰刺、积雪山坡会凭空长出一层 `minecraft:snow`，与「本维度的天气只有传送门流体的雨」冲突。

`mixin/ChronoSnowAccumulationMixin` 在那一处用 `@WrapOperation` 拦下 `Biome#shouldSnow`，
判据是 `ChronoRain#snowAccumulates`：晨昏线一律为假，别的维度原样放行。

只掐积雪这一件事。同一个方法里的「冷水冻成冰」「炼药锅接水」「扑灭火焰」都保留，
它们与雪层不是同一件事。
地形生成时由 `SnowAndFreezeFeature` 铺下的雪也不受影响：它跑在 `WorldGenRegion` 上，不经过这条判据。
已生成的雪原保持原样，只是不再继续积雪。

用 `@WrapOperation` 而不是 `@Redirect`：同一个 `Biome` 实例被别的模组也拦下时，前者可以叠加，后者直接冲突。

## 谁挨这一下

玩家一律挨。滑翔、飞行、坐船都不豁免：玩家自己会看天气，豁免玩家等于给玩家开挂。

会走地面的生物也挨，按寻路方式认 `GroundPathNavigation`。
不用 `SpawnPlacementTypes.ON_GROUND` 当判据：它登记在实体类型上，恶魂、蝙蝠、蜜蜂都是 `ON_GROUND`
出生却常年飘着。

飞行的与水生的不挨：它们本来就能自己离开雨区，而给它们写「躲雨」是另一套复杂的行为逻辑，
这一版不做，所以它们也不吃这一下。

唯一合法的豁免是稳定效果（`dawnduskterminal:stability`，也就是传送门流体的那条）：
带它的玩家与生物都免疫雨天露天伤害。

## 淋雨伤害

露天的目标每 40 tick 掉 1 点，伤害类型是 `dawnduskterminal:stability`，
也就是传送门流体的接触伤害，落地时补一声 `dawnduskterminal:portal_hurt`
（与 `PortalBlock#entityInside` 同一个声音、同一套音量音高随机）。
那个音频是单声道的，才会按 `attenuation_distance`（缺省 16 格）随距离衰减；
OpenAL 不对立体声音效进行空间化，声音不会随距离衰减，而是在超出半径时消失。
相关约定见 [传送门音效](portal.md#音效)。

这一下不产生击退：没有攻击者的伤害在 `LivingEntity#hurt` 里仍然会走那段 `knockback(0.4, 0, 0)`，
把竖直速度抬一下，所以结算完把速度原样放回去，见 `ChronoRain#hurtInRain`。

伤害仍按原版走护甲与保护减伤：僵尸自带 2 点护甲，实际会掉 0.94；想精确测「1 点」要挑没有护甲的目标。

「弦」的几个变种免疫 `stability`（`StringEntity#isInvulnerableTo`），所以站进雨里也不掉血。

## 躲雨

本模组自己会走地面的生物挂了 `modules/creature/entity/SeekRainShelterGoal`：活盔甲与高塔恶魂。

它排在受伤与攻击之前：淋着雨还要打，等于站在原地掉血。

行为在「自己露天又在下雨、并且没有稳定效果」时按切比雪夫距离一圈一圈往外找避雨点，
找到就寻路过去；头顶一有遮挡行为就自然结束，攻击与闲逛那一套接着跑。

「有顶」的判定是三条：这一格与上面一格都是空气、脚下方块有碰撞箱、并且 `ChronoRain#isOpenSky` 为假
（同样是高度图，不是 `canSeeSky`，原因见上一节）。
扫描是纯几何，不读天气，所以能在游戏测试里直接断言。

## 露天的自然生成被压掉

`world/ChronoRainSpawns` 挂在 `MobSpawnEvent.PositionCheck` 上：雨天里露天的格子直接判 `FAIL`。

只拦 `NATURAL` 一条路，刷怪蛋、`/summon`、刷怪笼不受影响。
`CHUNK_GENERATION` 也不拦：那是世界生成那一步，生成那一刻的天气与落地之后世界的状态无关，
拿当时的雨把生物压掉纯属偶然。

洞穴、树冠下与屋里照常刷：判据与淋雨伤害是同一个「露天」。
判定前先问一句 `hasChunk`：没加载就不归天气管，绝不为了判定去加载区块。

### 这一路上绝不能碰活服的高度图

世界生成时 `NaturalSpawner#spawnMobsForChunkGeneration` 传进来的是 `WorldGenRegion`，
它经 `WorldGenLevel` 也是 `ServerLevelAccessor`。
曾经这里写的是 `event.getLevel().getLevel()`：把生成期的安全视图丢掉、换成活的 `ServerLevel` 再问高度图。
生成线程因此调进 `ServerChunkCache#getChunk(..., load = true)` 反向加载区块，与同样在等区块的主线程互等，
整条区块生成管线卡死——表现为游戏失去响应、方块更新停摆、存档卡在「保存并退出」。

现在几何判据只拿调用方给的 accessor 去查（`WorldGenRegion` 的区块缓存不加载任何东西），
天气与维度另从 `accessor.getLevel()` 读（那只是取维度，不碰区块）。
`ChronoRain#isOpenSky` 与 `#rainsAt` 的参数因此是 `LevelReader` 而不是 `Level`，就是为了让这条约束在类型上看得见。

`ThreadWatchdogTests` 之外，死锁回归由 `ChronoRainTests#worldgenSpawnsIgnoreWeather` 钉住：
`CHUNK_GENERATION` 一律不压制。

## 飞行型在雨里刷出

`StringSpawner` 每 5 秒一轮，雨天再加一趟：在玩家周围 12 到 44 格任意一列的地表之上 6 到 16 格，
必须连着 `ChronoRain#isExposed` 判定（露天、所在群系会下雨、此刻在下雨）的位置刷低空飞行型。

它不要求脚边有传送门流体——雨天的飞行型本来就不受流体区域约束。

每轮每个玩家最多试十列，命中的列有半概率生成，附近已有五只就不再刷。

## 飞行型的活动范围与归位

降雨期间，位于落雨列的飞行型可以离开液面活动，并在落雨列中选取巡航点。
屋檐遮挡不影响这项判定。

雨天生成的飞行型在雨停或离开落雨列后进入归位流程。
其他飞行型仅在落雪列触发该流程。
飞行型有 100 tick（5 秒）返回液面上空，归位后清除 `RainSpawned` 标记，期满未归位则消散。
判定在已加载区块中随实体更新。

## 视觉：贴图转色相，不是乘法着色

颜色只能来自贴图：原版雨丝的顶点色写死白色，水花是 `ParticleTypes.RAIN` 那四张。

原版雨丝是 224° 的冷蓝，传送门流体是 286° 的紫。**色相是 HSV 里的环形比例，乘法改不了它**：
正片叠底、`ColorModulator`、顶点色改的都是亮度与彩度，蓝乘什么都不会变成紫。
所以只能把贴图复制一份、逐像素转色相。

`tools/recolor_rain.py` 负责这件事：从原版资源 jar 里读出 `rain.png` 与 `splash_0..3.png`，
每个像素换成 HSV、把 h 设为 `0x7F159E` 的色相、S 与 V 与 alpha 原样带回，写进
`assets/dawnduskterminal/textures/` 下（`chrono_rain.png`、`chrono_splash_0..3.png`）。
脚本自带校验：彩度够的像素色相偏差不超过 0.5°，S/V 逐像素不变。

雨丝：`mixin/LevelRendererRainTextureMixin` 对原版 `renderSnowAndRain` 里换贴图那两处做一次
`@Redirect`，只有「原版雨丝路径 + 当前维度是晨昏线」才把参数换成 `chrono_rain`，雪与别的维度原样放行。

贴图路径带 `textures/` 与 `.png`：贴图这一路拿到的就是资源包里那条完整路径（原版自己的 `RAIN_LOCATION`
也是这么写的），粒子贴图表里的条目才是图集 sprite 名、不带 `.png`。
`ChronoRainTextures` 第一次用到时会查一次资源表，打包漏了这张图就退回原版贴图并告警，而不是拿紫黑格子顶上去。

地面水花：`dimension_type/chrono.json` 的 `effects` 指向 `dawnduskterminal:chrono`，
客户端在 `RegisterDimensionSpecialEffectsEvent` 里注册 `client/ChronoDimensionEffects`。
它的 `tickRain` 接管原版的落地水花，刷 `dawnduskterminal:particle_portal_rain`
（`modules/portal/client/PortalRainParticle`，物理照抄原版 `WaterDropParticle`，贴图是转好色相的那四张）。

## 雪片

`ChronoSnowPalette` 按列分配雪片颜色。
苍穹霜为主色，权重为 0.75。
氧、氮、甲烷与氢的权重分别为 0.10、0.07、0.04 和 0.04。
`ChronoWeatherRenderer` 按贴图分批绘制雨雪，缺少贴图时由原版绘制。

## 极寒缺氧

晨昏线处于降水天气时，基础温度低于 −1 的群系可能发生极寒缺氧。
地表范围从本列 `MOTION_BLOCKING` 顶面下方八格起算。
受影响实体每刻消耗一点空气。
空气耗尽后，每秒受到两点极寒伤害，并持续获得暮色森林的霜冻效果。
水下呼吸、潮涌能量和能在水下呼吸的生物可免疫缺氧。
创造和旁观模式玩家免疫缺氧。

## 相关文件

| 文件 | 作用 |
|---|---|
| `world/ChronoRain` | 淋雨判定、谁挨这一下、那一下伤害 |
| `world/ChronoRainSpawns` | 雨天压制露天的自然刷怪 |
| `world/StringSpawner` | 雨天在露天刷飞行型 |
| `modules/creature/entity/SeekRainShelterGoal` | 躲雨的行为 |
| `modules/creature/entity/StringEntity` | 雨天的自由飞行、雨停之后的自行收场 |
| `client/ChronoDimensionEffects` | 雨天的落地水花 |
| `modules/portal/client/PortalRainParticle` | 雨点粒子的物理 |
| `client/ChronoRainTextures` | 雨丝贴图的替换 |
| `mixin/LevelRendererRainTextureMixin` | 在换贴图处换成转好色相的那张 |
| `mixin/ChronoSnowAccumulationMixin` | 本维度的雨天不堆雪层 |
| `tools/recolor_rain.py` | 从原版贴图生成转色相的雨丝与水花 |
| `world/ChronoSnowPalette` | 五色雪片与权重 |
| `client/ChronoWeatherRenderer` | 接管雨雪绘制，按贴图分趟 |
| `world/ChronoCold` | 极寒缺氧的判据与豁免 |
| `tools/recolor_snow.py` | 从原版雪片生成五色雪片 |

## 测试

`gametest/ChronoRainTests` 验证露天判定、雨雪类型、淋雨伤害与躲雨行为。
`gametest/StringEntityTests` 验证飞行型的天气判定、归位、消散和标记存档。
`gametest/ChronoColdTests` 验证极寒缺氧的判据、豁免与雪片权重。
