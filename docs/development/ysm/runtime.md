# Bedrock / YSM 运行时实现

[返回动画运行时索引](README.md)

## 运行时来源

| 目录 | 内容 | 来源 |
|---|---|---|
| `geckolib3/` | 几何解析、关键帧、控制器、渲染 | TouhouLittleMaid（MIT） |
| `molang/` | Molang 的词法、语法与求值 | 同上 |
| `modules/ysm/` | 双端共用的实体资源绑定、内置包索引与同步接口 | 本仓库 |
| `client/animation/` | 模型包读取、`ysm.*` 与 `fn.*` 绑定、渲染器基类 | 本仓库 |

本模组采用 TouhouLittleMaid 的 Molang 分支，支持并行旋转叠加、有状态滤波和时间轴语句。
模型通过 `YsmBinding` 与 `FnBinding` 使用本地实现的函数，无须额外安装 GeckoLib。
新增模型的操作步骤见[接入指南](model-integration.md)。

### 与上游 TouhouLittleMaid 的差异

| 差异 | 原因 |
|---|---|
| 移除 `tlm.*`、`maidEntityVar` 等专用绑定 | 本模组的实体不使用女仆专有状态。 |
| `ysm.perlin_noise` 接受 2 至 4 个参数 | 模型表达式可省略部分坐标。 |
| 实现 `ysm.bone_pivot_abs` | 上游占位实现恒返回 0。 |
| 实现 `fn.*` 的五个四元数函数 | 按模型使用的参数顺序和旋转约定进行计算。 |
| 实现 `fn.ribb_coll_cube` | 按 YYHQ 的半轴端点约定将盒内采样点推至最近的面。 |
| `query.eye_target_y_rotation` 返回连续朝向 | 直接读取 `getViewYRot` 可能产生整周跳变。 |
| 持续求值标记为 `hold_on_last_frame` 的末帧 | 蓄满后，弓的末帧仍须覆盖移动层的双臂通道 |
| 主动画不依赖 `AnimationEvent.isMoving()` | 该分支使用小于或等于阈值的判断，可能颠倒行走与静止。 |
| 名称栏直接调用 `LivingEntityRenderer.renderNameTag` | 无须沿用上游的 mixin。 |
| 移除 Sodium 与 Embeddium 的兼容分支 | 本模组不提供对应的专用适配。 |

例如，发丝动画可使用双参数的 `ysm.perlin_noise(1492, query.life_time)`。
布条动画使用 `ysm.bone_pivot_abs` 取得质点位置，不能以常量零代替。
连续朝向通过累加折算到半周内的角度差得到，避免跨越正负 180 度时突变。

## 当前的文件布局

内置资源按实体放在 `assets/dawnduskterminal/ysm/<包名>/`，作者原件的内容保持不变。
`modules/ysm/` 中每个宿主对应一个绑定类，`YsmModel` 记录资源位置、动画优先级、缩放、光照和隐藏骨骼。

| 内容 | 常规路径 | 其他实例 |
|---|---|---|
| 几何 | `models/main.json` | `ghastfruity` 的 `models/held_block.json` |
| 动画 | `animations/main.animation.json` | `forest_ranger` 的 `animations/arm.animation.json` |
| 贴图 | `textures/main.png` | `tower_ghast` 的 `textures/ghast.png` |
| 元数据 | `ysm.json`（可选） | `tower_ghast` 声明动作、外观与显示比例 |

恶果的普通与持块状态使用不同几何，森林游侠有三种外观和独立的手部动画。
测试哥布林593的四张贴图共用一套几何和按行为选取的 YSM 默认动画。
手部仅保留挥击和副手格挡，死亡时由布娃娃接管姿态。
两束后发与八瓣裙摆各有一个静态的 `Base` 父组，用于将局部坐标轴对齐发束或裙瓣。
`parallel0` 直接在各骨骼的旋转帧中计算二阶响应，`v.bv` 传入主动作的起伏。
后发随头部俯仰、偏航、水平移动、升降和转身摆动。
后发以身体朝向减去 `ysm.head_yaw` 得到头部朝向，转头时绕发束的局部 Z 轴侧摆。
裙摆使用渲染时连续展开的 `q.body_y_rotation`，从身体朝向与其二阶滤波值之差计算转身滞后。
裙瓣沿局部 X 轴开合，绕局部 Z 轴随转身侧摆。
每瓣仅有两级物理，直属的 `Belly` 组以首级局部转角的二阶滤波值与当前值之差计算滞后量。
Ghayelliupiter 使用两段并行物理动画和四段独立的触须动作。
`GhasbigailYsm` 直接引用恶果的 `ysm/ghastfruity/animations/main.animation.json`。
`ExpowheelYsm` 复用高塔恶魂的 `ysm/tower_ghast/textures/ghast.png`。

弦按大小选择两套几何与动画，贴图分别取自传送门流体的静止与流动贴图。
虚像也使用 `textures/block/portal_fluid_flow.png`，由 `AnimatedStripTexture` 提取当前帧。
其 `idle` 片段通过 `ysm.head_pitch` 和 `ysm.head_yaw` 控制头部。
`query.ground_speed` 与 `query.life_time` 驱动迈步，宿主将出手进度写入 `v.attack`。
盔甲使用 `armor_*` 子骨骼，分两次绘制，见[装备模块](../../modules/equipment/README.md)。

`YsmPackUser.defaultYsmModel()` 返回当前默认绑定，`YsmPacks.select` 决定是否改用请求包。
弦与森林游侠切换默认绑定时重建实例，恶果持块时由默认渲染器单独切换几何。
包内布局与动画合并规则见[模型包与校验](model-packs.md)。

## 动画状态的生命周期

每个实体通过非持久化附件 `client_animation` 持有自己的动画实例。
渲染器不保存实体索引，实体与动画之间的循环引用可以一同回收。
附件记录所属渲染器；渲染器重建或模型包切换时替换动画实例。
该附件不写入存档，不同步至服务端，也不在死亡时复制。
生物渲染结束后清除父类的临时动画引用，避免渲染器继续持有实体及其世界。

## 时钟与控制器

`AnimatableEntity.submitFrame` 以实体整刻加帧内插值为输入，累加正向时间差得到 `seekTime`。
同一实例在同一时刻复用已提交姿态，几何或动画重新绑定时仍须求值一次。
仅更换几何时保留已初始化的变量，更换动画时先清空变量，再应用宿主同步状态。
默认暂停时不推进动画，暂停期间若位置或朝向发生漂移，恢复时重建运动基线。
这不是固定频率的物理求解循环。

`YsmAnimatable` 依次注册 `pre_parallel0..7`、主层、符合条件的手部层、`parallel0..7` 和手动层。
未使用覆盖包时，`registerHostControllers` 还可在手动层之前注册宿主专用层。
前置层和并行层仅在片段存在时注册。
`AnimationProcessor` 对名称以 `parallel_` 开头的控制器累加旋转，不将位置与缩放一并相加。
普通层只覆盖写入的通道，切换动作时从上一帧已提交姿态过渡。
过渡前可预先执行零时刻开头的安全赋值，正式交付时跳过已执行的赋值。

自然结束的单次动作结算末帧，主动取消则不补发旧动作的尾部事件。
循环越过多个周期时，姿态保留剩余相位，事件依次结算每圈末帧和下一圈零帧。
两者使用同一边界时刻，不重复消耗位移。
`FrameMotion.Timeline` 为每个循环时间轴保存轨迹，按事件时刻取位移、朝向和时间。
周期不超过一刻的短循环可在一次求值中向滤波器提供多次输入，而不是重复使用整帧位移。

短循环并行层查询枢轴时，前层和本层可能同时写入同一根骨骼的旋转。
对可安全取样的重叠通道，`AnimationControllerContext` 分开记录前层合计与本层反馈。
前层在匹配的帧区间内按事件时刻逐轴沿最短弧插值，本层沿用上一圈的结果。
不从包含后续层的最终姿态反推本层，也不重新执行前层表达式。
前层切换或过渡、运动轨迹中断或事件区间不匹配时，不跨区间插值。

## 时间轴音效与粒子

音效与粒子只在控制器交付动画时间轴指令时触发，骨骼取样和过渡初始化不会触发这些效果。
补算已结束的循环时，脚本参数仍按原顺序求值，但只在最近跨越的末帧交付匿名声音和粒子。
当前一圈按时间轴正常交付。

`sound_effects` 的 `effect` 与 `ysm.play_sound(id, name, replay, volume, pitch)` 共用实体声音通道。
同一时刻先执行 `timeline`，再按声明顺序播放 `sound_effects`。
声音名称须为带命名空间的已注册声音事件，或高塔恶魂包内的 `id1` 至 `id7`、`bad1` 至 `bad5`。
非零字符串标识仅在当前实体、当前控制器的本圈内有效，`ysm.stop_sound(id)` 仅停止对应声音。
同一标识仍在播放时，只有 `replay` 为真才会替换原声音。
标识 `0` 和 `sound_effects` 使用匿名声音，动作自然结束后允许语音继续播放至结束。
动作中断、换包或资源重载时会停止相应声音。

`ysm.abs_particle` 与 `ysm.particle` 的参数均为 `(id, x, y, z, dx, dy, dz, speed, count, life_time)`。
两者都以实体插值位置为原点，偏移量以方块为单位。
前者沿世界坐标轴偏移，后者随实体身体偏航角旋转。
仅接受原版常规简单粒子和旧式粉尘参数，例如 `dust 1 0 0.1 2`。
粉尘颜色分量须在 0 至 1 之间，尺寸须在 0.01 至 4 之间。
偏移量与分散量各分量的绝对值不得超过 32，速度须在 0 至 4 之间。
数量须在 0 至 60 之间，舍去小数部分后按原版规则处理。
数量为零时生成一个定向粒子，否则分别按高斯分布采样位置和速度。
模板未注明寿命单位，兼容实现将 `life_time` 解释为 1 至 200 个客户端游戏刻。
同一游戏刻内，每个实体最多申请 64 个粒子，客户端合计最多申请 256 个，超额请求整批舍弃。
粒子仅在相机周围 32 格内生成，并遵循客户端的粒子显示选项。

高塔恶魂受击时在片段起点生成粉尘，死亡时须等到动画时间轴到达第 15 刻。
两段非循环动作均停留在末帧，布娃娃接管后不再推进时间轴或补发粉尘。
红石粉动作先切换 `v.redstone`，再请求生成粉尘。

## 已知差距

本模组不自动补齐几何中缺失的骨骼，也不解释任意模型包的控制器配置。
手动动作和外观开关由支持相应命令的宿主同步，详见[动画功能与表现](features.md)。
表达式解析通过不能证明求值与其他 YSM 实现一致。

## 许可

TouhouLittleMaid 的 `geckolib3/` 与 `molang/` 为 MIT，见 `META-INF/LICENSE-TouhouLittleMaid.txt`。
高塔恶魂包的 `ysm.json` 声明 CC BY-NC-SA 4.0，分发时保留作者信息。
其他模型按各自的授权条件处理。
