# 传送门与流体

[返回跨模块参考](README.md)

水池门由普通水池、池边植物与投料物构成，下界门使用竖直门框。

传送门的判定与传送逻辑位于 `modules/portal/` 包中，见 [线路与实现入口](../modules/portal/routes.md)。

两种模组流体既是门的构成材料，也是危险源，其反应定义在 `world/FluidReactions` 中。

## 标签

标签 `tags/block/portal/fluid` 定义可用作水池的方块，当前只包含 `minecraft:water`。

标签 `tags/block/portal/edge` 定义可种植的池边方块。

标签 `tags/block/portal/decoration` 定义可算作植物的方块，其内容为对 `#twilightforest:portal/decoration` 的引用。
该集合包含草、蕨、树苗、花与其他自然装饰，不含空气与普通地形方块。

## 建造判定

判定逻辑实现在 `portal/PortalShape.find` 中，种子方块必须属于水池标签。

水池可能是更深水体的中间一层，因此判定会从种子向上遍历整个水体，并以最上面那一层作为门（详见「生成传送门」一节）。

判定从种子出发进行水平洪泛，只遍历位于同一 y 坐标的水方块。

水池方块数量的下限为 `MIN_WATER`，即 4 个；
上限为 `MAX_WATER`，即 64 个，超出上限即判定失败。

每一列水向下最多探测 16 格并据此寻得地板，该地板必须是可站立方块。

所有水方块的水平邻居必须属于 `portal/edge` 标签。

池边按四邻接计算：2×2 水池有 8 个池边位置，3×3 水池有 12 个。
斜角外角不与任何水方块四邻接，因而不需要种植物，这与暮色森林的判定一致。

去重后的池边构成 `ring`，环上每个位置的上方都必须属于 `portal/decoration` 且不是空气。
任一格不满足即判定失败，不存在数量阈值。

满足以上全部条件时返回 `PortalShape`，其中携带水池、边框与植物三组坐标。

## 生成传送门

生成逻辑实现在 `portal/PortalBuilder.build` 中。
该过程先把判定出的水池方块清除为空气，再逐个替换为对应线路的门方块，已经是传送门流体的方块则跳过。

该过程必须分两趟执行。
传送门流体一旦接触水，就会被流体反应转换为 `fragile_canopy`，而该反应在 `LiquidBlock#onPlace` 中立即生效。
若在清除水的同时灌注传送门流体，则先完成灌注的位置其邻居仍为水，刚灌注的流体将被该反应消耗。

该反应只扫描正上方与四个水平邻居，`LiquidBlock.POSSIBLE_FLOW_DIRECTIONS` 取相反方向，不含正下方。
因此水池下方的水无害，而上方的水会消耗刚填充好的传送门流体。
基于这一原因，`PortalShape.find` 固定选取水体最上面那一层。

## 触发

主世界与暮色森林的植物水池各接受一份封装灰尘，分别开启通往晨昏线的门。
晨昏线的植物水池接受封装灰尘时通往主世界，接受钻石时通往暮色森林。

第一条路径是：物品实体落入水中时，由 `PortalBlock.entityInside` 调用 `tryIgnite`。

第二条路径是：玩家附近 12 格内落入水中的投料物，
由 `DdtServerEvents.scanFuelItems` 每 10 tick 扫描一次并调用 `tryIgnite`。

`tryIgnite` 先调用 `build`，只有在构建成功之后才消耗一个物品。

触发成功之后会触发 `build_gate` 进度，并召雷、生成粒子、播放 `portal_open` 音效。

## 传送门方块

`modules/portal/block/PortalBlock` 继承 `LiquidBlock`。

在 `randomTick` 中，若四周没有相邻的传送门方块，该方块就变回空气，从而实现自愈。

`isCompletePortalPart` 要求相邻的传送门方块至少有 2 个。

`PortalTrigger.shouldTeleport` 判定实体是否处在完整的传送门之中。
玩家处于游泳或游泳姿态时不会触发，乘坐苍穹船的生物也不会触发。
玩家与非玩家生物的稳定效果规则见「稳定效果」一节。

## 即时传送

传送逻辑实现在 `portal/PortalTeleporter.teleportEntity` 中。
符合传送条件的生物在 `PortalBlock.entityInside` 中即时传送，没有蓄力或持续冷却。
传送后写入 1 tick 的防重入标记，防止同一刻内因接触多个传送门方块而重复传送。

当前维度与接触的门方块共同决定目的地。
主世界线路使用原有的 `portal_fluid`，晨昏线的天然液体仍通往主世界。
暮色森林线路使用 `twilight_portal`，两端水平坐标等比对应。
下界线路使用 `nether_gate`，晨昏线的八格水平距离对应下界的一格。
玩家可在晨昏线用打火石点燃原版规格的门框，门框可用黑曜石、混乱石或两者混搭。
下界侧的专用门由系统生成，玩家在下界点燃黑曜石门框仍会开启原版下界门。
即使暮色森林配置允许其他维度开门，晨昏线水池中的钻石也只会开启专用暮色池门。

两条新线路通过兴趣点索引查找同线路的出口，优先选用门旁有安全落脚位置的已有门。
首次通行或附近缺少可用出口时，系统尝试生成对应的门。
暮色池门在有实地支撑的地表生成，门池具有完整池底和池边。
找不到理想地表时，系统会在浅水或起伏地形寻找有地基的露天位置。
系统补齐门池所需的地基，并保留池边原有的积雪和植物。
空出的池边可使用暮色森林生成门所用的植物标签补植。
两次搜索均失败时，实体留在原维度，玩家会看到原因提示。
拆除暮色池门的池边或池底会立即使其失效，随后清除残余门面。
下界门在必要时补上一格落脚方块。
下界出口的搜索上限取自维度逻辑高度，位于基岩顶板以下。
水池门使用暮色森林传送门的粒子与环境音，下界门使用原版下界传送门的粒子与环境音。

三条线路的贴图位于模组资源的 `textures/block/` 目录，各自配有同名动画元数据。
主世界线路使用 `portal_fluid_still.png` 与 `portal_fluid_flow.png`。
暮色森林线路使用 `twilight_portal.png`。
下界线路使用 `nether_gate.png`。

传送到目标位置之后播放 `minecraft:portal_travel`。

主世界线路的落点搜索由 `findSafeLanding` 完成：先使用原点所在列，再按 16 格环扩展至半径 320。
最多加载 64 个区块，并受 8ms 软时间预算限制。

单列判定使用 `MOTION_BLOCKING_NO_LEAVES` 表面，该表面必须位于 0 到 128 之间，其下方为可站立方块，脚部无碰撞且无流体。

若搜索不到合适落点或超出时间预算，只有进入晨昏线维度时才铺设半径为 6 的回退平台，所用方块为霞草、霞土与苍穹石。
离开维度时同样搜索一次，失败则直接使用回程记录的原坐标，不写任何方块。

判定是否铺设平台的是 `findSafeLanding` 的 `allowFallbackPlatform` 参数。
过门传送取「是否进入晨昏线维度」，管理命令 `/ddt tp` 恒为允许。

进入维度时，在落点附近建造到达门 `buildArrivalPortal`。
先在 24 格环内寻找平缓地面（预算 4ms），铺设半径为 4 的苍穹石台面；
随后在台面上开凿 2 乘 2 的传送门流体池，并在池边铺设霞草与霞土。

回程不建造新门，只按最终确定的原点搜索一次安全落点；失败时落在该原点，不改动地形。

## 主世界线路的回程坐标

回程坐标保存在玩家附件 `portal_state` 中，其字段为 `returnDim` 与 `x y z`。

进入维度时写入当前维度与坐标。
回程记录有效且记录维度为主世界时，以记录坐标为搜索原点。
无回程记录、记录维度不匹配或实体不是玩家时，以实体当前坐标为搜索原点。

## 稳定效果

效果 `dawnduskterminal:stability` 是纯标记，其作用方向由 `PortalBlock.entityInside` 决定。
玩家持有该稳定效果时不过门，非玩家生物持有该稳定效果时则过门。

若实体不过门并且受到伤害，则累计该伤害；
每 40 tick 造成 2 点 `stability` 伤害，并播放 `portal_hurt`。

药水家族照原版的档位排，原料只有繁缕菜一种：

| 形态 | ID | 时长 | 炼药配方 |
|---|---|---|---|
| 本型 | `dawnduskterminal:stability` | 3 分钟（3600 tick） | 粗制的药水 + 繁缕菜 |
| 延长型 | `dawnduskterminal:long_stability` | 8 分钟（9600 tick） | 本型 + 红石 |
| 喷溅型 | 物品 `stability_splash_potion` | 随瓶内的药水内容 | 本型 + 火药 |
| 滞留型 | 物品 `stability_lingering_potion` | 随瓶内的药水内容 | 喷溅型 + 龙息 |

三种瓶型都采用通用药水瓶外观（模型继承 `minecraft:item/potion`、`splash_potion`、`lingering_potion`），
其紫色并非绘制在贴图上，而是由客户端按 `potion_contents` 取色，取出的值即效果色 `0x7F159E`，
与传送门流体的雾色同值。
炼药配方的写法见 [稳定药水的炼药](crafting/brewing.md#十三-稳定药水的炼药)。

## 复方侵蚀

效果 `dawnduskterminal:compound_erosion` 与上面那一下打的是同一个伤害类型：
持有者每 2 秒挨 3 点 `stability` 接触伤害，音效同样是 `portal_hurt`。

它的颜色也取 `0x7F159E`，所以那一瓶药水与稳定药水看起来一模一样。

药水由稳定药水在酿造台上加一罐不稳定液体酿成（酿完苍穹罐退回原料槽），
配方与档位见 [复方侵蚀药水](crafting/brewing.md#十四-复方侵蚀药水)。

## 两种流体

`dawnduskterminal:portal_fluid` 是传送门水体，同时是维度的默认流体。
晨昏线维度中，传送门流体连续下落四格后，可以在足够长的空气列中形成装饰瀑布。
锚点的目标长度由世界种子与坐标确定，范围为 16 至 48 格，并受下方连续空气格数限制。
若连续空气直达世界最低可建造高度，两种流体均可按剩余高度形成 1 至 15 格的短瀑布。
装饰段无碰撞和流体状态，不透明度从顶端到末端按平方曲线衰减，沿途会在客户端生成浅色尘粒。
客户端使用与真实传送门流体相同的区块半透明网格绘制装饰段。
选面、纹理坐标、光照及深度规则由原版流体渲染器统一处理。
在快速与高品质图形模式下，客户端先绘制内部尘粒，再叠加前方的瀑布表面。
上游流体或同列障碍变化时，服务端按锚点合并检查。
上游断流时移除锚点，并阻止悬空的残余流体继续扩散。
若同列障碍使净空不足 16 格，服务端移除锚点并让真实流体继续流动。
热情的暮光也使用同一套锚点与渐隐规则，并保留自身的扩散距离和流动延迟。
其装饰段直接沿用该流体的流动贴图，沿途省略尘粒。

其流动参数沿用原版水，但不会无限生成源，也不会吞没外来的水。

水与岩浆在晨昏线维度中同样形成装饰瀑布，锚点分别保存 `water` 与 `lava` 变体。
两者的判定与两种模组流体一致：连续下落四格、源头可追溯到同种流体、下方净空不少于最短长度。
它们的扩散与断流由 `mixin/FluidWaterfallSpreadMixin` 接管，注入点是 `FlowingFluid` 的 `spread` 与 `spreadTo`。
水的装饰段与原版水一样绘制在半透明层上，因此按同一曲线渐隐。
岩浆走原版流体的实体渲染层，顶点透明度不参与混色，该段因此不渐隐，到达末端即截断。
水与岩浆的装饰段一律省略尘粒，也不改变自身的伤害、流体反应、桶与流动延迟。

`dawnduskterminal:enthu_fluid`（热情的暮光）借用岩浆的方块属性，但不会点火，也不会清除植物。

接触该流体的生物在每个受击窗口承受 6 点 `enthu_fluid` 伤害。

## 生物躲避

两种流体都会伤人，所以生物把它们当岩浆看：

- 走寻路的生物经 `mixin/HazardousFluidPathingMixin` 改过的 `WalkNodeEvaluator` 判定，
  两种流体在路径里的代价是 `-1`（`PathType.DAMAGE_OTHER`），路径不会穿过去。
  返回 `DAMAGE_OTHER` 而不是 `BLOCKED`，是为了让已经泡在里面的生物还寻得出来。
- 「弦」是例外：它就活在不稳定液体的液面上，仍可往流体里寻路。
- 不走寻路的飞行生物（两只恶魂变体）由 `modules/creature/entity/AvoidHazardousFluidGoal` 自己退开：
  每 10 tick 扫身边 4 格（竖直 ±3 格），发现危险流体就朝反方向退 6 格并抬高 2 格，连推 1 秒。

`world/HazardousFluid` 是这份判定的唯一出处，两种流体的源与流动都在里面。

## 流体反应

流体反应通过 NeoForge 的 `FluidInteractionRegistry` 注册，并在 `FMLCommonSetupEvent` 上执行。

反应发生时，源流体一侧被替换为产物，邻居保持不变。

`portal_fluid` 与水反应生成 `fragile_canopy`。

`portal_fluid` 与岩浆反应生成 `chaos_stone`。

`portal_fluid` 与热情的暮光反应生成 `canopy_stone`。

热情的暮光与水反应生成暮色森林的 `aurora_block`。
暮色森林是必装依赖，`FluidReactions.auroraBlock` 直接引用 `TFBlocks.AURORA_BLOCK`，没有降级分支。

热情的暮光与岩浆反应生成 `blazing_block`。

## 桶

原版桶无法舀取这两种流体。
`DdtServerEvents.onRightClickItem` 会拦截该交互，取消交互、播放物品破碎音效，并销毁一个桶。

`dawnduskterminal:canocan` 是唯一能舀取这两种流体的容器：
舀取 `portal_fluid` 得到 `portal_bucket`，舀取热情的暮光得到 `enthu_fluid_bucket`。

它还有另一门用处：拿它点暮色森林那两块「正变绿」的方块（重现方块缩成小方块变绿的那 15 tick，
以及砷铅铁建造器搭出来的建造方块变绿的那 10 tick），可以把方块整个取走，换来一枚 `experiment_028`。
每次成功提取占用一个空苍穹罐。
工作台每消耗一枚 `experiment_028`，便返还一个空苍穹罐。
点这两块以外的东西它没有任何额外行为，照旧舀流体。

## 音效

本模组按世界或实体位置播放的音效一律是**单声道**（`tools/audio/downmix_to_mono.py` 负责转换）：
Minecraft 把声音交给 OpenAL，而 OpenAL 对多声道缓冲区不做空间化——立体声的源既不按距离衰减，
出服务端广播半径（`16 × 音量` 格）时又直接消失，听感就是「远近一样响、到边上突然没了」。
单声道才会按 `sounds.json` 的 `attenuation_distance`（缺省 16 格）做线性衰减。
转换取整段 RMS 较响的那个声道并原样写出，不做增益；0 距离时较响那只耳朵的幅度因此与转换前相同。
原版音效也都是单声道，音乐才是立体声。

`portal_open` 用于开门。

`portal_enter` 用于进入，暂借用 `portal_open` 的音频。

`portal_exit` 用于离开，暂借用 `portal_open` 的音频。

`portal_hurt` 用于受侵蚀，也用于 [淋雨伤害](weather.md#淋雨伤害)。

`chrono_ambient` 是维度环境音，暂借用 `carminite_field` 的音频。

`requiem/*` 的六首是器物音乐，按实体位置播放、要按 32 格衰减（`RequiemSoundInstance`），所以同样是单声道。
这与原版一致：唱片 `records/*` 是单声道（它挂在唱片机上，要随距离衰减），
只有不定位的背景音乐 `music/*` 才是立体声。

## 命令

`/ddt line` 打印当前位置的原点、法向、距离、参数、天光与维度。

`/ddt tp <param>` 按投影参数在 -1 到 1 之间传送到维度内。

上述两条命令均需要权限等级 2。

## 已知遗留

`ModEffects` 仍注册 `portal_sickness`，但已没有代码再施加该效果。

语言文件中的 `message.dawnduskterminal.searching` 已不再使用。
