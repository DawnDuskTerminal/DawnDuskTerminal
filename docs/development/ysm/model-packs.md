# YSM 模型包与校验

[返回动画运行时总览](README.md)

本文说明现有宿主如何选择资源、合并动画和切换目录包。
替换普通资源或新增实体请参阅[接入新的 YSM 模型](model-integration.md)。

## 森林游侠的外观变体

游侠在生成时从三种外观中随机选择一种，并将外观序号同步至客户端、写入存档。
使用默认绑定时，客户端收到不同的外观序号后会重建动画实例和控制器。
第二和第三外观各自使用独立的几何与贴图，并按变体、基础动画、手部动画的顺序合并片段。
同名片段优先使用前一份文件，缺失的片段由后续文件补齐。
第二和第三外观分别覆盖 `parallel0` 层。
基础外观只合并基础动画与手部动画，不从其他外观取用片段。
`ForestRangerYsm` 为三种外观分别将 `main`、`variant_2`、`variant_3` 排在动画列表首位。
合并结果以首份动画的位置为缓存键，不另存文件，也不逐项拼接同名片段的骨骼通道。

## 目录式 YSM 模型包

客户端在已加载的资源包中按 `assets/<命名空间>/ysm/<包名>/` 查找文件。
命中 `YsmModel.builtIn` 时，几何、动画列表与初始贴图取自绑定，资源包可按原路径覆盖文件。
内置模型无须 `ysm.json`，也不自动收录新增动画文件。
未注册的外部包按目录索引，无须增加 Java 绑定，须由各客户端安装并启用相应资源包。
完整包可参照内置 `ysm/tower_ghast/` 的元数据，推荐布局如下。

```
ysm.json                         可选元数据：properties.height_scale / width_scale / default_texture
                                 / extra_animation / extra_animation_buttons
models/main.json                 Bedrock 几何（format_version 必须是 1.12.0）
animations/main.animation.json   主状态机动画
animations/arm.animation.json    手部动画，可选
animations/extra.animation.json  附加动作，可选
textures/<名字>.png              贴图，多张时用 properties.default_texture 指定默认那张
controller/*.json                并行动画控制器，仅作分层关系的参考，运行时不读
```

索引外部包时，`YsmPacks.nameFor` 去除目录前缀和扩展名，动画还去除末尾的 `.animation`。
几何与动画分别优先使用 `main`，没有该键时各取按键排序的第一项。
若误选 `extra` 为主动画，主状态机与并行层可能缺失。
动画依次合并主文件、`arm` 和 `extra`，同名片段以先出现者为准，合并结果缓存在主文件位置。
其他文件不会自动成为新的控制器层。
外部贴图先取有效的 `properties.default_texture` 键，否则依次尝试 `main`、`ghast` 和按键排序的第一张。
没有元数据时仍可按实际片段名请求动作，但没有可供命令写入的外观开关。

`client/animation/YsmPacks` 通过 `ResourceManager` 读取文件。
几何经 `Converter`、`RawGeometryTree` 和 `GeoBuilder` 构建，动画由 `JsonAnimationUtils` 解析。
两者均按文件缓存在 `GeckoLibCache` 中。
F3+T 或切换资源包时，`client/animation/YsmEntityReload` 使缓存整体失效，后续加载重新合并动画文件。
已显示的实体在下一帧重建控制器，以识别新增或移除的片段。
渲染器按几何对象分别缓存 native 网格，各种外观交替出现时可复用各自的网格。
提交发生异常时，渲染器关闭该网格、移出缓存，并回退到 Java 渲染路径。
`NativeGeoMesh` 的 Cleaner 为未显式关闭且已不可达的网格句柄提供兜底回收。

## 模型包切换

五项命令均需权限等级 2，原先直接挂在 `/ddt` 下的换包、动作和外观入口已移除。
当前十二个 `YsmPackUser` 宿主的内置包均在 `dawnduskterminal` 命名空间下。

| 宿主来源 | 包名 |
|---|---|
| 生物 | `forest_ranger`、`ghast_elite`、`ghastfruity`、`ghasbigail`、`ghayelliupiter` |
| 生物 | `tower_ghast`、`test_ghast_592`、`goblin_knight`、`string`、`virtual_image` |
| 投掷物 | `experiment_057_blade`、`expowheel` |

以下示例要求附近有森林游侠，逐条执行并观察效果。
先将最近的游侠换成高塔恶魂包，播放声明动作并设置帽子，再停止手动层、恢复游侠并请求鱼竿挥击。

```text
/ddt ysm pack @e[type=dawnduskterminal:forest_ranger,sort=nearest,limit=1] dawnduskterminal:tower_ghast
/ddt ysm action @e[type=dawnduskterminal:forest_ranger,sort=nearest,limit=1] statue
/ddt ysm roaming @e[type=dawnduskterminal:forest_ranger,sort=nearest,limit=1] hat 1
/ddt ysm stop @e[type=dawnduskterminal:forest_ranger,sort=nearest,limit=1]
/ddt ysm reset @e[type=dawnduskterminal:forest_ranger,sort=nearest,limit=1]
/ddt ysm action @e[type=dawnduskterminal:forest_ranger,sort=nearest,limit=1] "swing:fishing_rod"
```

反馈与返回值是接受请求的宿主数，不代表客户端找到资源或实际播放成功。
混合选择器跳过非宿主，服务端只同步选择、动作、外观与序号，不向客户端传送模型文件。

### 参数与包选择

- `pack` 接受至多 256 个字符的资源 ID，可加引号，不含 `ysm/` 前缀。
  省略命名空间时先匹配本模组内置包，未命中则使用 `minecraft`，其他包须写明命名空间。
  例如 `"example:actors/scout"` 指向 `assets/example/ysm/actors/scout/`。
  命名空间和各路径段不得为空、`.` 或 `..`，其他字符须符合资源 ID 规则。
- `action` 的键至多 256 个字符，不能全为空白或包含 ISO 控制字符，含冒号时须加引号。
  包 ID 与动作键的长度均按 Java 字符串的 UTF-16 代码单元计。
- `roaming` 的键须匹配 `[a-zA-Z0-9_.+-]{1,64}`，去掉可选的 `roaming.` 前缀后不得为空。
  每个宿主最多保存 64 个不同的键，值转为 `float` 后仍须有限。
  只有当前包声明的变量才能生效，取值须参照[外观配置](features.md#外观开关衣物表情体型形态)。
- `stop` 只清除手动动作，保留包与外观。
  `reset` 等同于将包名设为 `""`，恢复宿主当前的默认变体。
  每次选包或重置都会清除旧动作与外观，即使重复选择同一包也会重建实例。
  显式指定宿主自己的包 ID 会使用该包的 `MAIN` 和通用主层，不等同于重置。

### 同步、回退与重载

`SynchedEntityData` 同步最新快照，不排队保存每次请求。
重复请求同名动作会递增序号，同一同步周期内的多次变更可能只观察到最后一次。
晚加入或首次跟踪的客户端按快照应用外观，从头请求仍保留的动作，不追赶其他客户端的进度。
单次动作在本地结束不会清空服务端的键，如需避免后来者再次播放，请显式停止。

覆盖包缺失、几何不可用或找不到贴图时，该客户端回退到宿主默认变体，不应用覆盖包的动作和外观。
补齐文件后用 F3+T 重载，或在资源已可用时重新选包。
重载后重建实例并重新应用同步外观，已消费的动作序号不会重播，未消费的最新请求仍可处理。
缺少匹配片段不等于缺包，不能据此推断会回退到默认动画。

换包不改变碰撞箱、眼高、技能或遗体物理绑定。
不同骨架之间不保证装备、持块或专用姿态匹配，详见[动画功能与表现](features.md)。

## 校验

在仓库根目录执行动画校验，无需启动客户端：

```bash
./gradlew animationCheck
```

Windows 使用 `.\gradlew.bat animationCheck`。
任务自动收集主资源集中的全部 YSM 包动画，包含变体与兼容文件。
它复用 Java 21 toolchain 与客户端编译类路径，使用运行时绑定表解析片段并严格检查表达式。
存在失败、没有输入文件或任一文件没有动画片段时，进程返回非零退出码。
输出保留逐文件诊断与总数；校验器不进入玩家 jar，也不在专用服务端 GameTest 中运行。

运行 `./gradlew animationCheckTest` 可检查退出码、诊断、控制器与内置资源绑定。
输入规则与诊断说明见 [动画校验工具](../../../tools/animcheck/README.md)。
表达式检查不能代替几何与贴图检查，离线绑定测试也不能代替客户端验收。

### 症状对照表

| 症状 | 最可能的原因 |
|---|---|
| 只有阴影 | 检查命名空间、`models/` 路径、几何版本与读取日志。 |
| 形态叠加，行走和静止均无动作 | 核对主文件键，排除误选附加动画。 |
| 模型完全静止 | 比较合并后的片段名与 `mainClip()` 的返回值。 |
| 布条、发丝或触须静止 | 检查骨骼名和表达式所需的 `ysm.*`、`fn.*` 绑定。 |
| `/ddt ysm action` 无效 | 在合并结果中查找实际片段名，再检查声明值。 |
| `/ddt ysm roaming` 无效 | 检查表单是否声明变量，以及动画是否读取该变量。 |
| 手持物位置偏移 | 核对挂点层级、`prepareHeldItemPose` 与物品自身的显示变换。 |

表达式解析成功不等于求值正确。
修改枢轴坐标、滤波器或四元数运算后，还须在客户端确认位置、稳态和旋转方向。
