# AGENTS.md

本文件面向在本仓库中工作的 AI 与协作者，提供最短的上手路径与必须遵守的硬约束。

玩家的使用说明位于 `README.md`。

开发的详细说明位于 `docs/`。

模组的世界观与内容设定见 `docs/设定/README.md`。

## 项目

本项目是一个 Minecraft 1.21.1 NeoForge 模组。

该模组新增「晨昏线」维度，世界被一条线划分为昼侧与夜侧。

太阳高度由坐标在该线法向上的投影决定，并且不随时间变化。

维度的地形与群系是这样得到的：将原版主世界的世界生成移植到本模组的命名空间，再用调色板群系源替换方块。

模组标识 `mod_id` 为 `dawnduskterminal`。

主类为 `com.dawnduskterminal.DawnDuskTerminal`。

Java 版本为 Java 21。

构建使用 NeoForge 21.1.252 与 ModDevGradle，版本号写在 `gradle.properties` 中。

## 目录

`src/main/java/com/dawnduskterminal/` 存放代码。

`src/main/resources/assets/dawnduskterminal/` 存放贴图、模型、语言文件与音效。

`src/main/resources/data/dawnduskterminal/` 存放维度、群系、地形、战利品、配方与进度。

`tools/` 存放世界生成移植与校验所用的 Python 脚本。

`docs/` 存放开发文档。

### 包结构

内容类放在 `com/dawnduskterminal/modules/<模块>/` 下，便于按模块检索。

`modules/` 与 `mixin/`、`gametest/`、`world/`、`client/` 等机制目录同级。

机制目录不搬进 `modules/`：`mixin/` 按被改的目标类归属，`gametest/` 按被测对象命名，`world/` 存放世界生成机制。

九个内容模块按创造模式物品栏的分组划分，目录职责如下表所示。
`modules/ysm/` 是跨内容模块的适配目录，不新增创造模式物品栏分组。
该目录只存放每个宿主的绑定类、`YsmModel` 与 `YsmPackUser`，实体和渲染器仍归原内容模块。

| 模块 | 目录内容 |
|---|---|
| `experiment/` | `content/`、`block/`、`item/`、`entity/`、`inventory/`、`network/`、`particle/`、`world/`、`client/` |
| `food/` | 可疑蛋糕：`block/`、`item/`、`content/` |
| `machine/` | 塔木机器：`block/`、`block/entity/`、`content/`、`inventory/`、`world/`、`client/` |
| `equipment/` | 装备：`item/`、`entity/`、`client/`、`network/` 与三层材料注册表 |
| `terrain/` | 地形与植被：`content/`、`block/`、`block/entity/`、`item/`、`entity/`、`ore/`、`world/`、`client/` |
| `material/` | 材料与苍穹船：`content/`、`item/`、`entity/`、`client/`、`world/` |
| `trophy/` | 奖杯、画与游侠雕像：`content/`、`item/`、`entity/`、`client/`、`registry/` |
| `creature/` | 生物与刷怪蛋：`content/`、`entity/`、`item/`、`client/`、`network/` |
| `portal/` | 传送门：`block/`、`logic/`、`content/`、`client/` |

仍留在机制目录的内容：六瓶药水与它们的物品表在 `registry/ModPotions`；方块标签在 `registry/ModBlockTags`；
跨模块的世界生成机制留在 `world/`，动画运行时、native 网格内核与维度级视觉效果留在 `client/`。
跨模块复用的颜色字面量放在 `common/ModColors`。

归属按三条规则判定。

1. 编号优先。`Experiment0xx` 一律进 `modules/experiment/`，即使它是一台机器、一件武器或一丛植物。
2. 无编号的内容按用途归入模块。
3. 跨模块共享的基础设施留在 `client/`、`registry/` 与 `world/` 等机制目录，并保持 public。

模块内类数不超过 12 时扁平放置；超过 12 时再按 `block/`、`item/`、`entity/`、`registry/`、`client/` 分层。

搬迁包名时 `dawnduskterminal.mixins.json` 不必改动，因为它的 `package` 固定为 `com.dawnduskterminal.mixin`。

## 构建与运行

构建命令为 `./gradlew build`，产物输出到 `build/libs/`。

客户端运行命令为 `./gradlew runClient`。

服务端运行命令为 `./gradlew runServer`。

数据生成命令为 `./gradlew runData`，输出到 `src/generated/resources`。

`./gradlew runGameTestServer` 用于运行游戏测试服务端。

格式化命令为 `./gradlew spotlessApply`，检查命令为 `./gradlew spotlessCheck`。
格式化命令与钩子安装详见 `docs/development/build.md` 的「格式化」一节。

`gradlew` 必须保持可执行位，因为 CI 在 Linux 上运行，权限位一旦丢失，构建将直接失败。

### 单一产物

最终用户只需要取得 `build/libs/dawnduskterminal-<version>.jar` 这一个文件。

该 jar 中同时包含以下两项内容。

| 内容 | 位置 |
|---|---|
| 5 个平台的 native 网格内核 | `native/` 下五个平台目录，见下文 |
| c2me（JarJar 嵌套） | `META-INF/jars/` 与 `META-INF/jarjar/metadata.json` |

本机构建即可得到全平台单文件。
`buildNative` 使用 Zig 交叉编译，因此在任何宿主上执行 `./gradlew build`，都会把 5 个 native 一并打包进 jar。

构建流程分为四个步骤。

1. `installZig` 自动下载 Zig 到 Gradle 用户目录下的 `ddt-zig/<version>`（默认 `~/.gradle/ddt-zig/`）。
   无需预装编译器，下载包经官方 SHA-256 校验。
   工具链与其缓存均保留在工程目录之外。
   工程目录带有 DSH 沙盒遗留的目录权限项，Zig 在其中创建编译临时目录会被拒绝（`cache: manifest_create AccessDenied`）；
   同一份二进制放在用户目录下则工作正常。
2. `buildNative` 依次编译上面五个目标，产物输出到 `build/native/<target>/`。
3. `./gradlew build` 的 `processResources` 任务把 `build/native` 下的全部目录打进 jar。
4. `release.yml` 校验 5 个 `ddt_native` 均存在，缺少任意一个即直接失败。

`ddt_native` 是通用的网格变换内核，它只接收顶点区间、矩阵与法线取反标志，不认识实体与方块。
五个目录分别是 `native/windows-x86_64`、`native/linux-x86_64`、`native/linux-aarch64`、
`native/macos-x86_64` 与 `native/macos-aarch64`。

`NativeGeoMesh` 负责 Bedrock 模型的摊平，`NativeMeshBatch` 负责在一帧内收集并一次完成 JNI 提交。
实体渲染器与方块渲染器共用该内核。

`-Pddt_zig_version` 用于更换 Zig 版本。
构建期若任一目标编译失败，`build` 即直接失败；
运行期若加载失败或 ABI 不匹配，则禁用 native 并回退到 Java 渲染路径；
若出现运行时错误，则熔断禁用；
若发生硬崩溃，则由崩溃标记在下次启动时作为回退保障。
相关内容见 `NativeMesh` 与 `docs/development/native.md`。

`jni_md.h` 由仓库自带：`src/main/native/win32` 供 Windows 使用，`src/main/native/posix` 供 Linux 与 macOS 使用。

Windows DLL 使用 Zig 的 mingw 目标构建，只依赖 UCRT 与 `kernel32.dll`，不得依赖 `libwinpthread-1.dll`。

c2me 由 `patchC2me` 从 `c2me_version` 所指定的 Modrinth Maven 坐标解析后嵌入 jar，默认保留官方全部模块。
专用服务器的固定种子对照实验已经验证：官方 c2me 与不安装 c2me 时，地形高度、群系与流体指纹逐字节一致；
开发环境中出现的 15 列差异是 dev classpath 组合造成的假阳性，因此不得据此移除模块。

不得使用 ModDevGradle 的 `jarJar` 配置嵌入 c2me，因为本地补丁 jar 在配置期无法解析。
当前做法是手动编写 `META-INF/jarjar/metadata.json`，并让 `jar` 任务把补丁 jar 放入 `META-INF/jars/`。

玩家额外安装 c2me 时，由 JarJar 版本协商处理；
已通过“内置加外部同版本”的实际测试，确认可以正常启动、正常生成地形与正常停服。

c2me 本体采用 MIT 许可证，嵌套 jar 中保留 `LICENSE-MIT.txt`。
`c2me-opts-accel-opencl` 为 All Rights Reserved，且未打进产物。
官方 1.21.1 OpenCL devbuild 同样为 ARR，要求 Java 25，并且只能外挂安装，因此不得内置，也不得随产物分发。

不得在 `README.md` 等面向使用者的文件中写入本机独有的环境信息。

## 暮色森林

运行时必须安装暮色森林 1.21.1。

构建期从 CurseMaven 拉取 `curse.maven:the-twilight-forest-227639:7797302`，该过程需要联网。

暮色森林自身的 modmaven 已于 2024-07-06 停止更新，1.21.1 所使用的 4.8.3345 在该源上仅有空目录。

暮色森林是必装依赖，Java 代码直接 `import twilightforest.*` 引用它的类型。
注册项取 `TFEntities`、`TFBlocks`、`TFSounds` 等常量，方法直接调用。
编译期检查优先：暮色森林升级导致类名或签名变化时，构建直接失败，而不是运行期悄悄降级。

因此构建期必须有该 jar（`build.gradle` 的 `compileOnly`，来自 CurseMaven，需要联网）。

只有编译期没有常量的数据 ID 仍写成字符串。
包括 `data/` 下的战利品表、配方、标签与群系，以及 Java 里引用的方块标签、群系标签、配置特征与结构 id。
这些由数据包定义，类型化不了。

## Bedrock 动画运行时

本模组不再依赖 GeckoLib。
动画运行时是仓库自带的一份 Molang 版 GeckoLib 分支，位于
`src/main/java/com/dawnduskterminal/geckolib3/` 与 `com/dawnduskterminal/molang/`，来源是
TouhouLittleMaid（MIT），说明及与上游的差异见 `docs/development/ysm/runtime.md`。
它是一个普通库：不需要玩家安装任何前置，
也不在 `neoforge.mods.toml` 里声明依赖。

内置模型按实体部署到 `assets/dawnduskterminal/ysm/<包名>/`，作者原件须逐字节保留。
常规路径为 `models/main.json`、`animations/main.animation.json` 和 `textures/main.png`。
变体与手部动画放在同一包内，共享资源直接引用原绑定或原资源位置，不复制文件。
内置模型不强制提供 `ysm.json`，高塔恶魂包的元数据声明了手动动作和外观开关。

每个宿主在 `modules/ysm/` 中建立一个双端共用的绑定类，集中指定资源、变体、缩放与光照。
在 `YsmModel.Defaults.BY_ID` 中注册该类的 `MAIN`，同一包的变体不重复注册。
实体实现 `YsmPackUser`，通过 `ysmData()` 提供同步字段，通过 `defaultYsmModel()` 返回当前默认绑定。
接入步骤见[模型接入指南](docs/development/ysm/model-integration.md)。

运行时解析几何与动画，Molang 表达式逐帧求值，因此 `ysm.first_order` / `second_order`、`ysm.bone_rot`、
`ysm.bone_pivot_abs`、`ysm.perlin_noise` 与 `timeline` 语句程序都按 YSM 的语义真正执行；
不存在离线转换步骤，也不存在会被静默丢掉的片段。

生物渲染器继承 `YsmEntityRenderer`，其 `YsmAnimatable` 子类调用 `super(entity)` 并选择默认主动画。
试验模块的投掷物复用 `YsmProjectileRenderer`，模型包解析与通用动画运行时仍位于 `client/animation/`。
十个宿主统一使用权限等级 2 的 `/ddt ysm` 子命令 `pack`、`action`、`stop`、`roaming` 与 `reset`。
资源合并、命令示例与同步边界见[模型包与校验](docs/development/ysm/model-packs.md)。

`YsmBinding` 与 `FnBinding` 是 `ysm.*` / `fn.*` 两张表。
模型用到表里没有的名字时，解析会把那一整条表达式当成 0（表现为某个通道不动），
因此新增模型时应先运行 `docs/development/ysm/model-packs.md` 所述的离线校验。

`ysm.play_sound` 与 `ysm.particle` 由客户端处理。
适用范围见[时间轴音效与粒子](docs/development/ysm/runtime.md#时间轴音效与粒子)。

## 代码约定

新增恶魂系生物必须复用 `GhastKin` 的同族免伤与 `GhastDeflect` 的射弹反射机制。
继承原版 `Ghast` 的生物自动加入同族，使用其他基类的恶魂须实现 `GhastKin.Member`。
射弹加入世界前应当设置发射者，撞击时须经过 NeoForge 的 `ProjectileImpactEvent`。
自定义伤害与爆炸须保留来源，以便识别同族。
泪滴直接穿过同族，其他同族攻击射弹统一反射，不得为每种恶魂重复注册反射监听器。
新增恶魂时须扩充 `GhastKinTests` 的交叉测试。

每个注册类别对应一个 `ModXxx` 类，并使用 `DeferredRegister`。
模块内的注册类放在 `modules/<模块>/registry/`，跨模块共享的留在 `registry/`。

对应的注册必须在 `DawnDuskTerminal` 构造函数中调用 `register(modBus)` 完成。

资源 ID 一律使用 `DawnDuskTerminal.id(path)` 生成。

包名固定为 `com.dawnduskterminal`。

每个 `modules/<模块>/content/<X>` 内容类都要声明 `public static final String ID`，其值为内容的注册名。
注册名一律由它拼出来：`ID`、`ID + "_plate"`、`ID + "_spawn_egg"`、`"potted_" + ID`，
注册调用不得分散使用字面量。`ID` 必须公开，以供数据包、游戏测试或其他模块引用。
两处共用一个注册名的（如 `ModScorchingTwilight.ID`）由内容类直接引用，不复制字面量。

一文件注册多件互不相关的内容时没有统一 ID，这类集合类列在 `src/test/java/com/dawnduskterminal/common/ContentIdTest.java`
的例外表里，新增例外须在该处写明理由。检查由 `./gradlew contentIdCheck` 执行，已挂在 `check` 上。

## 世界生成约定

维度 `dimension/chrono.json` 使用 `dawnduskterminal:palette` 群系源。

晨昏线维度使用本模组命名空间下的群系，定义位于 `worldgen/biome/` 下。

现阶段允许使用原版与暮色森林的群系内容作为占位，后续逐个替换为本模组的自有群系内容。
占位来源不决定最终设计，也不要求自有群系保持来源群系的地形、植被、环境或刷怪配置。

替换占位内容时，优先保留已有群系注册 ID。
需要删除或重命名 ID 时，必须单独评估存档兼容与引用迁移。

`PaletteBiomeSource` 当前使用原版气候参数预设、晨昏线温度映射与追加气候点选择群系。
原版选点结果再映射到模组群系，流程见 `docs/architecture.md` 的「群系源」一节。

`data/dawnduskterminal/tags/worldgen/biome/palette_biomes.json` 列出群系源使用的模组群系。

需要使用模组方块调色板的原版特征，必须引用对应的模组移植版本。
直接复用的暮色森林特征允许保留 `twilightforest:` 引用，后续可按自有群系设计移除或替换。
本模组新增的特征使用 `dawnduskterminal:` 命名空间。
所有特征引用必须真实存在。

数据包无法覆盖的硬编码部分由 `mixin/` 中的补丁接管，详见 `docs/reference/worldgen/implementation.md`。

## 硬约束与常见问题

`noise_settings/chrono.json` 的 `default_fluid` 必须是 `dawnduskterminal:portal_fluid`。
有多个 mixin 依靠它识别维度。

`AquiferTests` 与 `WorldgenTests` 断言地形、流体与矿脉均使用模组调色板。

feature 引用与 `neoforge:remove_features` 中的 ID 必须真实存在，否则注册表加载将失败，整个存档无法启动。

在 1.21.1 中，密度函数 JSON 字段是 `argument`，不是 `input`。

GameTest 空模板的 `size` 必须是整数列表，不得使用整数数组。
默认模板为 16×16×16，大实体与长距离建造测试使用 32×32×32 的 `ddt_large`。
区块生成停滞超过 15 秒时，`mixin/GameTestChunkWaitMixin` 明确判定失败并推进后续批次；
期限按停滞计，服务端每进图一个区块即重置。
不得跳过实体刻准备条件，也不得以强行放行为测试通过依据。
详见 `docs/development/testing.md` 的「已知的失败与卡死」一节。

天光被烘焙进区块，因此修改天光后老存档需要重新计算。

修改世界生成后，建议删除 `run/<端>/world` 并重新生成。

## 测试

测试命令为 `./gradlew runGameTestServer`。

测试覆盖世界生成、传送门形状、流体反应、霜层与半透明面剔除。

详见 `docs/development/testing.md`。

## 提交

提交说明使用中文。

格式为 `type(scope): 中文说明`，其中 subject 占一行，句末不加句号。

正文仅在需要携带 subject 无法容纳的信息时才添加。

提交前代码须已通过 `spotlessCheck`。
`geckolib3/` 与 `molang/` 是上游代码，不参与格式化，也不得对其做纯排版改动。
提交后必须等待对应 CI 全部完成并通过；若有检查失败，修复后重新提交并等待 CI 全部通过。

## 分支与协作

推送前必须先执行 `git fetch origin`，并将当前分支 rebase 到最新的 `origin/main`。

冲突必须自行解决完毕后再推送，禁止推送带冲突标记的提交。

不得使用 merge 提交同步主干，以保持线性历史。

## 文档

`docs/README.md` 为文档索引。

`docs/architecture.md` 为架构总览。

`docs/modules/README.md` 为模块索引，各模块的 `README.md` 链接其注册与实现说明。

`docs/reference/README.md` 索引世界生成、传送门、雨天与合成等跨模块专题。

`docs/development/README.md` 索引构建、测试、配置与 Bedrock / YSM 动画运行时。

`docs/设定/README.md` 索引主要设定与恶魂支线。

文档正文一句一行：句子写完即换行，不得把整段写成一行。
每行不超过 120 列（中文计 2 列，与 palantir 的 `ColumnLimit` 一致）。
超宽时改写为短句或列表，不要在逗号处硬断。
`docs/` 下每份 Markdown 文档不得超过 300 行，标题、空行、表格和代码块均计入。
超限时按主题拆入子目录，由目录内的 `README.md` 提供专题链接。
详见 `docs/README.md` 的「书写规范」。

项目内全部中文内容（文档、代码注释、提交说明、玩家说明）一律使用书面语。
表述须严肃，语法须规范，不得出现口语、白话、方言与网络用语，不得使用成分残缺的句子。

物品解释文必须由人类撰写，录入时须保留作者原文。
