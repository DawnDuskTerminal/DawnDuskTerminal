# Bedrock / YSM 动画运行时

本模组的实体用 Yes Steve Model（YSM）的 Bedrock 模型与动画，**运行时解析，不做离线转换**。
这一份说明覆盖：运行时从哪来、模型包怎么放、新增一个模型要做什么、以及目前已知的差距。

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
  改用 `walkAnimation.speed()` 与速度判断，见 `client/TowerGhastRenderer`。

## 当前的文件布局

大部分实体的模型、动画、贴图按统一布局平铺，每个实体三份文件、命名与实体一致，
内容都是模型作者的原件，逐字节不改写：

| 内容 | 位置 | 例子 |
|---|---|---|
| 几何 | `assets/dawnduskterminal/geo/<名字>.geo.json` | `geo/ghast_elite.geo.json` |
| 动画 | `assets/dawnduskterminal/animations/<名字>.animation.json` | `animations/ghast_elite.animation.json` |
| 贴图 | `assets/dawnduskterminal/textures/entity/<名字>.png` | `textures/entity/ghast_elite.png` |

按这个布局接线的实体：大恶魂、恶果（普通与持块两套几何）、弦（小型与大型两套几何加两条动画）、
森林游侠（基础与第二种两套外观）、博览轮、试验 057 飞刃、虚像。另外 `geo/ghasbigail.geo.json`
与 `geo/ghayelliupiter.geo.json` 是尚无敌事实体的备用模型，同样按原名原样放着。

虚像是唯一不按上表放贴图的实体：它直接用流体方块的 `textures/block/portal_fluid_flow.png`。
那是一张 32×1024 的 32 帧动画竖条，几何的 `texture_width/height` 写单帧 32×32，
所有 UV 都落在这一帧之内，渲染时由 `AnimatedStripTexture` 提取当前帧，模型才会跟着流体动。
它的动作不靠关键帧，而是把玩家那一套算式写进 `idle` 片段：`ysm.head_pitch`/`ysm.head_yaw` 转头，
`query.ground_speed` 与 `query.life_time` 驱动迈步，出手进度由宿主每帧写进 `v.attack`。
盔甲壳是同一批骨骼上的 `armor_*` 子骨骼，渲染分两趟，见 [架构总览](architecture.md)。

一个实体可以按状态换几何与动画：重写 `YsmAnimatable#getModelLocation` 与
`#getAnimationFileLocation`，`updateModel()` 装载的就是这两个 getter 返回的文件。
早先按构造参数装载，变体用的第二份几何永远进不了缓存，症状是「只有影子、什么都画不出来」。

外观也可以按实例随机，森林游侠就是如此：出生时在基础外观与第二种外观之间随机定格一次，
选择的序号写进同步数据与存档，读取口是 `ForestRangerEntity#getAppearance`。
客户端收到新的外观序号后，会按该外观重新创建动画实例和控制器。
第二种外观的几何多一条尾巴，动画文件则只包含作者改动过的那几段
（`use_mainhand`、`ladder_stillness` 与并行层 `parallel0`）。
`YsmPacks.mergeAnimationFiles` 先出现者优先，因此变体文件排在 `forest_ranger` 之前合并：
同名片段取变体的那一份，未被变体包含的片段默认读取 `forest_ranger`，并行的 `parallel0` 由变体整体替换。

唯一的目录式布局是 `ysm/tower_ghast/`：那是一个完整的 YSM 角色包，
对应测试实体「测试恶魂 591」，后续会整体删除，因此保留 `ysm.json` + `models/main.json` 的结构。

## 动画状态的生命周期

每个实体通过非持久化附件 `client_animation` 持有自己的动画实例。
渲染器不保存实体索引，实体与动画之间的循环引用可以一同回收。
附件记录所属渲染器；渲染器重建或模型包切换时替换动画实例。
该附件不写入存档，不同步至服务端，也不在死亡时复制。
生物渲染结束后清除父类的临时动画引用，避免渲染器继续持有实体及其世界。

## 模型包怎么放（目录式 YSM 包）

一个 YSM 模型包**不改写任何文件**，放在 `assets/dawnduskterminal/ysm/<包名>/`：

```
ysm.json                         包元数据：properties.height_scale / width_scale / default_texture
                                 / extra_animation / extra_animation_buttons
models/main.json                 Bedrock 几何（format_version 必须是 1.12.0）
animations/main.animation.json   主状态机动画
animations/extra.animation.json  手动动作（舞蹈、待机语音动作），可选
textures/<名字>.png              贴图，多张时用 properties.default_texture 指定默认那张
controller/*.json                并行动画控制器，仅作分层关系的参考，运行时不读
```

三条硬约束，违反任何一条的症状都不会好看：

| 约束 | 违反时的症状 |
|---|---|
| 主文件必须叫 `main`：`models/main.json`、`animations/main.animation.json` | 找不到会退回「排序第一」 |

退回「排序第一」时通常选到别的东西，于是主状态机与并行层全落空。
| 模型包合并 `main`、`arm` 与 `extra` 动画文件 | `tlm` 与 `tac` 兼容层需要对应的宿主控制器 |
| 几何的 `format_version` 必须是 `1.12.0` | 加载时报 `几何文件版本 X 不被支持`，实体只剩影子 |

现存唯一的包是 `ysm/tower_ghast`（测试恶魂 591）。

加载点是 `client/animation/YsmPacks`：`ResourceManager` → `Converter` / `RawGeometryTree` / `GeoBuilder`
得到几何，`JsonAnimationUtils` 得到动画，两者都按文件缓存在 `GeckoLibCache` 里。
F3+T 或切换资源包时，`client/animation/YsmEntityReload` 使缓存整体失效，后续加载重新合并动画文件。
已显示的实体在下一帧重新创建控制器，以识别新增或移除的片段。
实体渲染器按几何对象身份缓存 native 网格：同一只渲染器服务的多份几何（游侠的两种外观、
弦的大小两型）各自建表一次，外观交替出现时不重建。
渲染提交发生 native 异常时关闭该份网格并移出缓存，回退至 Java 渲染路径。
`NativeGeoMesh` 的 Cleaner 为未显式关闭且已不可达的网格句柄提供兜底回收。

## 导入一个新模型

### 路线 A：不写代码，用资源包 + `/ddt pack`（推荐先试这个）

1. 把模型包复制成 `assets/<命名空间>/ysm/<包名>/` 的目录结构，塞进一个资源包（或直接改仓库）。
   命名空间随你，用 `mypack` 就放在 `assets/mypack/ysm/<包名>/`。
2. 进游戏，让实体换成这个包：

   ```
   /ddt pack @e[type=dawnduskterminal:tower_ghast,limit=1] mypack:my_model
   /ddt pack @e[type=dawnduskterminal:ghast_elite,limit=1] mypack:my_model
   ```

   建议总是写成 `命名空间:包名`；
   只写路径会按 `minecraft` 解析，等于去 `assets/minecraft/ysm/` 找。
   空串回默认包。
   F3+T 会重新扫描资源包，换文件不必重启游戏。

   所有实现 `entity/YsmPackUser` 的实体都接受这三条命令（目前是高塔恶魂与大恶魂）。
3. 看效果，按下一节的校验与症状表排查。

这条路能用到的东西是**模型包里自己声明的**那些：几何、贴图、主片段、`extra_animation` 的手动动作、
`extra_animation_buttons` 的外观开关。
显示比例取自包里 `ysm.json` 的 `height_scale`。

不写代码的边界：主动画选哪个片段仍由实体的 Java 状态机决定（`TowerGhastEntity.mainAnimation`，
片名固定为 `idle` / `walk` / `run` / `attacked` / `death`）。
模型包若不给这些片名，就只会停在一个姿势上。

### 路线 B：改代码，换掉默认包或接一个新生物

1. 放包（同上）。
2. 换默认包：改 `client/TowerGhastRenderer.PACK` 那一行常量；
   大恶魂在 `client/GhastEliteRenderer`。
3. 接一个新生物：写一个 `YsmAnimatable` 子类（构造时给出模型包，实现 `mainClip()` 返回当前该播的片段名，
   返回 `null` 表示没有主动画），再写一个 `YsmEntityRenderer` 子类（按需覆写 `scaleOf`、
   `getRenderType`、`suppressDeathRotation`），最后在 `EntityRenderersEvent.RegisterRenderers` 里注册。
   `pre_parallel0..7` 与 `parallel0..7` 的循环控制器由基类按「片段存在才注册」自动接上。
4. 补绑定：模型用到 `ysm.*` / `fn.*` 里没有的名字时补在 `client/animation/YsmBinding` / `FnBinding`。
   **缺绑定不会报错**，只会让那条表达式整条失效（表现为某个通道不动），所以第 5 步不能省。
5. 校验，见下一节。

### 新实体的计划与验收

- 对照测试恶魂 591，先核对模型原件、YSM 元数据、显示比例、碰撞箱和眼高。
  素材缺少元数据时，应在实施计划中明确这些参数。
- 核对模型的头部骨骼和手部挂点，确认哪些片段控制头部朝向、手指姿势及物品显隐。
  生物模型在动画求值后将俯仰角与相对身体的偏航角叠加到标准 `Head` 骨骼。
  下一次求值前先恢复动画姿势，同一游戏刻内重复渲染时，视线偏移只计入一次。
- 生物模型的通用手部控制器沿用车万女仆的控制器顺序。
  主动作之后依次处理副手持物、主手持物、挥手和使用物品，再执行并行层。
  普通层只覆盖片段写入的骨骼通道。
  手部条件片段依次按物品 ID、物品标签、物品类别和使用动作匹配。
  拉弓时应同时检查主层的移动或受击、使用层的双臂姿势和并行层的耳部动作。
  放箭或中断使用后，持弓手应恢复对应的持弓姿势，下一次蓄力从起始姿势开始。
- 在客户端从正面和侧面检查实体转身、向侧面及高低处注视、静止持物和动作中的握持位置。
  持物测试应覆盖主手、副手和挂点隐藏。
  远程实体还应核对蓄力、放箭、取消蓄力和飞行粒子。
- 记录实际核对的状态。
  动画解析校验和服务端 GameTest 无法验证画面中的骨骼变换。

### 模型包想用上现成的自定义能力，需要这样声明

| 能力 | 模型包里要有的东西 |
|---|---|
| 手动动作（`/ddt action`） | `extra.animation.json` 里以动作名命名的片段，且 `ysm.json` 声明同名键 |
| 外观开关（`/ddt roaming`） | `ysm.json` 的 `extra_animation_buttons[].config_forms` 声明变量 |
| 手持物品 | 几何里有 `RightHandLocator` / `LeftHandLocator` 骨骼 |
| 形态切换 | 像高塔恶魂那样用 `pre_parallel2` 里的 `v.roaming.type` 与顶层骨骼的 scale 做互斥显示 |

两条补注：

- 外观开关的变量可以是 `v.roaming.*`，也可以是顶层 `v.*`；动画里用「缩放 = 变量」实现显隐。
- 手动动作的键要同时出现在 `ysm.json` 的 `extra_animation` 与片段名里，缺一处就不生效。

## 校验

在仓库根目录执行动画校验，无需启动客户端：

```bash
./gradlew animationCheck
```

Windows 使用 `.\gradlew.bat animationCheck`。
任务自动收集主资源集中的普通动画及全部 YSM 包动画，包含兼容文件。
它复用 Java 21 toolchain 与客户端编译类路径，使用运行时绑定表解析片段并严格检查表达式。
存在失败、没有输入文件或任一文件没有动画片段时，进程返回非零退出码。
输出保留逐文件诊断与总数；校验器不进入玩家 jar，也不在专用服务端 GameTest 中运行。

运行 `./gradlew animationCheckTest` 可检查退出码与诊断的回归场景。
输入规则与诊断说明见 [动画校验工具](../tools/animcheck/README.md)。
本工具不验证几何、贴图或渲染效果，不能替代资源结构检查与客户端验收。

### 症状对照表

| 症状 | 最可能的原因 |
|---|---|
| 只有一圈阴影，看不到模型 | 包路径不对（日志里有 `没有 models/*.json（目录 assets/…）`），或几何版本不是 1.12.0 |
| 所有形态叠加显示、走与站都没动作 | 主文件没被认出来 |
| 模型能显示但完全不动 | 动画文件的键名对不上（`main` / `extra`），或片段名与 `mainClip()` 期望的不一致 |
| 某一块（布条、发丝、触手）不动 | 那条表达式用了没绑定的 `ysm.*` / `fn.*` 名字，整条表达式被跳过 |
| `/ddt action` 没反应 | 键不在 `extra_animation` 里，或片段不在 `main` / `extra` 中 |
| `/ddt roaming` 没反应 | 包没声明那个变量（日志里有 `没有声明外观开关`），或动画里没有用它控制缩放 |
| 手里的物品飘在旁边 | 模型的手部 Locator 位置与约定不同，需要改 `YsmEntityRenderer.renderInHand` 的偏移 |

表达式**解析**成功不等于**求值**正确：`ysm.bone_pivot_abs` 的符号、滤波器的稳态、四元数的手性这类问题
只能在客户端里看。
修改这些之后必须实机确认一次。

## 布条与次级运动

布条、发丝、触手这类次级运动全部由 `ysm.first_order` / `ysm.second_order` 写进模型包的
`parallel0`（物理层）。
它们按**渲染帧**积分，步长是帧间隔，与 YSM 的 `PhysicsManager` 一致；
弹簧频率写在表达式里（高塔恶魂的布条是 2 至 2.5 Hz），`render.ribbon_speed` 只缩放步长。

`ysm.bone_rot` 取骨骼自己的旋转（与 YSM 一致），**不要**改成累积到根的旋转：布条每级写的是
`second_order(父) - 父` 的滞后量，累积输入会把整条身体链的旋转也算进去，四级下来布条会卷成一团。

## 手动动作（舞蹈、待机语音动作）

模型包把这些动作放在单独的 `animations/extra.animation.json` 里，由 `ysm.json` 的
`properties.extra_animation` 声明按钮键。
`YsmPacks` 将 `main`、`arm` 与 `extra` 合并，并以主文件路径缓存结果，供控制器按片段名查找。

触发方式：`/ddt action <目标> <键>`，键取模型包声明的按钮名（高塔恶魂是 `id1`–`id7`、`bad1`–`bad5`、
`statue`）。
实体把「键 + 递增序号」同步到客户端，客户端看到序号变化就播一次，播完回主状态机。
`extra` 控制器最后注册、名字不是 `parallel_`，因此它会覆盖主动画与并行层。

## 外观开关（衣物、表情、体型、形态）

模型包用 `ysm.json` 的 `properties.extra_animation_buttons[].config_forms` 声明一批 Molang 变量，
再用 `pre_parallel2` 里「缩放 = 变量」的写法决定部件是否显示。
高塔恶魂声明了这些：

| 命令里的键 | 变量 | 取值范围 | 作用 |
|---|---|---|---|
| `type` | `v.roaming.type` | 0–2 | 形态：0 娘化本体、1 恶魂、2 试验 115 |
| `size2` | `v.roaming.size2` | 0–3，步长 0.1 | 体型，0 等于 1 |
| `hat` `shoe` `hair` `tear` `shin` | `v.roaming.*` | 0/1 | 帽子、鞋子、发型、小珍珠、荧光 |
| `expe` | `v.roaming.expe` | 0–6 | 眼睛（7 种） |
| `expm` `pat` | `v.roaming.expm` `pat` | 0–6 / 0–7 | 嘴、胸口图案 |
| `cloth` `read` | `v.cloth` `v.read` | 0–2 / 0–1 | 换衣、脸红 |
| `mute` | `v.roaming.mute` | 0/1 | 静音（音效未接，暂无效） |

```
/ddt roaming @e[type=dawnduskterminal:tower_ghast,limit=1] hat 1
/ddt roaming @e[type=dawnduskterminal:tower_ghast,limit=1] type 1
/ddt roaming @e[type=dawnduskterminal:tower_ghast,limit=1] expe 3
```

不预置默认值：YSM 里未初始化的变量就是 0，因此默认是「不带配饰、形态 0、表情 0」。
变量写在 Molang 的 scoped 存储里（`YsmAnimatable.setRoaming`），`roaming.*` 走结构体，
`cloth` / `read` 是顶层变量。

## 模型包切换

模型包 id 同步在实体上，渲染器发现 id 变了就重建动画实例（模型、动画、物理状态都挂在实例上）。

```
/ddt pack @e[type=dawnduskterminal:tower_ghast,limit=1] dawnduskterminal:ghast_elite
/ddt pack @e[type=dawnduskterminal:tower_ghast,limit=1] ""
```

第二个命令把 `id` 用引号写成空串即回到默认包。
目前只有测试恶魂 591（`tower_ghast`）支持换包：其余实体按统一布局固定三份文件，
渲染器不再读包 id，`/ddt pack` 对它们无效。

换包后的重建由 `YsmEntityRenderer.requestedPack` 负责：模型包 id 变了就丢弃旧的动画实例（模型、动画、
物理状态都挂在实例上），下一帧用新包重建。
三份同步数据（包 id、外观开关、动作）定义在实体的
`SynchedEntityData` 上，`entity/YsmPackUser` 是它们的公共接口。

## 贴图动画条

实体贴图不经过原版图集动画。
弦的两张贴图均为竖向 32 帧动画条，尺寸分别为 `16x512` 与 `32x1024`。
几何声明的 `texture_height` 仅包含一帧，因此渲染时必须提取当前帧。

`client/animation/AnimatedStripTexture` 将当前帧上传至单帧大小的动态贴图。
帧间隔读取自 `.mcmeta` 的 `animation.frametime`，最小值为一 tick。
元数据缺失或不可读时，仍按每 tick 一帧播放，不回退为静态贴图。

缓存持有源图，纹理管理器持有动态纹理及其目标图。
资源重载时在渲染线程关闭源图，并通过纹理管理器释放动态纹理及目标图。
单帧贴图或加载失败时返回原始贴图位置，同一资源代次内不重复加载。
加载中途失败时回收尚未移交的资源；重载清除全部缓存，后续访问时允许重试。

`./gradlew animatedStripTextureCheck` 检查图像释放、失败缓存、异常回收与重载后重试。
该检查不执行 GPU 上传，不能替代客户端中弦的动画与连续十次 F3+T 验收。

## 手持物品

模型包的 `RightHandLocator` / `LeftHandLocator` 骨骼用来挂手上的物品，`YsmEntityRenderer.renderHeldItems`
在模型渲染完之后按这两条骨骼的矩阵画原版物品渲染。
骨骼缩放到 0（模型包隐藏部件的做法）时不画。

高塔恶魂的包里还有 `BladeLocator`、`RifleLocator`、`PistolLocator`、`LeftWaistLocator` 等，
那是给拔刀剑、TACZ 之类模组用的，本模组暂不接。

测试：`/item replace entity @e[type=dawnduskterminal:tower_ghast,limit=1] weapon minecraft:iron_sword`。

## 已知差距

| 差距 | 影响 | 恢复方式 |
|---|---|---|
| `ysm.play_sound` 等四个函数是空实现 | 模型包的音效与粒子不播放 | 接事件转发 |
| `v.roaming.*` 由宿主维护，恒为默认值 | `extra_animation` 一类开关不起作用 | 需要模型包选择界面，目前没有 |
| 模型包里 YSM 自己的补充骨骼（`Breast`、`LongHair` 之类）不存在 | 用到它们的通道为空 | 只有补几何才能实现 |

## 许可

TouhouLittleMaid 的 `geckolib3/` 与 `molang/` 为 MIT，见 `META-INF/LICENSE-TouhouLittleMaid.txt`。
几何与动画的数据来自模型包作者（CC BY-NC-SA 4.0），随模组分发时保留 `ysm.json` 里的作者信息。
