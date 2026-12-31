# 环境、构建与发布

[返回开发与构建](README.md)

## 环境

项目使用 JDK 21 与 Minecraft 1.21.1，NeoForge 和 ModDevGradle 版本由构建配置管理。
构建必须使用仓库的 `gradlew`，保留其 100755 可执行权限。
依赖下载需要联网；不得将本机缓存、JDK 或代理的绝对路径写入公共文档。

## 暮色森林依赖

运行时必须安装暮色森林 1.21.1。
构建期由 CurseMaven 解析 `curse.maven:the-twilight-forest-227639:7797302`，对应 4.8.3345。
暮色森林的 modmaven 自 2024-07-06 起停止更新，该版本在此源中只有空目录。
构建仅对 `curse.maven` 组使用 CurseMaven，编译与开发运行均自动解析依赖，无需在 `libs/` 放置 jar。
Java 代码直接引用暮色森林的类型与常量，签名变化须在编译期暴露。
只有数据包定义、没有编译期常量的 ID 使用字符串。

## Bedrock 动画运行时

模组自带来自 TouhouLittleMaid（MIT）的 `geckolib3/` 与 `molang/`，不要求外部 GeckoLib 前置。
模型布局、作者原件保护、绑定表、资源重载与新增模型步骤统一见 [动画运行时](ysm/README.md)。
离线表达式检查执行 `./gradlew animationCheck`，不能替代客户端的模型和贴图验收。

## 开发用的客户端模组

`runClient` 通过 `clientDevMods` 加载 JEI、拼音搜索、Xaero 两种地图、Jade、Chunky、Zume。
其他开发模组为 Tweakerge、MaFgLib、AppleSkin、BoccHUD 与 OpenYSM。
Jade 为模仿者提供可选的名称提示集成，因此同时列为编译期依赖。
这些客户端模组均不进入玩家产物，也不进入服务端、数据生成或 GameTest 的运行类路径。
版本统一在 `gradle.properties` 中维护。

| 来源 | 模组 |
|---|---|
| 官方 Maven | JEI、Xaero |
| CurseMaven | 拼音搜索、OpenYSM 非官方 NeoForge 移植 |
| Modrinth Maven | 其余开发模组 |

挂载须经运行任务自身的 classpath provider 注入。
不能改为工程级 `runtimeOnly`，否则会影响其他运行目标。
`additionalRuntimeClasspathConfiguration` 仅写入 legacy classpath，不能保证 FML 识别模组。
直接修改 run 的 `classpath` 会被执行时的 provider 覆盖。

Chunky 的 `chunky_version` 使用 NeoForge 文件 ID，不能仅按多个加载器共用的版本号解析。
两种 Xaero 地图的 POM 都通过版本范围引入 XaeroLib。
`clientDevMods` 使用 `xaero_lib_version` 固定兼容版本，避免查询 Maven 版本列表。
升级地图时需同时核对两个 POM 的 XaeroLib 版本范围。
JEI 的 `mezz_config` 是内嵌模组。
Modrinth POM 不携带依赖，Tweakerge 与 BoccHUD 的 MaFgLib 前置须在 `clientDevMods` 显式声明。
Voxy、MiniHUD 与 Tweakeroo 没有适用的 1.21.1 NeoForge 构建，不由项目自动挂载。

OpenYSM 使用 CurseForge 的第三方移植，不能当作官方 NeoForge 产物。
其分叉 GeckoLib 与本项目包名不同，可同时加载以比较原始模型效果。
它的可选模组 mixin 不构成本项目的兼容承诺。

## 构建与运行

在仓库根目录执行命令。
首次构建需要下载并反编译 Minecraft，首次运行 `runServer` 还需下载额外资源。

| 命令 | 作用与目录 |
|---|---|
| `./gradlew build` | 生成 `build/libs/dawnduskterminal-<version>.jar` |
| `./gradlew runClient` | 开发客户端，目录 `run/client` |
| `./gradlew runServer` | 开发服务端，目录 `run/server` |
| `./gradlew runData` | 数据生成，目录 `run/data`，产出 `src/generated/resources` |
| `./gradlew runGameTestServer` | 默认游戏测试，目录 `run/gametest` |

本模组只分发一个 jar，其中包含[五个平台的原生网格内核](native.md#五平台单文件构建)和[内嵌 c2me](#c2me-分发约束)。
资源改动若被判为 `UP-TO-DATE`，须检查最终 jar 内的实际内容，不能只依据任务状态验收。
测试命名空间、模板和场地清理见 [游戏内测试](testing.md#游戏内测试)。

### 依赖校验

`gradle/verification-metadata.xml` 校验依赖 SHA-256，包含暮色森林与 c2me。
升级或新增依赖后执行以下命令。

```bash
./gradlew --write-verification-metadata sha256 compileJava
./gradlew --write-verification-metadata sha256 dependencies --configuration neoFormRuntimeDependenciesCompileClasspath
```

命令会重写元数据，提交时只保留必要的 component 变更，避免无关排序或缩进差异。
NeoForm 依赖元数据及 LWJGL native 包按平台变化，须补齐 Linux、Windows 与 macOS 所需校验值。
不能以关闭依赖校验绕过缺失的哈希。

## 服务器会话隔离

正常停服并排空区块任务后，清除服务端晨昏线快照与两类恶魂的容量缓存。
若仍有待处理任务，或无法确认任务状态，则保留快照并拒绝启动下一会话。
此时必须重启游戏或服务端进程，不得通过清空快照继续使用同一进程。

`./gradlew serverSessionCheck serverSessionFailureCheck` 在独立 JVM 中检查清理与异常保护。
这些检查已纳入 `build`，预期的故障注入会输出错误日志，但检查本身应正常退出。
同一客户端的跨世界切换仍须单独验证，不能以这些检查代替。

`./gradlew contentIdCheck` 检查每个内容模块的内容定义都声明公开的内容标识。
一文件注册多件互不相关内容的集合类可记入例外表，理由写在该处。

## 格式化

Spotless 使用 palantir-java-format，规则为 120 列、4 空格缩进，并移除未使用的 import。
Spotless 排除 `geckolib3/`、`molang/` 与 `frostfleee/` 三处上游代码，不得对其进行纯排版修改。

```bash
./gradlew spotlessApply
./gradlew spotlessCheck
```

`spotlessCheck` 已挂入 `check`，未格式化的代码会阻止 `build`。
Markdown 不由 Spotless 处理，规范见 [文档书写规范](../README.md#书写规范)。

### 提交前自动格式化

每个工作副本安装一次仓库钩子。

```bash
git config core.hooksPath .githooks
```

`.githooks/pre-commit` 仅在暂存 Java 文件时执行 `spotlessApply`，并重新暂存相关文件。
格式化失败时中止提交；不应通过绕过钩子替代 `spotlessCheck`。
提交使用中文约定式说明，格式为 `type(scope): 中文说明`，subject 单行且无句末句号。
推送前执行 `git fetch origin`，将当前分支 rebase 到最新 `origin/main` 并解决冲突，不创建同步用 merge 提交。

## VS Code 的 Gradle 任务

Gradle 扩展使用的 daemon JRE 与编译用 Java toolchain 是两项配置。
若提示 `Cannot find a Java installation ... languageVersion=21`，先确认 `JAVA_HOME` 指向 JDK 21。
`org.gradle.java.installations.fromEnv=JAVA_HOME` 允许 Gradle 探测该位置。
`foojay-resolver-convention` 在找不到工具链时尝试下载。
本机可通过 `java.import.gradle.java.home` 配置扩展 JRE，`.vscode/` 不进入版本库。

Java 不读取 `HTTP_PROXY`。
代理须在用户级 `~/.gradle/gradle.properties` 配置 `systemProp.http.proxyHost`、`systemProp.http.proxyPort`。
HTTPS 使用对应的 `systemProp.https.proxyHost` 与 `systemProp.https.proxyPort`。
排除地址使用 `systemProp.http.nonProxyHosts`，端口按实际代理填写。

### runClient 启动失败

先读取 Gradle 错误，区分工具链、wrapper 下载与 native 构建失败。
当前 wrapper 为 Gradle 8.14.8；升级时须确认发行版可下载、缓存可用，并保留下载超时与重试配置。
`installZig` 与 `buildNative` 位于 `processResources` 上游，失败会阻止客户端任务启动。
Zig 下载恢复与交叉编译约束见 [native 网格内核](native.md#native-网格内核)。

### 客户端原生内存不足

若客户端直接退出、没有 Minecraft 崩溃报告，检查 `run/client/hs_err_pid*.log`。
以下诊断表示 JVM 原生内存分配失败，不应当作模组 Java 异常处理。

```text
There is insufficient memory for the Java Runtime Environment to continue.
Native memory allocation (malloc) failed to allocate ... Error detail: Chunk::new
```

Windows 提交上限受物理内存与页面文件共同限制，Java 堆之外还需要 JIT、线程栈和直接缓冲空间。
开发客户端默认限制为 `-Xmx6G`、`-XX:MaxMetaspaceSize=1G`。
其余限制为 `-XX:ReservedCodeCacheSize=256m` 与 `-XX:MaxDirectMemorySize=1G`。
堆上限可用 `-Pddt_client_heap=4G` 调整，不能只扩大堆而耗尽系统提交余量。
页面文件宜交给系统管理，或按工作负载提供充足空间，例如 8 至 16 GB。
直接缓冲上限使相关耗尽表现为可诊断的 `OutOfMemoryError`，native 网格批量提交本身复用缓冲。

## 指令

`/ddt` 管理命令需要权限等级 2。
`/ddt line` 与 `/ddt tp <param>` 的参数和传送行为见 [传送门命令](../reference/portal.md#命令)。
结构件目录 `/ddt pieces` 的参数及修改流程见 [改件流程](../reference/worldgen/mining-hut-templates.md#改件流程)。
模型包命令见 [模型包切换](ysm/model-packs.md#模型包切换)。

## 移植脚本

**警告：** `tools/port_overworld_worldgen.py` 默认先删除其负责的生成目录，再重新写入资源。
日常校验须使用 `--check`，重新移植仅可在可丢弃的隔离副本中进行。
完整说明见[世界生成移植与实现](../reference/worldgen/implementation.md)。

| 脚本 | 职责 |
|---|---|
| `tools/port_overworld_worldgen.py` | 从 Gradle 缓存客户端 jar 抽取主世界生成并改写命名空间 |
| `tools/port_tf_biomes.py` | 移植暮色森林群系、保留洞穴雕刻并重映射特征 |
| `tools/port_tf_spawns.py` | 清掉原版刷怪条目（蝙蝠除外）并按群系对应关系并入暮色森林的刷怪表 |
| `tools/check_tf_biomes.py` | 检查 JSON、原版特征残留及暮色森林引用是否存在 |
| `tools/check_worldgen_refs.py` | 报告已有模组副本却仍引用原版的特征及未使用副本 |
| `tools/generate_polar_biomes.py` | 生成极带占位群系、维护地表标记规则与不铺霜片的群系标签 |
| `tools/inspect_chunk_blocks.py` | 读存档区块打印群系与方块列，用于核对地表规则与洞穴的实际结果 |

移植后仍须检查实际引用，JSON 合法不能证明方块调色板已生效。

## CI

推送至 `main` 或向 `main` 提交 PR 时，`build.yml` 与 `gametest.yml` 均会运行。
两个工作流均支持手动触发，推送 `v*` 标签还会触发 `build.yml`。
`build.yml` 在 Ubuntu 上使用 Python 3 与 JDK 21，从仓库根目录运行工具测试。
检出代码后，工作流先执行 `python3 tools/check_docs.py`，本地也可从仓库根目录运行同一命令。

- 检查根目录、`docs/` 和 `tools/` 的 Markdown 本地链接及标题锚点，不访问外部网站。
- `docs/` 下的文档每行不得超过 120 列，每份不得超过 300 行。
- 配置键与当前配置定义核对，模组注册名与数据包、资源和源码中的声明核对。
  静态检查不能替代游戏加载时的注册表校验。
- 历史快照 `plan.md` 只检查链接和锚点，不用当前实现判断历史记录。

错误会使检查失败；无法核实的命令、构建参数与示例标识只产生警告。
诊断包含相对路径和行号，修改后重新运行检查即可。

工作流再执行 `python3 -m unittest discover -s tools -p 'test_*.py' -v` 运行单元测试。
声音生命周期测试有独立入口，须另行执行 `python3 tools/test_experiment_sounds.py`。
随后，工作流执行动画静态校验、构建与完整产物检查，并上传 jar。
动画检查命令为 `./gradlew animationCheck animationCheckTest`，不替代客户端运行验收。

`gametest.yml` 分别在未安装外部 c2me 和安装同版本外部 c2me 的环境中运行默认 GameTest。
`expo`、`native` 与 `worldgensurvey` 批次各使用独立的 runner 和游戏进程，单独记录结果与日志。
外部 c2me 从 `c2me_version` 解析并经过现有依赖校验，不单独维护下载地址。

`release.yml` 在 main 与 `v*` 标签推送时发布，也支持手动触发。
main 推送会自动递增 `mod_version` 补丁号并提交，标签版本必须与该属性一致。
普通构建与发布均通过 `build` 的 `check` 阶段校验完整 jar，然后上传单文件产物。
`./gradlew verifyDistributionJar` 可单独检查五个平台 native、嵌套 c2me 与 JarJar 元数据。
校验要求各文件非空，c2me 与已校验的官方依赖逐字节一致，元数据的坐标、版本范围与路径匹配。
`./gradlew distributionJarCheckTest` 使用构造产物验证缺失、空文件、元数据错误及 c2me 改写均会失败。
PR 的 concurrency 启用 `cancel-in-progress`，其他触发不采用该取消规则。

### c2me 分发约束

构建按 `c2me_version` 从 Modrinth Maven 解析官方 jar，`patchC2me` 原样复制该文件，保留全部模块。
手写 `META-INF/jarjar/metadata.json`，嵌套 jar 位于 `META-INF/jars/`。
不能换成配置期无法解析本地补丁 jar 的 ModDevGradle `jarJar` 配置。
玩家额外安装同版本 c2me 由 JarJar 协商去重，该组合已验证能启动、生成和正常停服。

固定种子的专用服务器对照实验表明，安装与不安装官方 c2me 时，地形高度、群系与流体指纹逐字节一致。
开发环境中出现的 15 列差异源于开发类路径的组合，不能据此移除官方模块。
需要重跑生产对照时，在临时专用服务器设置 `DDT_CHRONO_PARITY=1` 或 `-Dddt.chronoParity=true`。
启用后探针写出 `ddt-chrono-fingerprint.txt` 并停服，不对既有世界执行破坏性清理。

c2me 本体采用 MIT，嵌套 jar 保留 `LICENSE-MIT.txt`。
`c2me-opts-accel-opencl` 及官方 1.21.1 OpenCL devbuild 为 ARR，不得内置或随产物分发。
官方 devbuild 还要求 Java 25、只支持服务端，并有驱动黑名单，不承诺开箱可用。
不得强行绕过黑名单，驱动编译阶段可能导致 JVM 原生崩溃。

## 常见问题与注意事项

世界生成硬约束见 [修改地形的注意事项](../reference/worldgen/implementation.md#修改地形的注意事项)。
`default_fluid=unstable_liquid`、真实存在的特征引用、`ore_veins_enabled=true` 与密度函数字段 `argument` 均须保留。
修改烘焙天光后旧区块需要重新计算。
需要重新生成世界时，先取得备份与删除确认；不得自动删除 `run/<端>/world`。

## 新增内容的放置位置

模块与注册入口见 [架构总览](../architecture.md#目录与模块职责)。
世界生成数据放在 `src/main/resources/data/dawnduskterminal/worldgen/`。
新特征与矿石沿用现有的注册入口，矿石资源生成脚本见 [主世界矿石](../reference/worldgen/ores.md#主世界矿石)。
新画的变体、实体、物品与贴图配对见 [恶魂画](../modules/trophy/paintings.md)，不得在 Java 中重复声明尺寸。
配置与指令分别见 [配置项](configuration.md) 与[指令](#指令)，进度数据位于 `data/dawnduskterminal/advancement/`。
