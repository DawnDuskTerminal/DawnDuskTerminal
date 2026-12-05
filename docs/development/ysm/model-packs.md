# YSM 模型包与导入校验

[返回动画运行时总览](README.md)

## 森林游侠的外观变体

游侠在生成时随机选定基础外观或第二外观，并将外观序号同步至客户端、写入存档。
客户端收到不同的外观序号后，会重建动画实例和控制器。
第二外观使用独立的几何与贴图，并按变体、基础动画、手部动画的顺序合并片段。
同名片段优先使用前一份文件，缺失的片段由后续文件补齐。
第二外观覆盖 `use_mainhand`、`ladder_stillness` 和整个 `parallel0` 层。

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

目录式模型包必须满足以下约束。

| 约束 | 违反时的症状 |
|---|---|
| 主文件必须名为 `main`：`models/main.json`、`animations/main.animation.json` | 缺失时改用排序第一的文件 |
| 模型包按顺序合并 `main`、`arm` 与 `extra` | 其他兼容层需要对应的宿主控制器 |
| 几何的 `format_version` 必须是 `1.12.0` | 加载时报 `几何文件版本 X 不被支持`，实体仅显示影子 |

若回退时选到其他文件，主状态机与并行层将不能正常工作。

现存唯一的包是 `ysm/tower_ghast`（测试恶魂 591）。

加载点是 `client/animation/YsmPacks`：`ResourceManager` → `Converter` / `RawGeometryTree` / `GeoBuilder`
得到几何，`JsonAnimationUtils` 得到动画，两者都按文件缓存在 `GeckoLibCache` 里。
F3+T 或切换资源包时，`client/animation/YsmEntityReload` 使缓存整体失效，后续加载重新合并动画文件。
已显示的实体在下一帧重建控制器，以识别新增或移除的片段。
渲染器按几何对象分别缓存 native 网格，两种外观交替出现时可复用各自的网格。
提交发生异常时，渲染器关闭该网格、移出缓存，并回退到 Java 渲染路径。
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

   所有实现 `client/animation/YsmPackUser` 的实体都接受这三条命令（目前是高塔恶魂与大恶魂）。
3. 检查效果，按 [校验](#校验) 与 [症状对照表](#症状对照表) 排查。

这条路能用到的东西是**模型包里自己声明的**那些：几何、贴图、主片段、`extra_animation` 的手动动作、
`extra_animation_buttons` 的外观开关。
显示比例取自包里 `ysm.json` 的 `height_scale`。

不写代码的边界：主动画选哪个片段仍由实体的 Java 状态机决定（`TowerGhastEntity.mainAnimation`，
片名固定为 `idle` / `walk` / `run` / `attacked` / `death`）。
模型包若不给这些片名，就只会停在一个姿势上。

### 路线 B：改代码，换掉默认包或接一个新生物

1. 放包（同上）。
2. 换默认包：改 `modules/creature/client/TowerGhastRenderer.PACK` 那一行常量；
   大恶魂在 `modules/creature/client/GhastEliteRenderer`。
3. 接一个新生物：写一个 `YsmAnimatable` 子类（构造时给出模型包，实现 `mainClip()` 返回当前该播的片段名，
   返回 `null` 表示没有主动画），再写一个 `YsmEntityRenderer` 子类（按需覆写 `scaleOf`、
   `getRenderType`、`suppressDeathRotation`），最后在 `EntityRenderersEvent.RegisterRenderers` 里注册。
   `pre_parallel0..7` 与 `parallel0..7` 的循环控制器由基类按「片段存在才注册」自动接上。
4. 补绑定：模型用到 `ysm.*` / `fn.*` 里没有的名字时补在 `client/animation/YsmBinding` / `FnBinding`。
   **缺绑定不会报错**，只会让那条表达式整条失效（表现为某个通道不动），所以第 5 步不能省。
5. 按 [校验](#校验) 一节验证模型。

### 新实体的计划与验收

- 对照测试恶魂 591，先核对模型原件、YSM 元数据、显示比例、碰撞箱和眼高。
  素材缺少元数据时，应在实施计划中明确这些参数。
- 核对模型的头部骨骼和手部挂点，确认哪些片段控制头部朝向、手指姿势及物品显隐。
  生物模型在动画求值后将俯仰角与相对身体的偏航角叠加到标准 `Head` 骨骼。
  下次求值前恢复动画姿势，同一刻重复渲染时只计入一次视线偏移。
- 通用手部控制器沿用车万女仆的控制器顺序。
  主动作之后依次处理副手持物、主手持物、挥手和使用物品，再执行并行层。
  手部片段依次按物品 ID、标签、类别和使用动作匹配。
  普通层只覆盖片段写入的骨骼通道。
  拉弓时应同时检查主层的移动或受击、使用层的双臂姿势、并行层的耳部动作和头部转向。
  放箭或中断使用后，持弓手应恢复持弓姿势，下一次蓄力从起始姿势开始。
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
输入规则与诊断说明见 [动画校验工具](../../../tools/animcheck/README.md)。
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
`SynchedEntityData` 上，`client/animation/YsmPackUser` 是它们的公共接口。
