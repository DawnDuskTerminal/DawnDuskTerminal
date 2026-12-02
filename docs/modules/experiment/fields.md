# 方雷与立方压制场

[返回模块入口](README.md)

## 方雷与砷铅铁火焰

### 052：方雷

`block/Experiment052Block` 只有 `active` 状态，接受任意邻居红石信号。
首次点燃时切换发光模型，光照为 15，播放 `experiment_052_ignite`，排入 60 tick 引信。
放置到已通电位置也立即点燃；之后断电不能取消。

`world/CarminiteBlast#large` 使用带粒子与音效参数的 `ServerLevel#explode`。
主爆炸威力为 6，音效为 `experiment_052_explode`，两档粒子参数均为 `particle_carminite_blast`。
它通过爆炸包同步，不额外生成原版 `explosion` 或 `explosion_emitter`。

旋臂为逆时针的 48 颗粒子，水平分量为 `(cos θ,-sin θ)`，向外速度由 0.45 增至 1.35，并带竖向抖动。
爆炸粒子与反应场共用八帧贴图，爆炸配置帧间隔为 3 tick，寿命为 20 tick。
补充粒子的球形半径等于威力，数量为「威力 × 18」并限制在 24 至 160，径向初速为 0.05 至 0.20。
逐颗发送时 `count=0`，最后补一颗 `minecraft:flash`。
附近补火数量为威力的 3 倍且至少 3 团，撒布半径为威力，向下查找威力的 1/3 格。
每次还生成 0 至 15 个碎片。

`protectArmedBlocks` 在 `ExplosionEvent.Detonate` 中从破坏列表移除所有同类方块。
其中距爆心最近的最多五个被激活，在随机 1 至 10 tick 后直接爆炸，不再播放点火音或等待完整引信。
其余同类方块保持原状，后续连锁仍可引爆它们。

主爆与碎片小爆都将附近改为 `dawnduskterminal:old_growth_birch_forest`。
使用 `FillBiomeCommand#fill`，半径为威力的 2 倍且至少 4 格，预先加载覆盖区块并同步客户端。
改群系失败时跳过，不向外抛出异常。
方块使用普通与发光两套 `cube_all` 模型。
测试入口为 `gametest/Experiment052Tests`。

### 火焰与余烬

`block/CarminiteFireBlock` 继承 `BaseFireBlock`，`canBurn` 恒为 false，不蔓延、不烧毁方块或消耗可燃物。
接触造成 2 点 `carminite_fire` 伤害，不点燃目标；频率受原版无敌帧限制。
伤害类型只加入 `no_knockback`，不能加入 `is_fire`，以保证火焰免疫生物仍可受伤。
`effects: burning` 仅决定受击音效。

计划刻间隔为 30 至 39 tick。
淋雨时按 `0.2 + age × 0.03` 概率熄灭，每次年龄增加 0 或 1。
未处于火源上、没有可引燃邻居且 `age>3` 时熄灭，支撑消失时立即移除。
`onPlace` 不调用父类，避免附带创建下界传送门。

状态与原版火焰同构，包含五个方向位与 `age`，使用六段 multipart 和十张 `template_fire_*` 衍生模型。
模型为 `minecraft:cutout`，邻居实心面决定贴附方向。
方块无物品与战利品，光照 10，属性为可替换、无碰撞、瞬间破坏、羊毛音效与 `DESTROY`。
每次 `animateTick` 生成三颗 `particle_carminite_ember`，不使用原版环境音与烟。

`client/CarminiteEmberParticle` 使用 `minecraft:generic_0..7`，尺寸为原版红石粒子的 1.5 倍且不随年龄变化。
粒子保持满亮，按年龄播放八帧，负重力上升并施加横向阻尼。
初速自行赋值，不能经过会附加 ±0.4 随机速度的父类构造路径。

### 碎片

`modules/experiment/entity/CarminiteShrapnelEntity` 继承 `ThrowableProjectile`，重力为 0.03，每 tick 阻力为 0.99。
`NoopRenderer` 不画本体，客户端每 tick 生成一颗余烬。
命中生物造成随机 1 至 10 点爆炸伤害，每个生物只承受一次，弹体继续飞行。
命中生物或方块都调用 `CarminiteBlast#small`，威力为 2，不破坏方块、不另伤实体或击退。
小爆播放 `entity.generic.explode`，使用同一套粒子、闪光与补火。
命中方块后消失，否则在 100 tick 后消失。

## 立方压制场

### 共用登记与可视化

065 与 069 分别持有 `modules/experiment/world/CubeField` 实例，共用算法而不混用场心集合。
每个场是半径 8 格、边长 17 格的立方体，按方块坐标三轴绝对差判断覆盖范围。
按维度保存场心集合，只查询已登记场心，不扫描范围内的 4913 个方块。
没有场的维度只作映射查询。

方块 `onPlace`、`onRemove` 管理即时摆放和移除，方块实体 `onLoad`、`setRemoved` 管理区块生命周期。
摆放当 tick 生效；停服时清理集合。
命中候选中心后先检查 `ChunkSource#hasChunk`，不得为场查询加载区块。
随后核对中心仍为对应方块，移除幽灵条目。

`modules/experiment/world/CubeFieldMarker` 在客户端绘制红石粉框线，服务端没有 ticker 或粒子广播。
只有 16 格内存在存活玩家时绘制。
每 tick 在中心生成一颗粉尘，每 10 次绘制三组线段。
每组为中心至角点的斜线和该角的一条棱，斜线起止方向随机。
线段密度为每格 3 颗；边界为 `pos-RADIUS` 至 `pos+RADIUS+1`，即中心外各 8.5 格。

两台机器均无状态、硬度 3.5、石头音效、光照 15，进入 `#minecraft:mineable/pickaxe`。
模型均为单层 `cube_all`，物品指向方块模型，掉落自身。
065 的地图色为 `COLOR_ORANGE`，069 为 `TERRACOTTA_ORANGE`。
场测试必须清理越出模板边界的影响。
隔离要求见 [游戏内测试](../../development/testing.md#游戏内测试)。

### 065：伤害压制场

`modules/experiment/world/Experiment065Field` 在服务端 `LivingIncomingDamageEvent` 中检查伤害来源。
优先取 `DamageSource#getDirectEntity()`，为空时才取 `getEntity()`；来源实体位于场内则取消整次伤害。
近战按攻击者、射弹按弹体、实体爆炸按爆炸实体的位置判定，不按受害者或发射时位置判定。
因此从场内飞出的箭在场外可以伤人，从场外飞入的箭在场内不能伤人。
没有来源实体的摔落、火焰、虚空、仙人掌、饥饿等环境伤害不受影响。

取消事件同时阻止伤害、击退、受击音、护盾耐久损失与新增无敌帧。
不能改在减伤之后补回生命值，否则无法恢复这些副作用。
065 仅使用 `experiment_065` 单张贴图，不叠加发光模型。
测试入口为 `gametest/Experiment065Tests`。

### 069：方块更新压制场

`world/Experiment069Field#suppressed` 检查被更新的目标格，而非更新来源。
场内变化仍可向场外邻居发送更新，场外目标照常处理。
三个 mixin 覆盖以下入口。

| Mixin | 拦截入口 |
|---|---|
| `BlockStateUpdateSuppressMixin` | `handleNeighborChanged`、方块 `tick` 与 `randomTick` |
| `LevelShapeUpdateSuppressMixin` | `Level#neighborShapeChanged` |
| `FluidStateUpdateSuppressMixin` | 流体 `tick` 与 `randomTick` |

邻居更新与计划刻在执行时丢弃，形状更新在排队口拦截。
不能直接拦截 `updateShape`，否则结构模板放置与区块升级也会受影响。
方块刻和流体刻是独立队列，不能省略流体入口。
`gametest/Experiment069Tests` 对邻居、形状、计划、随机与流体更新分别设置场外对照。
各测试使用独立 batch，结束后移除机器，不能仅依赖默认模板清理。
