# 布娃娃受限回归与实机用法

在干净工作树或完整的 Git 导出副本根目录中使用 [regression.py](regression.py)。
该入口复测当前源码，不应用历史补丁，不复现配对计时，也不代替各平台实机验收。

## 普通开发回归与独立探针

普通回归与下文的受限入口分别验收。
`check.sh` 自动启用 `-Pddt_ragdoll_dev=true`，每次创建独立的构建、缓存和游戏目录。
普通 GameTest 与 `ragdollPhysicsProbe` 均须通过 `-Pddt_ragdoll_engine` 指定单个引擎。
单独编译或准备运行参数时不要求指定引擎。
以下命令要求完整离线缓存，须逐组保留输出目录、退出码与日志。

```bash
set -e
source tools/ragdoll/env.sh
run python -B -m unittest discover -s tools/ragdoll -p 'test_*.py'
./gradlew --offline -Porg.gradle.java.installations.auto-download=false spotlessCheck build
failed=0
for engine in jolt rapier frostfleee; do
  rc=0
  bash tools/ragdoll/check.sh -Pddt_ragdoll_engine="$engine" ragdollPhysicsProbe runGameTestServer --continue || rc=$?
  printf '%s 退出码：%s\n' "$engine" "$rc"
  if (( rc )); then failed=1; fi
done
test "$failed" = 0
```

每组均须退出 0，核对 `gradle.log` 的探针求解器类及该轮 `gametest/logs/latest.log`。
普通组须分别记录 `RAGDOLL_SUITE engine=<本轮引擎> mode=server` 和 `All 48 required tests passed`。
`RagdollTestEngine` 在服务端选择引擎，共享夹具另行核对实际绑定，不能用总数或双端接地场景替代。
`check.sh` 不提供下文的运行时网络防护。
`build` 包括 `verifyDistributionJar` 与 `distributionJarCheckTest`，须核对发行包与拒绝用例。
JarJar 仅登记 c2me，Jolt 私有库不属于 JarJar 模组，旧 ODE4j 文件或坐标均须被拒绝。

## 受限入口

1. 使用 Linux x86_64 glibc、Bash、uv、Python 3.12 以上版本和 `JAVA_HOME` 指向的 JDK 21。
2. 准备已校验的 Gradle 发行版与依赖、NeoForm、Zig、Rust 组件归档、Cargo 缓存和资源索引 17 的全部对象。
   `GRADLE_USER_HOME` 默认为 `~/.gradle`，其中不得存在覆盖 JVM 网络参数的配置或额外初始化脚本。
   资源根目录 `ASSETS` 下须有 `indexes/17.json` 和 `objects/`。
   仓库与缓存路径不得包含空白、冒号、引号、井号或反斜杠。
3. 双端试验另需独占回环端口 25586、`glxinfo` 和支持 GLX、OpenGL 核心版本 3.2 以上的 `Xvfb`。
   默认从 `PATH` 取 `Xvfb`，也可用 `RAGDOLL_XVFB` 指定可执行文件的绝对路径。
4. 设置 `ASSETS` 后逐项运行，禁止同时构建、压测或启动其他游戏进程。

```bash
set -e
source tools/ragdoll/env.sh
reg=tools/ragdoll/regression.py
run "$reg" preflight --assets "${ASSETS:?请指定本地资源根目录}"
run "$reg" jolt --assets "$ASSETS"
run "$reg" live --assets "$ASSETS"
run "$reg" performance --assets "$ASSETS"
```

首行输出本次新建的 `tmp/ragdoll/regression-*` 目录。
`preflight` 仅检查基础环境、组件路径与资源对象，不启动 Gradle 或游戏。
`jolt`、`live` 与 `performance` 各自重新预检，写入 `preflight.json`，以相对路径和内容摘要标识本次源码。
完整依赖和工具链由本轮离线构建检查，缺件即失败，不得改用在线构建补齐。

入口直接使用 Wrapper 对应版本的已缓存 Gradle，禁止引导下载、JDK 自动下载、安装 Zig 和资源下载任务。
Gradle 与 Cargo 均使用离线模式，NeoForm 的缓存节点名称不等于发生了网络下载。
[restricted.gradle](restricted.gradle) 核验独立构建目录、资源配置与本次 JVM 代理。
游戏禁用版本检查，认证地址为回环地址，HTTP 与 HTTPS 代理指向由本轮占用但不监听的回环端口。
预检标记、启动参数、控制台与 `logs/latest.log` 均须核对；这些限制不是系统级断网证明。

三个子命令均先执行 `joltRangerCheck`、`joltRuntimeCheck`、`localPlacementCheck`、`rapierSceneCheck`、
`frostfleeeSolverCheck`、`ragdollCheck`、`ragdollModeCheck` 和 `spotlessCheck`。
`jolt` 分进程运行套件 76 项与卸载 1 项，不传普通回归引擎，核对标记目标、预期故障、重开和卸载。
专用套件从 Jolt 开始，推墙用例显式切换至 Rapier 或 Frostfleee 并检查绑定，独立卸载则从未选引擎开始。
套件独立枚举 11 个模组生物注册 ID，区分大小弦后逐项核对 12 种适配项，另测两种成年僵尸。
`RAGDOLL_CELL` 记录正式路由、求解端和实际段数，六种引擎与求解端组合共 84 项均须满足 `adapterOnly=false`。
`RAGDOLL_MATRIX` 汇总结果，`JOLT_TOWER`、`JOLT_FAMILY` 与 `JOLT_SWITCH` 记录恢复及切换保护。
`RAPIER_SERVER` 记录跨引擎保护、恢复与卸载处理，`RAPIER_PUSH` 记录两名模拟玩家推墙后的休眠和释放。
`FROSTFLEEE_SERVER` 与 `FROSTFLEEE_PUSH` 记录同类检查。
`FROSTFLEEE_SUPPORT` 与 `FROSTFLEEE_TERRAIN` 分别核对承重与脱困。
史莱姆另测尺寸 4，合计 90 次实际建体，逐段核对姿态与释放，并在第 8 刻记录质量加权质心的下落量。
普通遗体须下落超过 0.1 格；飞行遗体根据线性阻尼修正理论位移，重力倍率须在 8.7% 至 9.6% 之间。
空地形下的建体不代替双端真实死亡、渲染或地形碰撞验收。
另将主类与本轮未插桩构建比对，检查模组目录、类加载来源及顺序、解压的 Jolt 原生库与内置库的一致性。

## 双端试放与速度

`live` 使用本轮隔离构建的 `moddev` 参数、类路径与资源，按以下顺序串行运行十二轮，每轮使用独立新档。
每组依次测试 Jolt、Rapier 和 Frostfleee，求解端通过 `live.py --side=server` 或 `--side=client` 显式指定。

| 场景 | 求解端 | 轮数 |
|---|---|---:|
| `placement` 试放 | 客户端 | 3 |
| `motion` 速度 | 客户端 | 3 |
| `death` 真实死亡 | 每种引擎先服务端，再客户端 | 6 |

`death.SERVER_SOLVERS` 登记了服务端实际步进类 `JoltWorld`、`RapierSolver` 和 `FrostfleeeSolver` 的全限定名。
登记缺失时，`live` 预检和复查均拒绝通过，不得跳过该组合或用客户端类替代。
所有登记类均须存在于本轮主类目录，且隔离副本中的求解器字节码须与原件一致。
上述轮次为验收要求，不代表已经完成实机验证。

[launch.sh](launch.sh) 以 `Xvfb -displayfd` 分配独立显示号，启动专用服务端与两个真实客户端。
服务端通过命令选择后端，并将实际状态写入 `server/status.txt`。
试放与速度均按来源 UUID 核对两名旁观者、实际场景、完成标记和空的服务端姿态流。

- 试放：首名森林游侠在空地死亡，5 刻后第二名在同点死亡，第三名在屏障填满的 3×3×3 区域内死亡。
  屏障提供完整碰撞体，但不遮挡观察者的视线。
  `placement.tsv` 记录死亡位置、场景类、试放结果、模型绘制及原版白烟方法的执行终点。
  首具遗体须持续可见，后两次分别因既有遗体和地形拒绝试放，均保留原死亡模型和白烟。
  逐端目检 `placement-*/live-*/check.log` 列出的共 30 张截图，确认模型、白烟及既有遗体实际可见。
- 速度：[motion.py](motion.py) 仅在编译副本内观测受伤、伤后击退、逐人发送、接收和分段初速度。
  `motion.tsv` 中，挤压的横向速度为 0.25，发送和接收值及分段初速度均为 0。
  伤后击退从 0 变为 0.25，发送和接收值为 0.25，每秒初速度为 5。
  每端每具遗体须恰有一次接收，分段 0 至 9 各一次。

## 真实死亡、切换与释放

[DeathLive.java.inc](DeathLive.java.inc) 在新档中建立平台，[death.py](death.py) 仅对编译副本插桩。
每轮先用 `switch` 跨模式切换，核对 `status` 与 `server/switch.txt` 中保存后读回的选择。
随后按来源 UUID 复核 18 个正例。
前 11 例依次为三种游侠、活盔甲、大恶魂、普通与持块恶果、虚像、大小弦和测试恶魂 591。
其后依次为母体、无人机、尺寸 2 与 4 的史莱姆、幼体、原版僵尸和暮色森林忠诚僵尸。
分裂子代须在确认入世后移除。
大恶魂、母体与无人机的试放高度分别为 12、24 和 4 格，保证所有分段初始悬空。
缓降用例核验触地前第 2、5、8 刻的质心位移、9% 重力及客户端红石粒子。
新增生物的渲染观测以顶点实际写入为准，不能仅检查渲染入口。
每例均在死亡待结算和遗体存在时尝试切换，要求拒绝且原路由不变。

1. 服务端求解时，`server/solvers.tsv` 须从下落至休眠逐刻记录来源、遗体、引擎和求解器全限定名。
   专服与两端的 `tickets.tsv` 均须为空。
   每例对照专服和两端的 `frames.tsv`，分别比较原始同步值与解码结果。
   首帧须在空中活动，休眠时实际碰撞盒最低点与平台的距离须小于 0.02 格。
   两端均绘制休眠帧后，第二名观察者断线并通过新连接登录，第一名观察者始终在线。
   `phases.tsv`、登录日志及 `draws.tsv` 须证明新会话只收到当前终态且实际渲染，不能重放下落。
   新档临时将寿命设为 14 秒，验证第 280 刻自然释放及两端移除。
   仅母体改用 30 秒，验证第 600 刻释放，下一例立即恢复 14 秒。
2. 客户端求解时，两端均须使用指定场景，`server/solvers.tsv` 和各端姿态流须为空。
   原实体移除后仍须绘制。
   `bounds.tsv` 逐刻记录各段最低点、质心和休眠状态，直至实际释放。
   第 80 至 179 刻中至少有一刻、第 200 刻及释放刻的接地误差均须小于 0.02 格。
   普通遗体在第 200 刻释放，飞行遗体自该刻起休眠即释放，最迟第 600 刻释放。
   上述每例另用同类同外观的新实体在屏障内死亡，须因屏障拒绝试放，保留原模型、白烟与已有遗体。
   高空幼体另测第 600 刻仍在下落时的释放，不计入接地通过数，不设屏障对照。
   核对场景自然到期后清空，并以 `tickets.tsv` 比对签发、接收和完成回执。
3. 逐端目检 `death-*/live-*/check.log` 列出的截图，核对模型、装备、持块和遗体交接。
   服务端求解每例共 5 张，客户端求解每例共 6 张，高空专项共 4 张；文件摘要不能证明画面正确。
   逐格判定条件见[五平台验收矩阵](../../docs/modules/ragdoll/platform-matrix.md)。

## 本机性能与同步

`performance` 在新建的离线构建目录中生成启动参数，按引擎依次启动独立专服和双客户端同步试验。
每轮重新复制主类并插桩，检查 `backend.txt` 首行的种子 471203、请求与实际引擎、求解端及后续求解器类。
`solverNs` 记录完整步进，`contactNs` 分别统计接触采集、子步施力与回写，不含步进本身。
专服每轮采集 11 组共 2420 刻，同步每轮采集 26 组共 5720 刻。
每组活动与密集场景的前 80 刻须有求解计时、步数和姿态发布。
同步另核对各连接的写入结果和客户端解码记录，每个活动窗口均须匹配实体编号、来源及姿态哈希。
单次匹配不代表逐帧无损，当前计时也不能替代历史配对压测。

## 证据复查

保留整个目录，包括各阶段退出码、`gradle.log`、启动参数、控制台、截图和检查结果。
失败轮次保留 `run.exit` 和故障记录，不得覆盖后重试。
将 `OUT` 设为 `jolt`、`live` 或 `performance` 输出的原始目录，在同一路径、同一份源码下复查。
复查不启动构建、游戏或证据目录内的命令，双端检查结果须与 `check.log` 一致。
`preflight.json` 的 `rounds` 按序列出场景、引擎、求解端和预期实现全限定名。
逐轮核对 `<场景>-<引擎>-<求解端>/live-*/route.txt`、插桩源码、编译副本与运行记录。
客户端实际场景全限定名取自两端的试放或死亡记录，不能以预定路由或状态文本代替。

```bash
uv run --offline --no-project tools/ragdoll/regression.py verify "${OUT:?请指定轮次目录}"
```

## 普通双客户端观测

以下仅为原有同步观测入口，不具备上述受限启动防护，不可用作受限回归。
`live.py` 在 `$RAGDOLL_OUT/live-XXXXXXXX` 下生成轻量服务端、两个客户端与运行参数。
`Live.java.inc` 在新档中通过命令选择 Jolt，先投放精英恶魂，再在另一场景投放精英恶魂与森林游侠。
`Driver.java.inc` 记录两个客户端收到的姿态、渲染时刻的插值及初次追踪时的连续截图。
使用 `check.gradle` 隔离构建时，设置 `CHECK_OUT` 为本轮 `build` 的父目录。
普通入口的启动参数仍取自仓库 `build/moddev`。
`live.py` 将两份 `.inc` 复制为 `.java` 后编译，避免被 Gradle 源集当作常驻源码。
`analyze.py` 汇总服务端与两个客户端的逐刻姿态一致率。
同刻哈希受收包相位影响，最后公共刻不代表已收到服务端末包。
`frames.tsv` 保留同刻多次更新的原始同步数据和解码结果，`draws.tsv` 记录渲染时刻重新计算的插值。
工具按完整内容核对末包与插值收敛，不能据此判定模型实际可见。
须另查 `frame-*.png` 的连续画面；受观察位置限制，尸体可能在视野外。
未传入目录时，`analyze.py` 取 `$RAGDOLL_OUT` 下最新的 `live-*` 目录。

```bash
RUN=$(uv run --offline --no-project tools/ragdoll/live.py prepare)
bash tools/ragdoll/launch.sh "$RUN"
uv run --offline --no-project tools/ragdoll/analyze.py "$RUN"
```
