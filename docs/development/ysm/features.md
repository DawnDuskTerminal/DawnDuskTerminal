# YSM 动画功能与表现

[返回动画运行时总览](README.md)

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
`YsmPacks` 把 `main` 与 `extra` 合并成一份挂在主文件的位置上，
因此控制器按片段名就能找到它们。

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
