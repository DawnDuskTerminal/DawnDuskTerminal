# 接入新的 YSM 模型

[返回动画运行时总览](README.md)

## 1. 确定接入方式

| 目标 | 从何处开始 |
|---|---|
| 为已有宿主替换原件 | 按绑定类中的路径覆盖资源，核对片段、骨骼与挂点，保留实体注册。 |
| 让已有宿主临时使用另一模型 | 按[模型包切换](model-packs.md#模型包切换)选择内置包或客户端资源包。 |
| 为新生物接入模型 | 先整理资源，再注册实体、实现行为并注册客户端渲染器。 |

以下以森林游侠为例，Java 路径以 `src/main/java/com/dawnduskterminal/` 为起点。
本模组读取约定的 Bedrock 几何、动画和贴图，不是任意 YSM 压缩包的通用导入器。
不要假定所有表达式、控制器或扩展功能都与官方 YSM 一致。
放置资源不会自动注册生物、实现技能或建立死亡物理骨架。

## 2. 建立原件与部署路径的对应关系

保留作者原件及授权说明，复制文件时可以更改部署文件名，不改写文件内容。
不要重新序列化 JSON、转换换行符、重编码 PNG 或离线转换动画。
先核对几何版本 `1.12.0`、骨骼层级、枢轴、贴图尺寸、动画片段和表达式所需的绑定。

请将 `FOREST_RANGER_SRC` 设为仓库外的作者原件目录的绝对路径。
该目录须直接包含下表左列的四份文件。
右列路径相对于 `src/main/resources/assets/dawnduskterminal/ysm/forest_ranger/`。

| 原件 | 正式资源 |
|---|---|
| `forest_ranger.json` | `models/main.json` |
| `main.animation.json` | `animations/main.animation.json` |
| `arm.animation.json` | `animations/arm.animation.json` |
| `forest_ranger.png` | `textures/main.png` |

在仓库根目录逐对比较原件和部署文件，例如：

```bash
src="${FOREST_RANGER_SRC:?请指定作者原件目录}"
dst=src/main/resources/assets/dawnduskterminal/ysm/forest_ranger
cmp "$src/forest_ranger.json" "$dst/models/main.json"
cmp "$src/main.animation.json" "$dst/animations/main.animation.json"
cmp "$src/arm.animation.json" "$dst/animations/arm.animation.json"
cmp "$src/forest_ranger.png" "$dst/textures/main.png"
```

每次比较均应返回零，变体和额外文件也须按实际映射核对。
共享动画或贴图时记录引用来源，不能仅按实体名推断文件是否齐全。
参见[当前的文件布局](runtime.md#当前的文件布局)。

## 3. 确定实体尺寸、能力与状态

为已有实体替换兼容资源时，在资源包中沿用原命名空间和路径覆盖文件即可。
这种情况无须重复注册或修改游戏逻辑。
若骨骼或片段约定不同，应在宿主代码中适配，而不是修改作者原件。
新增生物时，参照 `modules/creature/` 下的以下实现。

1. 在 `content/ForestRanger` 中查看公开的 `ID`、实体类型、刷怪蛋、属性与生成条件。
   游侠的碰撞箱宽 0.6 格、高 1.8 格，眼高 1.62 格，与客户端显示缩放分别设置。
2. 在 `registry/CreatureRegistry` 中核对 `touch()`、属性事件和生成条件事件。
   `DawnDuskTerminal` 的构造函数通过 `CreatureRegistry.register(modBus)` 接入注册流程。
3. 在 `entity/ForestRangerEntity` 中追踪 AI、装备、技能和外观选择。
   Java 负责实现生物能力、保存持久状态，并通过网络将服务端判定的状态同步至客户端。
   优先复用现有实体同步数据，不能以本地动画事件代替服务端伤害或物品消耗判定。

## 4. 绑定资源并注册渲染器

### 双端绑定与同步

1. 在 `modules/ysm/` 为实体建立一个 `<实体名>Ysm` 类，不引用客户端类型。
   标准三份原件使用 `public static final YsmModel MAIN = new YsmModel(内容类.ID, YsmModel.Lighting.NORMAL);`。
   有变体、共享贴图或多份动画时，参照 `ForestRangerYsm` 或 `ExpowheelYsm` 显式指定资源与缩放。
   共享文件直接引用原绑定，不复制原件，也不为缺少 `ysm.json` 的内置模型补写元数据。
2. 将该类的 `MAIN` 加入 `YsmModel.Defaults.BY_ID` 的 `List.of`，每个包 ID 只注册一次。
   变体保留在同一绑定类中，不作为同名包再次注册。
3. 实体实现 `modules.ysm.YsmPackUser`，以自身类定义同步字段，在父类初始化后定义空快照。
   以下取自游侠的接入方式，新增实体时须替换类名与默认绑定。

```java
private static final EntityDataAccessor<CompoundTag> DATA_YSM =
        SynchedEntityData.defineId(ForestRangerEntity.class, EntityDataSerializers.COMPOUND_TAG);

@Override
protected void defineSynchedData(SynchedEntityData.Builder builder) {
    super.defineSynchedData(builder);
    builder.define(DATA_YSM, new CompoundTag());
}

@Override
public EntityDataAccessor<CompoundTag> ysmData() {
    return DATA_YSM;
}

@Override
public YsmModel defaultYsmModel() {
    return ForestRangerYsm.appearance(getAppearance().ordinal());
}
```

已有 `defineSynchedData` 时保留其他字段，只增补 `DATA_YSM` 的定义。
单一外观直接返回绑定类的 `MAIN`，实体构造函数照常调用 `super(type, level)`，不读取客户端文件。
父类已实现同步时，参照 `GhasbigailEntity` 复用字段，只重写 `defaultYsmModel()`。
统一命令按接口筛选目标，无须逐实体注册命令。

### 客户端渲染

1. 参照 `modules/creature/client/ForestRangerRenderer`，让 `Animatable` 继承 `YsmAnimatable<实体类>`。
   构造函数只调用 `super(entity)`，由基类解析同步选择和默认绑定。
2. `mainClip(event)` 按状态返回片段名，没有主动作时可返回 `null`。
   用 `mainLoop(clip)` 指定循环方式，宿主专用骨骼操作应在 `overridden()` 为真时跳过。
3. 生物的 `Renderer` 继承 `YsmEntityRenderer`，用 `super(context, Animatable::new)` 绑定实例工厂。
   游侠的比例 `0.7F` 已由绑定提供，不在 `scaleOf` 中重复相乘。
   试验模块的投掷物参照 `Experiment057BladeRenderer` 使用 `YsmProjectileRenderer`。
4. 在 `onRegisterRenderers` 中用 `event.registerEntityRenderer` 绑定实体类型与 `Renderer::new`。
   在 `client/DdtClient` 中将该方法注册为 `EntityRenderersEvent.RegisterRenderers` 的监听器。

默认绑定随游侠的同步外观变化时，基类重建实例。
第二、第三外观优先采用各自的片段，缺失时依次查找基础动画和手部动画。
这不是文件名推断规则，详见[森林游侠的外观变体](model-packs.md#森林游侠的外观变体)。

## 5. 核对手部动作与装备定位

动作决定手臂姿态，挂点决定物品的位置，两者须分别检查。
`YsmHandAnimations` 按物品、标签、类别和使用动作匹配片段。
游侠原件含 `hold_mainhand:fishing`，挥击则用 `swing:fishing_rod` 和 `swing_offhand:fishing_rod`。
鱼竿类别优先匹配 `fishing_rod`，仅主副手持物层缺少该类别时才回退到 `fishing`。
不能将两者在全部动作中互换。

检查 `RightHandLocator` 和 `LeftHandLocator` 的父骨、朝向与显隐。
游侠蓄力时用 `YsmEntityRenderer.prepareHeldItemPose` 取得持弓变换，再由 `ForestRangerBowPose.align` 对齐。
其他装备需要单独核对绘制层，不能由手部片段推断盔甲或技能特效已经接入。
参见[手持物品](features.md#手持物品)。

恶果持块是专用适配，不是通用的占位体删除规则。
`YsmPacks.buildGeometry` 仅检查 `dawnduskterminal:ysm/ghastfruity/models/held_block.json` 的首套几何。
在 `Root_spin_M` 上，只有原点为 `[-8,-12,-28]` 且尺寸为 `[16,16,16]` 的立方体才匹配。
构建网格前仅从内存中移除唯一匹配项，未匹配时不处理，匹配多项时记录警告并全部保留。
`GhastFruityRenderer` 另行绘制实际方块，不移除整根骨骼，也不改写源文件。

## 6. 按需接入死亡布娃娃

次级运动和 `death` 片段不提供布娃娃碰撞或遗体同步。
需要物理遗体时，按[扩展生物与引擎](../../modules/ragdoll/README.md#扩展生物与引擎)核对双端。
替换已有模型也要检查分段绑定、外观编号、手部挂点与活体末帧交接。

## 7. 验收与排错

1. 完成逐字节比较后，运行 `./gradlew animationCheckTest animationCheck`。
   先按[校验](model-packs.md#校验)定位失败文件、片段和表达式，再检查 `YsmBinding` 与 `FnBinding`。
   将新绑定加入 `tools/animcheck/YsmModelTest`，核对 `YsmPackResourceTests` 的资源断言。
   扩充 `TowerGhastAnimationTests` 的宿主列表，用 `./gradlew runGameTestServer` 验证命令与同步。
2. 运行 `./gradlew runClient`，在测试世界生成实体，从正面和侧面检查比例、碰撞箱、转头与俯仰。
   依次检查静止、行走、受击、死亡及各变体，再按[命令示例](model-packs.md#模型包切换)检查五项操作。
   使用第二个客户端检查晚加入、缺包回退、补齐资源后重载及重复请求。
3. 分别检查双手持物、挂点隐藏、连续挥击、蓄力、放箭、取消和再次蓄力。
   对照移动中的双臂、头部和并行层，检查暂停恢复、视听事件及其他客户端看到的状态。
4. 若已接入布娃娃，分别检查服务端与本地求解时的真实死亡、装备、姿态交接和消散。
   记录实际验证过的外观与状态，未覆盖的情形应单独列出。

只有阴影、局部静止或持物偏移时，按[症状对照表](model-packs.md#症状对照表)逐层定位。
离线解析与服务端 GameTest 均不能替代画面验收。
