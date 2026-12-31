# AGENTS.md

## 项目与导航

本项目是 Minecraft 1.21.1 的 NeoForge 模组，使用 Java 21 与 ModDevGradle。
模组标识为 `dawnduskterminal`，版本以 `gradle.properties` 为准。
晨昏线维度的太阳高度由坐标在晨昏线法向上的投影决定，不随时间变化。

- [玩家说明](README.md)介绍玩法，[设定索引](docs/设定/README.md)收录世界观与恶魂支线。
- [文档索引](docs/README.md)列出书写规范，[架构总览](docs/architecture.md)说明各机制的关系。
- [模块索引](docs/modules/README.md)说明内容归属，[专题索引](docs/reference/README.md)收录跨模块规则。
- [开发索引](docs/development/README.md)汇集构建、测试、配置与动画运行时说明。

Java 源码位于 `src/main/java/com/dawnduskterminal/`，根包固定为 `com.dawnduskterminal`。
`src/main/resources/` 下的 `assets/dawnduskterminal/` 存放客户端资源，`data/dawnduskterminal/` 存放数据包。
世界生成移植与校验脚本位于 `tools/`。

## 常用命令

| 命令 | 用途 |
|---|---|
| `./gradlew build` | 构建 `build/libs/dawnduskterminal-<version>.jar` |
| `./gradlew runClient`、`./gradlew runServer` | 分别启动客户端与服务端 |
| `./gradlew runData` | 将生成的数据写入 `src/generated/resources/` |
| `./gradlew runGameTestServer` | 启动游戏测试服务端 |
| `./gradlew contentIdCheck` | 检查内容注册名规范，此项也纳入 `check` |
| `./gradlew spotlessApply`、`./gradlew spotlessCheck` | 分别执行格式化与格式检查 |

`gradlew` 必须保留可执行位，以保证 Linux CI 能够运行。
环境配置、依赖坐标、格式化钩子与发布流程见[构建指南](docs/development/build.md)。

## 构建与分发边界

运行时必须安装暮色森林 1.21.1，构建期须联网从 CurseMaven 取得对应依赖。
Java 代码直接引用暮色森林提供的类型与常量，直接调用其方法，使不兼容的升级在编译期失败。
仅无编译期常量的数据标识可使用字符串，例如数据包中的标签、配置特征与结构标识。

模组只分发一个 jar，其中必须同时包含五个平台的原生网格内核与 JarJar 嵌套的 c2me。
各构建宿主均须通过 Zig 交叉编译全部目标，任一目标编译失败或产物缺失时均不得发布。
Zig 下载包须通过官方 SHA-256 校验，工具链与缓存须置于工程目录之外。
JNI 平台头文件使用仓库自带版本，Windows DLL 只能依赖 UCRT 与 `kernel32.dll`，不得依赖 `libwinpthread-1.dll`。
原生内核只处理网格变换，不得引入实体或方块逻辑。
加载失败、ABI 不匹配或运行时错误均须禁用原生路径并回退至 Java，硬崩溃后须在下次启动时回退。
平台清单、打包目录与故障处理见[原生网格内核](docs/development/native.md)。

从 Modrinth Maven 解析指定版本的官方 c2me，逐字节保留原包、全部模块、嵌套元数据与 `LICENSE-MIT.txt`。
不得依据开发环境类路径造成的地形差异移除模块。
不得使用 ModDevGradle 的 `jarJar` 配置嵌入 c2me。
须自行生成 `META-INF/jarjar/metadata.json`，将原包放入 `META-INF/jars/`，由 JarJar 协商外部安装的版本。
`c2me-opts-accel-opencl` 采用 All Rights Reserved 许可，只能由用户另行安装，不得内置或随产物分发。

## 内容归属与建包规则

内容放在 `modules/<模块>/` 下，按以下顺序判定归属。

1. `Experiment0xx` 等编号内容一律归入 `experiment/`，即使其用途是机器、武器或植物。
2. 无编号内容按创造模式物品栏分组与用途归入[对应模块](docs/modules/README.md)。
3. 跨模块共享的基础设施保留在与 `modules/` 同级的机制目录中，并保持公开可用。

模块内不超过 12 个类时采用扁平布局，超过后再按 `block/`、`item/`、`entity/`、`registry/`、`client/` 等职责分层。
跨模块共用的药水表、物品表与方块标签留在机制目录，共用颜色字面量放在 `common/`。
`world/` 存放世界生成机制，`client/` 存放动画运行时、原生网格内核与维度级视觉效果。
`gametest/` 中的测试按被测对象命名。

顶层 `mixin/` 只放跨模块补丁，模块专属补丁放在 `modules/<模块>/mixin/`。
各补丁配置独立声明 `package`，模块配置使用 `com.dawnduskterminal.modules.<模块>.mixin`。
须在 `neoforge.mods.toml` 中登记独立的 `dawnduskterminal.<模块>.mixins.json`。

### 编号内容

`experiment/` 按编号聚合，除内容入口外，同一编号至少有两个专属实现时才建立 `eNNN/`。
否则沿用原有分层，共用实现不计入数量且留在原目录，注册表留在 `experiment/registry/`。
编号目录下的内容入口、客户端与网络实现分别放在 `content/`、`client/` 与 `network/`。
其余专属实现放在编号目录根部，或按职责划分子包。
仅无特殊行为且无外部 Java 代码依赖其注册字段的编号物品可免设独立内容类。
此类物品由 `experiment/registry/ExperimentCatalog.java` 按三位编号生成注册名。
清单按升序登记 001 至 114，物品栏末尾的 115 直接引用暮色森林的物品。

### 生物与渲染

`creature/` 按功能划分，各功能目录保留 `content/` 与 `client/`，注册表与跨宿主共用机制留在原处。

- `surface/` 负责弦、液面异常与沙人，弦与液面异常的移动规则仅在包内共享。
- `virtualimage/` 负责虚像及其动作录制与回放。
- `ranger/` 负责森林游侠的实体、契约、交易、攀爬、菜单与背包界面。
- `livingarmor/` 负责活盔甲的实体、配装与活体渲染。
- `goblinknight/` 负责测试哥布林593的实体与渲染。
- `mosquito/` 负责蚊子的实体、自然生成与渲染。
- `ghast/` 负责恶魂族实体、专用 AI、射弹、同族免伤、射弹反射与无人机场域。

游侠活体渲染及持弓时的左手与弓弦对齐归入 `ranger/client/`，遗体姿态交接留在 `creature/client/`。
`ghast/network/` 负责泪滴视觉状态同步，`ghast/client/` 负责活体渲染、母体音效与泪滴粒子。
恶果与无人机共用活体渲染器，遗体仅在客户端模拟与绘制。
活体与遗体共用的恶果持块实现、恶魂史莱姆及其幼体的头部模型与纹理选择归入 `ghast/client/model/`。

新增恶魂须复用 `GhastKin` 的同族免伤与 `GhastDeflect` 的反射机制，并扩充 `GhastKinTests` 的交叉测试。
继承原版 `Ghast` 的生物自动加入同族，使用其他基类的恶魂须实现 `GhastKin.Member`。
射弹加入世界前须设置发射者，撞击时须经过 NeoForge 的 `ProjectileImpactEvent`。
自定义伤害与爆炸须保留来源，泪滴直接穿过同族，其他同族攻击射弹统一反射。
不得为每种恶魂重复注册反射监听器。

## 注册与资源

每个注册类别须使用独立的 `XxxRegistry` 类与 `DeferredRegister`。
模块注册类放在 `modules/<模块>/registry/`，跨模块共享的注册类留在顶层 `registry/`。
须在主类 `com.dawnduskterminal.DawnDuskTerminal` 的构造函数中调用 `register(modBus)` 完成注册。
资源标识一律使用 `DawnDuskTerminal.id(path)` 生成。

各模块 `content/` 下的内容类（含 `eNNN/content/`）须声明 `public static final String ID`，值为注册名。
注册调用须直接引用该常量或据此拼接名称，例如 `ID + "_plate"`、`ID + "_spawn_egg"`、`"potted_" + ID`。
共用注册名时直接引用对应内容类的常量，罐装物品等组合名称也不得复制字面量。
单个文件注册多件无关内容且无统一标识时，须在以下检查文件的例外表中登记并说明理由：
`src/test/java/com/dawnduskterminal/common/ContentIdTest.java`。

## Bedrock 动画与 YSM

使用仓库内置的 Molang 动画运行时，不要求玩家安装 GeckoLib，也不得在模组元数据中声明该依赖。
内置模型按包放在 `assets/dawnduskterminal/ysm/<包名>/`，作者原件须逐字节保留。
变体与手部动画放在同一包内，共享资源直接引用原绑定或原位置，不复制文件。
内置包不强制提供 `ysm.json`。

`modules/ysm/` 只存放各宿主的双端共用绑定，不新增物品栏分组，实体与渲染器仍归原模块。
每个宿主集中指定资源、变体、缩放与光照，仅在 `YsmModel.Defaults.BY_ID` 注册 `MAIN`，同包变体不得重复注册。
实体须实现 `YsmPackUser`，通过 `ysmData()` 提供同步数据，通过 `defaultYsmModel()` 返回当前默认绑定。
生物渲染器继承 `YsmEntityRenderer`，其 `YsmAnimatable` 子类须调用 `super(entity)` 并选择默认主动画。
试验模块的投掷物复用 `YsmProjectileRenderer`，模型包解析与通用运行时留在 `client/animation/`。
接入步骤见[模型接入指南](docs/development/ysm/model-integration.md)。

各宿主统一使用权限等级 2 的 `/ddt ysm` 命令，新增模型应先执行[模型包离线校验](docs/development/ysm/model-packs.md)。
几何与动画须在运行时解析，Molang 表达式须逐帧求值，不得以离线转换替代或静默丢弃表达式片段。
时间轴音效与粒子由客户端处理，语义与适用范围见[运行时说明](docs/development/ysm/runtime.md)。

## 世界生成与测试

`dimension/chrono.json` 必须使用 `dawnduskterminal:palette` 群系源。
维度使用本模组命名空间下的群系，定义放在 `worldgen/biome/`，使用清单见 `tags/worldgen/biome/palette_biomes.json`。
允许使用原版与暮色森林内容占位，自有群系无须沿用来源群系的地形、植被、环境或刷怪配置。
替换占位内容时优先保留注册标识，删除或重命名前必须单独评估存档兼容与引用迁移。

需要模组方块调色板的原版特征必须引用模组移植版本，直接复用的暮色森林特征可保留 `twilightforest:` 引用。
新增特征使用 `dawnduskterminal:` 命名空间，所有特征引用与 `neoforge:remove_features` 中的标识必须真实存在。
`noise_settings/chrono.json` 的 `default_fluid` 必须是 `dawnduskterminal:unstable_liquid`，多个补丁据此识别维度。
在 1.21.1 中，密度函数使用 `argument`，不得写成 `input`。
数据包无法覆盖的硬编码逻辑由补丁接管，见[世界生成实现](docs/reference/worldgen/implementation.md)。

地形、流体与矿脉须通过模组调色板断言，修改天光后须为旧存档重新计算天光。
日常校验 `tools/port_overworld_worldgen.py` 时须加 `--check`，重建操作仅限可丢弃的隔离副本。
修改世界生成后，建议在新世界中验证。
GameTest 空模板的 `size` 必须使用整数列表，不得使用整数数组。
默认模板为 16×16×16，大实体与长距离建造测试使用 32×32×32 的 `ddt_large`。
仅对本模组注册的测试，区块生成停滞超过 15 秒须判定失败并推进后续批次。
测试所在的服务端世界每加载一个区块即重置计时，不得跳过实体刻准备条件或强行判定通过。
故障排查见[测试指南](docs/development/testing.md)。

## 提交、分支与文档

`geckolib3/`、`molang/` 与 `frostfleee/` 均为上游代码，已排除在格式化范围之外，不得进行纯排版改动。
提交前必须通过 `spotlessCheck`。
提交后必须等待对应 CI 全部完成并通过；若有检查失败，修复后重新提交并等待 CI 全部通过。
提交说明使用中文，主题行格式为 `type(scope): 中文说明`，独占一行，句末不加句号。
仅当主题行无法容纳必要信息时才添加正文。
推送前须先执行 `git fetch origin`，再将当前分支变基至最新的 `origin/main`。
须自行解决全部冲突后再推送，不得推送含冲突标记的提交，不得使用合并提交同步主干。

项目内全部中文内容须使用严肃、规范、完整的书面语，包括文档、代码注释、提交说明与玩家说明。
物品解释文必须由人类撰写，录入时须保留作者原文。
不得使用口语、白话、方言、网络用语或成分残缺的句子。
不得在 `README.md` 等面向使用者的文件中写入本机独有的环境信息。
文档正文只写职责、注册名与行为，不写类路径、字段名与方法名，实现细节以代码为准。
规则与参数集中在所属专题维护，索引只概述职责并链接原文，详见[书写规范](docs/README.md#书写规范)。
正文一句一行，每行不超过 120 列，中文计两列；超宽时改写为短句或列表，不在逗号处硬断。
`docs/` 下每份 Markdown 文档不得超过 300 行，标题、空行、表格与代码块均计入。
超限时按主题拆入子目录，由目录内的 `README.md` 提供专题链接。
