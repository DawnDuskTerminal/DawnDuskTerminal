# Bedrock / YSM 运行时实现

[返回动画运行时索引](README.md)

## 运行时从哪来

| 目录 | 内容 | 来源 |
|---|---|---|
| `geckolib3/` | 几何解析、关键帧、控制器、渲染 | TouhouLittleMaid（MIT） |
| `molang/` | Molang 的词法、语法与求值 | 同上 |
| `client/animation/` | 本模组自己的接线：模型包读取、`ysm.*` / `fn.*` 绑定、渲染器基类 | 本仓库 |

选这一份而不是 GeckoLib 的原因，是它把 YSM 需要的三件东西都做进去了：

- **加法混合**：`AnimationProcessor.tickAnimation` 对控制器名以 `parallel_` 开头的层做累加，其余层覆盖。
  YSM 的并行动画正是靠这个语义，GeckoLib 只有覆盖。
- **有状态函数**：`ysm.first_order` / `second_order`（按名字记忆的递归滤波器）、`ysm.bone_rot`（上一帧的骨骼变换）
  ——由 `PhysicsManager` 按渲染帧积分。
- **`timeline` 语句程序**：关键帧里那段 `v.xxx = ...;` 序列会被逐帧执行，而不是当成字符串交给空 handler。

另外它自带 `ysm.bone_pivot_abs`、`ysm.head_yaw/head_pitch`、`query.head_x_rotation`（YSM 语义：偏航）
等 YSM 名字，省掉一整层改名，也省掉「改名改错、模型静默不动」这类问题。

### 与上游 TouhouLittleMaid 的差异

| 差异 | 原因 |
|---|---|
| 删掉女仆专有的绑定（`tlm.*`、`maidEntityVar`、饥饿值、梯子朝向、键鼠输入） | 与本模组的实体无关 |
| `ysm.perlin_noise` 允许 2~4 个参数 | YSM 允许省略坐标 |
| 补 `ysm.bone_pivot_abs` 的真实实现 | 上游这里是占位实现，恒返回 0 |
| 补 `fn.*` 五个四元数函数 | 模型包没有 `functions/` 目录，定义无从取得，按标准语义用 JOML 重建 |
| `query.eye_target_y_rotation` 返回**连续**朝向 | 直接读 `getViewYRot` 会在跨 ±180 时跳 360 度 |
| 持续求值标记为 `hold_on_last_frame` 的末帧 | 蓄满后，弓的末帧仍须覆盖移动层的双臂通道 |
| 主动画的选择不用 `AnimationEvent.isMoving()` | 那个标志的含义是「几乎没在动」 |
| 名称栏改为直接调 `LivingEntityRenderer.renderNameTag` | 上游用 mixin 开的口子，这里没必要 |
| 去掉 sodium / embeddium 的兼容分支 | 本模组不针对它们做兼容 |

上表里有四条需要展开：

- `ysm.perlin_noise`：这套包的发丝写的是 `perlin_noise(1492, query.life_time)`，
  只接受 4 个参数会让整条表达式解析失败。
- `ysm.bone_pivot_abs`：上游与官方 YSM 3.0-dev 这里都是占位实现，恒返回 0。
  这套包的布条物理每帧读它当「质点的当前位置」，返回 0 会让辅助骨骼的基矩阵变成反射。
- `query.eye_target_y_rotation`：按 `wrapDegrees(yRot - yRotO)` 逐 tick 累加。
  直接读 `getViewYRot` 会在跨 ±180 时跳 360 度，有状态弹簧把这一跳放大成一次猛烈抽动。
- `AnimationEvent.isMoving()`：这个 fork 里那个标志是 `limbSwingAmount <= 阈值`，直接把 walk 与 idle 播反。
  改用 `walkAnimation.speed()` 与速度判断，见 `modules/creature/client/TowerGhastRenderer`。

## 当前的文件布局

大部分实体的模型、动画、贴图按统一布局平铺，每个实体三份文件、命名与实体一致，
内容都是模型作者的原件，逐字节不改写：

| 内容 | 位置 | 例子 |
|---|---|---|
| 几何 | `assets/dawnduskterminal/geo/<名字>.geo.json` | `geo/ghast_elite.geo.json` |
| 动画 | `assets/dawnduskterminal/animations/<名字>.animation.json` | `animations/ghast_elite.animation.json` |
| 贴图 | `assets/dawnduskterminal/textures/entity/<名字>.png` | `textures/entity/ghast_elite.png` |

按这个布局接线的实体：大恶魂、恶果（普通与持块两套几何）、弦（小型与大型两套几何加两条动画）、
森林游侠（两种外观）、博览轮、试验 057 飞刃与虚像。
另外 `geo/ghasbigail.geo.json` 与 `geo/ghayelliupiter.geo.json`
是尚无敌事实体的备用模型，同样按原名原样放着。

虚像是唯一不按上表放贴图的实体：它直接用流体方块的 `textures/block/portal_fluid_flow.png`。
那是一张 32×1024 的 32 帧动画竖条，几何的 `texture_width/height` 写单帧 32×32，
所有 UV 都落在这一帧之内，渲染时由 `AnimatedStripTexture` 提取当前帧，模型才会跟着流体动。
它的动作不靠关键帧，而是把玩家那一套算式写进 `idle` 片段：`ysm.head_pitch`/`ysm.head_yaw` 转头，
`query.ground_speed` 与 `query.life_time` 驱动迈步，出手进度由宿主每帧写进 `v.attack`。
盔甲壳是同一批骨骼上的 `armor_*` 子骨骼，渲染分两趟，见 [装备模块](../../modules/equipment/README.md)。

一个实体可以按状态换几何与动画：重写 `YsmAnimatable#getModelLocation` 与
`#getAnimationFileLocation`，`updateModel()` 装载的就是这两个 getter 返回的文件。
早先按构造参数装载，变体用的第二份几何永远进不了缓存，症状是「只有影子、什么都画不出来」。

唯一的目录式布局是 `ysm/tower_ghast/`：那是一个完整的 YSM 角色包，
对应测试实体「测试恶魂 591」，后续会整体删除，因此保留 `ysm.json` + `models/main.json` 的结构。

## 动画状态的生命周期

每个实体通过非持久化附件 `client_animation` 持有自己的动画实例。
渲染器不保存实体索引，实体与动画之间的循环引用可以一同回收。
附件记录所属渲染器；渲染器重建或模型包切换时替换动画实例。
该附件不写入存档，不同步至服务端，也不在死亡时复制。
生物渲染结束后清除父类的临时动画引用，避免渲染器继续持有实体及其世界。

## 已知差距

| 差距 | 影响 | 恢复方式 |
|---|---|---|
| `ysm.play_sound` 等四个函数是空实现 | 模型包的音效与粒子不播放 | 接事件转发 |
| `v.roaming.*` 由宿主维护，恒为默认值 | `extra_animation` 一类开关不起作用 | 需要模型包选择界面，目前没有 |
| 模型包里 YSM 自己的补充骨骼（`Breast`、`LongHair` 之类）不存在 | 用到它们的通道为空 | 只有补几何才能实现 |

## 许可

TouhouLittleMaid 的 `geckolib3/` 与 `molang/` 为 MIT，见 `META-INF/LICENSE-TouhouLittleMaid.txt`。
几何与动画的数据来自模型包作者（CC BY-NC-SA 4.0），随模组分发时保留 `ysm.json` 里的作者信息。
