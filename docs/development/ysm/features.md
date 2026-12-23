# YSM 动画功能与表现

[返回动画运行时总览](README.md)

## 布条与次级运动

布条、发丝与触须可在并行层使用 `ysm.first_order`、`ysm.second_order` 等滤波函数。
同一动画实例中的同名滤波器共享状态。
普通通道随动画求值推进，短循环指令按事件时刻推进，同刻重复读取不会再次积分。
弹簧频率由表达式指定，`render.ribbon_speed` 缩放积分步长。
时间与骨骼重叠的处理见[时钟与控制器](runtime.md#时钟与控制器)。

`ysm.bone_rot` 读取骨骼自身的旋转，而不是沿父链累加到根的旋转。
布条逐级计算父骨旋转的滞后量，使用累积旋转会重复计入身体运动。
这些视觉效果与[死亡布娃娃](../../modules/ragdoll/README.md#当前实现)的刚体求解相互独立。

## 自动主层

默认包由宿主的 `mainClip` 和 `mainLoop` 选择动作与循环方式，也可以只使用并行层。
显式换包成功后，生物按死亡、受击、冲刺和移动状态依次尝试 `death`、`attacked`、`run`、`walk`。
没有适用片段时依次尝试 `idle`、`main`，仍不匹配则不播放主层，循环方式取自片段声明。
投掷物换包后只尝试 `idle` 和 `main`，不注册生物手部层，仍可使用并行层和手动动作。
换包不会移植原宿主的专用控制器，也不会执行外部包自带的任意控制器脚本。

## 手动动作（舞蹈、待机语音动作）

使用 `/ddt ysm action <目标> <键>` 请求播放片段，使用 `/ddt ysm stop <目标>` 停止手动层。
`ysm.json` 的 `properties.extra_animation` 可声明按钮键，值以 `#` 开头的条目是配置表单。
`YsmPack.extraClip` 先在合并结果中查找同名片段，找不到时再以声明值作为别名查找。
高塔恶魂声明 `statue` 的值为 `pose`，但实际存在 `statue` 片段，因此优先播放 `statue`。
其他示例包括 `redstone`、`id1` 至 `id7` 和 `bad1` 至 `bad5`。
动作不必位于 `extra` 文件中，未声明按钮也可直接指定合并后的实际片段名。
带冒号的片段名须加引号，示例见[模型包切换](model-packs.md#模型包切换)。

实体同步动作键和递增序号，客户端在序号变化时重新请求播放，允许连续触发同名动作。
`extra` 控制器最后求值，只覆盖片段写入的通道。
解析时长为正的片段按单次动作处理，控制器完成后释放覆盖；非正时长的片段按循环处理。
语音和粒子的交付条件见[时间轴音效与粒子](runtime.md#时间轴音效与粒子)。

## 外观开关（衣物、表情、体型、形态）

目录包在 `ysm.json` 的 `properties.extra_animation_buttons[].config_forms` 中声明 Molang 变量。
高塔恶魂通过 `pre_parallel2` 等片段读取这些变量，以缩放等方式控制外观。
下表列出该包的配置范围。

| 命令里的键 | 变量 | 取值范围 | 作用 |
|---|---|---|---|
| `type` | `v.roaming.type` | 0–2 | 形态：0 娘化本体、1 恶魂、2 试验 115 |
| `size2` | `v.roaming.size2` | 0–3，步长 0.1 | 体型，0 等于 1 |
| `hat` `shoe` `hair` `tear` `shin` | `v.roaming.*` | 0/1 | 帽子、鞋子、发型、小珍珠、荧光 |
| `expe` | `v.roaming.expe` | 0–6 | 眼睛（7 种） |
| `expm` `pat` | `v.roaming.expm` `v.roaming.pat` | 0–6 / 0–7 | 嘴、胸口图案 |
| `cloth` `read` | `v.cloth` `v.read` | 0–2 / 0–1 | 换衣、脸红 |
| `mute` | `v.roaming.mute` | 0/1 | 值为 1 时仅禁止新的待机语音，不影响受击、死亡及手动语音。 |

```
/ddt ysm roaming @e[type=dawnduskterminal:tower_ghast,limit=1] hat 1
/ddt ysm roaming @e[type=dawnduskterminal:tower_ghast,limit=1] type 1
/ddt ysm roaming @e[type=dawnduskterminal:tower_ghast,limit=1] expe 3
```

默认值可由模型时间轴写入，例如高塔恶魂在 `pre_parallel2` 的零时刻将 `v.roaming.shoe` 设为 1。
服务端同步外观键值和序号，客户端在序号改变时按当前包的声明解析短名或变量名。
`YsmAnimatable.setRoaming` 将 `roaming.*` 写入结构体，将 `cloth` 和 `read` 写入顶层变量。
`pre_parallel2` 完成零时刻初始化后重新应用显式同步项，后续仍由脚本推进。
未声明的键不会写入变量，服务端也不按客户端表单的范围和步长校正数值。

## 贴图动画条

实体贴图不经过原版图集动画。
弦复用传送门流体的静止与流动贴图，均为竖向 32 帧动画条，尺寸分别为 `16×512` 与 `32×1024`。
虚像也使用流动贴图。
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

生物的动画集中存在以 `hold_`、`use_` 或 `swing` 开头的片段时，基类才注册手部控制器。
主层之后依次处理副手持物、主手持物、挥击和使用物品，再执行并行层。
手部动作遵循资源的循环声明，单次挥击可在原版挥击结束后继续播放尾段。
`YsmHeadTracking` 在动画求值后将视线偏移叠加到 `Head`，下次求值前恢复，避免同刻重复叠加。

`YsmEntityRenderer.renderHeldItems` 将主手物品挂在 `RightHandLocator`，副手物品挂在 `LeftHandLocator`。
`prepareHeldItemPose` 逐级应用挂点变换并校正物品位置和方向，再交给原版物品渲染器。
挂点不存在、挂点三轴缩放均为零或层级变换判定不可见时，不绘制该物品。
高塔恶魂包的 `BladeLocator`、`RifleLocator`、`PistolLocator` 和 `LeftWaistLocator` 不在通用绘制范围内。
换包后仍须具备相应挂点，游侠持弓校正、虚像盔甲与恶果持块等专用处理不会应用到覆盖模型。
鱼竿片段别名和游侠持弓对齐示例见[接入指南](model-integration.md#5-核对手部动作与装备定位)。

可用以下命令检查测试恶魂的主手持物。

```text
/item replace entity @e[type=dawnduskterminal:tower_ghast,limit=1] weapon minecraft:iron_sword
```
