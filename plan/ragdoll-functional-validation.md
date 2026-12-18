# 死亡布娃娃功能验收矩阵

## 恢复开发后的功能复测

本轮基于 `ragdoll` 分支的 `d47db32f` 与工作树改动，已通过功能复测和独立审查。
本节证据位于 `tmp/ragdoll/regression-l4A2IvUz/`，不复用历史编译副本。
`offline.log:12–66` 记录试放、Rapier 场景、骨架、模式与格式检查，退出码为 0。
`check-q0yrdqOR/gradle.log:187–188,487,582,606,796` 记录 Jolt 套件，60 项全部通过。
`check-i4GHAgoZ/gradle.log:188,213,216,228–233` 记录独立进程的重开和卸载检查，1 项通过。

- 死亡速度用相同的 0.25 格/刻输入，对照禁用 AI 时的挤压、真实移动及致命伤返回后的击退。
  `DeathMotionPayloadTests` 同时核对客户端载荷与 Jolt 遗体的实际位移。
- `RagdollArchiveTests` 检查转轴、限位及真实接地休眠姿态的恢复。
  活体盔甲左小腿绕 Y 轴旋转 90° 后膝部锚点不变，但该记录被拒绝，重新保存仍保留原值。
  此次通过 `SavedData` 读写 NBT，未以重启专服验证损坏记录。
- 恶果根段下降超过 0.5 格与首次接地分别发生在第 12、23 刻。
  第 212、223 刻均已整具休眠，穿透均为 0.003085 格。

`check-E7NWV0AO/gradle.log:390–457,569–576` 记录隔离构建与 Jolt 独立验证。
恶果三组均在第 14 刻末端接地，第 30 刻中段开始与地面重叠。
第 31 刻 `ribbon_17 → ribbon_18` 超差达 34.0860°，第 32 刻降至 23.5858°。
P99 为 4.2141°，并不表示瞬时超差消失。
逐刻记录反映刻末姿态，未改变求解或验收门槛。

Linux x86_64 glibc 上每轮均使用独立游戏目录、一台回环专服及两个真实客户端。
森林游侠试放见 Rapier 的 `live-_fy_7_z4` 和 Frostfleee 的 `live-7fd_weh3`。
四端均在空地成功，同点因已有遗体拒绝，封闭区因地形拒绝。
逐端核对 `check.log` 所列共 20 张截图，拒绝后原死亡模型、白烟与首具遗体均可见。

速度复测见 Rapier 的 `live-03acgh1r` 和 Frostfleee 的 `live-6hs6tim6`。
各轮 `server`、`client1`、`client2` 下的 `motion.tsv` 按来源 UUID 关联真实发包、收包及骨架初始化。
禁用 AI 时挤压产生 0.25 格/刻的速度，收发值及每具 10 段的继承速度均为零。
致命伤返回后调用 `knockback`，速度由零增至 0.25 格/刻，收发值一致。
各段在翻倒冲量施加前均继承 5 格/秒，详见各轮 `check.log` 与总索引 `verify.log`。

### 当前源码的受限复测

上述结果仅对应当时的输入，原目录中的 `rounds.sh`、`motion.py` 和 `verify.py` 不用于新版验收。
在干净副本中按[受限回归说明](../tools/ragdoll/regression.md)准备本地缓存、JDK 和资源索引 17。
从仓库根目录开始预检，缺件即停止，不得改用普通启动命令。

```bash
uv run --offline --no-project tools/ragdoll/regression.py preflight --assets "${ASSETS:?请指定本地资源根目录}"
```

1. 将 `preflight` 改为 `jolt`，分别验证专服套件与独立进程的重开和卸载。
2. 待其退出后改用 `live`，复测 Rapier 与 Frostfleee 双客户端游侠试放及每具 10 段的死亡速度。
3. 分别将两次输出的轮次目录赋给 `OUT`，逐轮执行下列只读复核命令。

```bash
uv run --offline --no-project tools/ragdoll/regression.py verify "${OUT:?请指定轮次目录}"
```

另须逐端目检试放的 20 张截图，专项结果不代替[五平台实机验收](ragdoll-platform-matrix.md)。

## 历史基线

以下为 `ragdoll` 分支的 `29f678a0` 与当时工作区内的未提交实现。
下文区分正式后端、开发对照与独立诊断，不以离线结果代替专用服务端或真实客户端。
当时已暂停性能测试，恢复条件为功能验收及最终只读审查均通过。
历史计划见 [死亡布娃娃开发计划](ragdoll.md) 与 [Jolt 独立验证](jolt-validation.md)。

## 范围与产物

| 后端 | 求解端与平台 | 本轮适用范围 |
|---|---|---|
| Jolt 8.0.0 ReleaseDp | 服务端，Windows x64、Linux 与 macOS x64 或 arm64 | 七种骨架，另有两种成年僵尸 |
| Rapier f64 | 客户端，Linux x86_64 glibc | 森林游侠 |
| Frostfleee | 客户端，Java 21 | 七种骨架及塔楼恶魂 |

七种骨架为森林游侠、活体盔甲、精英恶魂、恶果、虚像、小型弦和大型弦。
两种僵尸为标准尺寸的成年原版僵尸与暮色森林忠诚僵尸，复用活体盔甲骨架，仅接管真实死亡。
引擎未选择、不可用或不支持对应路径时，不静默切换至其他求解器。
当时正式环境不能选择 ODE4j，下列包内容与许可仅指该历史快照。
实机运行平台为 Linux x86_64，其他平台只检查制品、资源、摘要及选择逻辑。

本轮证据根目录为 `/tmp/ddt-functional-rHqTWMJv`，下文未标明根目录的路径均相对于该目录。
`before`、`pre.diff` 记录进场状态，`rounds.tsv` 与 `probe-rounds.tsv` 分别索引实机及独立实验。
各轮采用新游戏目录，未重写此前各阶段的结果。

- `build2.log:46–62,92–105,187–290` 记录正式构建、分发校验、私有加载、资源释放及各后端离线验证。
  `build.log:48–62` 的首次检查因新增测试排版失败，修正后原命令通过。
- 单一产物为 `build/libs/dawnduskterminal-0.1.8.jar`，共 1408 个模组类，字节码主版本均为 65。
  SHA-256 为 `8f12b8958522eea583316c8a2cab484699c881fc044bf21d4347a120b318eb88`。
  `archive2.log` 核对五个平台的网格内核、Jolt 绑定及原生库、Rapier、c2me、ODE4j 与 JarJar 元数据。
  `archive.log` 初次把 Jolt 内层原生库与外层依赖包的摘要比较，改为按实际校验对象逐包核对。
- `META-INF/licenses/` 包含 Jolt、Frostfleee、Rapier、ODE4j 的声明与相应来源说明。
  Rapier 声明列出 Rust 标准库及 71 个依赖包，c2me 内保留 MIT 声明，无 OpenCL 模块。
  本轮兼容性试验使用的第三方模组未加入分发物。

## 服务端物理

### 修正与独立验证

Jolt 世界以首次定位的方块为固定水平原点，不随之后的尸体或观察者移动。
刚体、地形、查询、载荷和冲量使用同一局部双精度坐标系，读回时恢复世界坐标。
动态盒采用向内的 6 毫米圆角，保持各轴外尺寸与原有保守边界，降低浅接触时的法向退化风险。
未改动夹具、关节限位、休眠条件、出生速度、到期时刻或原有断言。
未引入按坐标、测试标志或同场骨架组合分流的正式行为。
恶果调试输出已删除，新增地形无法脱离的警告仍保留。

| 证据 | 检查项目 | 结果 |
|---|---|---|
| `build2.log`、`result.log` | 七种骨架各三处坐标，每组八具、300 刻 | 21 组全部通过 |
| `build2.log:268–275` | 近端、两个旧失败位置与远端的窄井和宽面 | 8 组真实承重、撤载及复睡通过 |
| `original.log` | 原工作区求解器复现历史净空失败 | 十个反例全部复现，另有八组失败 |
| `current.log` | 相同反例和 42 个近远对照 | 52/52 |
| `expanded.log` | 另取 200 对平移位置，各测窄井和宽面 | 400/400 |

十个反例来自 `/tmp/ddt-shaft-xLubIVhB/` 的 `blind1` 至 `blind4` 及以下墙角复核目录。
`/tmp/ddt-corner-0Mnsxizf/counterexamples.txt:4–7` 记录 `collision1` 与 `collision3` 的四个反例。
最终独立复测见 `probe-prod-pezf422l/test.log` 和 `cross-probe-prod-pezf422l-_0j7uyk4/results.log`。
扩展组的最低净空高度分别为 1.14505 与 1.14291 米，撤下层后最小下降量分别为 0.730 与 0.782 米。
这里直接移除了下层，不等于自然到期，也没有在离线环境中替代实机插块。
`checkNeck.log` 曾因并发重新编译缺少 `Obstacle` 类，独立重跑见 `checkNeck2.log`。
该颈部扭簧候选在扩展组中仍有九个反例，未并入正式实现。
其他未通过的圆角、角阻尼、惯性、约束与连续检测对照见 `probe-rounds.tsv`。

七种骨架各组的最大首帧位置误差为 1.863 纳米。
各组锚点及限位误差的 P99 最大值分别为 4.2578 毫米与 4.2141 度，不代表瞬时峰值。
从首次几何接地到休眠最多为 170 刻，静止穿透最大为 5.3161 毫米，漂移为零。
恶果两种外观通过模型骨点核对，六组飘带自由落体保持相对位置，末端受力后有相对转动。
Rapier 游侠三处坐标均在第 18 刻接地，分别在第 36、44、37 刻休眠，撤地与释放均通过。

### 专用测试服务端

下表行号依次为窄井下降、宽面下降与通过总数，均指对应目录的 `gradle.log`。
每轮均检查原始自然到期窗口和到期后 25 刻的实际下降，不用直接销毁替代。
短期和长期插块、混合堆叠、墙角、双人疾跑、生物撤离、连续台阶和归档均保留原断言。

| 目录 | 通过 | 自然到期后下降量，窄井／宽面（米） | 行号 |
|---|---|---|---|
| `first-n29nnDe2` | 57/57 | 0.89314／0.79612 | 215、684、721 |
| `second-gHGsEPPC` | 57/57 | 0.72833／0.78253 | 216、681、716 |
| `third-SpO7Jxkj` | 57/57 | 0.84536／0.78214 | 220、683、720 |
| `fourth-NeNLJvwd` | 57/57 | 0.84536／0.78214 | 215、671、706 |
| `fifth-WlfCq1pf` | 57/57 | 0.72833／0.78253 | 220、688、728 |
| `load1-2roPbBPO` | 59/59 | 0.72833／0.78253 | 219、767、871 |
| `load2-sBPOdGKj` | 59/59 | 0.72833／0.78253 | 219、755、857 |

每轮仅完全封闭的 `escape_closed:0` 出现一次无法脱离警告，堆叠插块没有触发该警告。
最后两轮仅向开发测试加入观测与两项撤载断言，未改动生产类。
`load1:363,471,868` 与 `load2:363,470,854` 的墙深峰值分别为 11.67 与 4.25 毫米。
撤人后分别经过 3 与 26 刻复睡，混合堆叠撤上层后均为 9 刻，下层到期后均为 73 刻。
`first:431,638` 中牛撤离后经过 10 刻复睡，精英连续台阶从接触到休眠经过 176 刻。
`check-kI6yeeu3/gradle.log:187,213,216,228–233` 单独验证真实死亡、接地、撤地、到期、清理、重开和卸载。

### 历史 ODE4j 开发对照（第六阶段已移除）

当时 `RagdollSettings.ODE_CONTROL` 仅在非生产环境且显式开启开发对照时成立。
`RagdollBackend` 的正式枚举仅有 Jolt、Rapier 与 Frostfleee。
`/tmp/ddt-rigs-Ga8wCrIj/check-RguptxPJ/gradle.log` 的旧 47 项套件通过 46 项，恶果未接地。
宽面用例不属于 `29f678a0`，追加后旧 `check-7Q6x1Ior` 与 `odeimpulse-rIGDY1em` 均为 46/48。
本次 `ode-3H0OjZ4K/gradle.log:125,573,605` 同为 46/48，进程非零退出。
两项失败分别为恶果至第 421 刻未接地与宽面躯干高差不足，原窄井自然到期后下降 0.56135 米。
没有修改旧求解器以消除对照失败，不将该轮计作通过，也未发现本轮新增的公共路径失败。

## 真实客户端与交互

各轮均使用独立专用服务端和两个实际客户端，见相应目录的 `launch.log`、`server/` 与 `client1/2`。
`live-544kg4pg/launch.log:31–33` 记录 Mesa 软件渲染和 OpenGL 4.6。
不以服务器发布数、接触候选数或画面静止替代实际收包、实测冲量或物理休眠。

### 多人推动、生物与击退

两轮正式复测使用同一份仓库工具和原有四组场景，未启用额外子步记录。
`contact_probe.py` 的观测点已区分推压与拖动，仍按质量乘同一分段的速度差读回冲量。

| 记录 | 双人同刻多包／试移并存 | 同时正向施力子步 | 两人 X 冲量（牛秒） | 根段净位移（米） |
|---|---|---|---|---|
| `prod1.check`，`live-544kg4pg` | 47／86 | 2 | 7.43365／26.04683 | 0.34525 |
| `prod2.check`，`live-z8nx0w_r` | 21／114 | 3 | 8.45302／22.74727 | 0.43010 |

两轮均有同段同时施力，且原有全部断言通过。
`result.log` 和 `input-proof.log` 分别核对增量、击退叠加及真实刻首样本。
第一客户端的合速度分别见 `client-events-1.csv:915` 与 `:919`，与原版每格 1/8000 的量化一致。
每轮各 16 个来源的两端末包与插值均收敛，撤离后第 200 刻均已物理休眠。
台阶、窄坑和水中均有群体自主寻路及同一生物的双向响应，另有台阶与窄坑的小麦引诱推压。
两轮所有场景的逐刻穿透峰值均为 20.86 毫米。
前期 `/tmp/ddt-push-VOzXbP8D/` 的 `confirm.check` 未取得同子步施力，`adaptive1.check` 为 51.395 毫米。
本次保留相同场景重新实测，不把网络到达时序或生物路径描述为逐包复刻。

以下三轮不计入正式通过轮次，原非零状态和全部采样均保留。

1. 修正前的 `initial.check`、`live-n1q8ybpg` 未取得双人同刻多包。
2. 额外逐子步记录 `trace3.check`、`live-e8v8gj02` 有一个同时正向施力子步。
   但双人组 136 个玩家与刻的组合均只有一个位置包，原多包断言失败。
3. `trace4.check`、`live-7y6at87s` 有七个同时正向施力子步，但没有独立的刻首击退合速度样本。
   `server/contact.tsv:28529` 对应 `client1/console.log:194` 增量生效前的量化速度。
   第 1343 刻首已叠加后一笔增量，见 `client1/client-events-1.csv:918`，未修改刻首断言。

两次追加记录在第 100 至 166 刻逐子步查询，均测得最大地形穿透 23.875 毫米。
`support.log` 最终对第四轮缺少独立样本报错，`input-proof.log` 另行核对包序及实际速度。
位置差与末速积分残差不等同于几何穿透，详见 `trace3.step`、`trace4.step`。

### 同步、插值与第三方兼容

`prodStd.check`、`prodStd.wire` 对应 `live-p92lf9hv`。
双端 213 个公共采样中有五个同刻结果不同，均对应相邻的服务端发布序号。
例如第 995 刻第一端采用第 4 号发布，第二端采用第 3 号发布，序号从零开始。
比较原始内容及解码结果，未见未知帧、倒序或末包不一致。
`prodStd.phase` 单靠刻号不能还原同一刻内的全部先后关系。

`clock.check`、`clock.wire` 对应 `live-o3tvshyt`，在隔离编译副本中另记绘制时已经收到的包序号。
双端 214 个公共采样中有九个不同，均能对应服务端已发布的真实帧。
两端分别检查 1590 与 1595 个绘制时插值样本，其中 116 与 74 个处于插值过程。
独立重算各段线性与球面插值，位置误差小于 0.5 微米，旋转误差小于 0.000008 度。
同刻差异来自观察到的发布阶段不同，不是两端自行求解出不同姿态。
这里测量插值函数返回值，模型实际提交另由下述兼容与拖动试验核对。

仅第二客户端安装 [Ragdoll Deaths 1.2.2](https://modrinth.com/mod/ragdoll-deaths/version/pvl8fYIM)。
官方版本适用 NeoForge 1.21.1，项目许可为 MIT，已按 Modrinth 给出的 SHA-512 与 SHA-1 验证下载文件。
版本、项目元数据及摘要见 `ragdoll-deaths.version.json`、`ragdoll-deaths.project.json` 和 `modverify.log`。

- `live-aen303ie/server/events.csv:4–8` 中两个本地后端均因第二端 `CONFLICTING_MOD` 被拒绝。
  关闭模式与已选 Jolt 均未改变，未产生本模组的本地刚体。
- 关闭模式下，第一端显示原死亡与白烟，第二端在原实体移除后仍显示第三方效果。
  `compat.jpg` 及两端连续 `view-*.png` 记录了实际画面，不将第三方效果计为本模组接管。
- 启用服务端后，游侠与活体盔甲在第一端第 719 帧、第二端第 718 帧开始由权威尸体接管。
  `compat1.check` 核对两端各 471 与 469 帧连续提交、附魔双手和护甲、原模型取消及真实末包。
  同源原模型和权威尸体没有同帧重绘，不推断第三方模组内部是否保留不可见的物理对象。

### 选择、追踪、归档与拖动

| 证据根目录 | 主要记录 | 核对事项 |
|---|---|---|
| `/tmp/ddt-selection-82Wf4VKJ` | `live-rfpei3h3`、`live-89fbxbzi` | 选择、拒绝、重启、重连和显式恢复 |
| `/tmp/ddt-client-KbOi2UVm` | `net2.final`、`extra1.final`、`late1.final` | 七种骨架活动及休眠重追踪、晚加入 |
| 同上 | `local1.complete`、`frost1.final`、`order.log` | 本地模拟、移除后绘制、白烟与释放 |
| 本轮 | `live-n94q_o93`、`save.log` | 五次专用服启动、真实掉落、拒绝错误归档、清除 |
| 本轮 | `live-xdhdmxkg`、`prodDrag.check` | 多人分段拖动、权限、两种僵尸实际绘制 |

选择正例见服务端 `console.log:83–121`，依赖缺失、重连拒绝及显式恢复见负例 `:80–103`。
`net2` 有三次低位投放返回时已经休眠，未作为活动追踪通过，另由 `extra1` 的真实下落补足。
`late1` 两端各取得七具当前终态，未重播死亡。
本地模拟两端各十个案例逐刻记录第 0 至 199 刻，第 200 刻释放，无跨客户端轨迹一致要求。
范围及历史失败见相应根目录的 `客户端验收记录.md`，未将离线骨点校验当作真实绘制。

本轮归档试验的 `seed.dat` 与缺少 Jolt 时的 `missing.dat` 摘要相同，恢复依赖后成功恢复两具。
`server/normal.log:71–77` 记录根段偏差约 0.089 毫米、装备恢复及未重复掉落。
六个错误记录均未恢复，清除七条记录后重启为空，未选择保存的普通尸体仍按寿命到期。
拖动试验两人分别控制两个前臂共 39 刻，共同拖动躯干 30 子步，双端均提交两种僵尸的终态。
权限与清理见 `server/drag.tsv:47,593,610,694`，三次既有专项验收不代替本轮实机结果。

## 历史复核命令

部分历史临时文件已不可用，以下目录和命令仅记录当时的复核流程，不保证游戏进程离线。
原流程在仓库根目录执行，使用新目录，不直接在旧证据目录中重跑工具。
旧版 ODE4j 对照单独执行并保留退出码，以下未指定引擎的普通回归命令仅适用于当时的快照。
当前三引擎须分别按[回归说明](../tools/ragdoll/regression.md)验收。

```bash
D=$(mktemp -d /tmp/ddt-functional-XXXXXXXX)
export RAGDOLL_OUT="$D" TMPDIR="$D" PYTHONDONTWRITEBYTECODE=1
./gradlew ragdollModeCheck ragdollCheck spotlessCheck build
bash tools/ragdoll/check.sh -Pddt_ragdoll_jolt=true runGameTestServer --continue
bash tools/ragdoll/check.sh -Pddt_ragdoll_jolt_suite=true runGameTestServer --continue
bash tools/ragdoll/check.sh runGameTestServer --continue
git diff --check
git diff --cached --quiet
```

连续复测采用 `run.sh` 共享隔离构建目录，每轮另建游戏目录与进程。
`loads.gradle` 只替换开发测试副本，`loads/` 含完整观测代码。
下列命令将辅助文件复制至新的证据目录，使用上述 `D`，双端场景不得并行占用端口。

```bash
E=/tmp/ddt-functional-rHqTWMJv
cp -r "$E"/{run.sh,loads.gradle,loads,live-round.sh,probe.py,probe.gradle,api.cp,validate.py} "$D/"
cp "$E"/{Diagnostic.java,Replay.java,ShaftCounterexamples.java,ArchiveLive.java,Corrupt.java} "$D/"
cp "$E"/{suite.sh,prepare.py,compat.sh,Live.java,Watch.java,visual.py,compat-check.py} "$D/"
bash "$D/run.sh" compile -I "$D/probe.gradle" rigProbePath classes testClasses ragdollDevClasses
cp -r "$D/isolated/build/classes/java/main" "$D/api"
uv run --offline --no-project "$D/probe.py" prod > "$D/current.log"
uv run --offline --no-project "$D/validate.py" "$(head -1 "$D/current.log")"
bash "$D/run.sh" load -I "$D/loads.gradle" -Pddt_ragdoll_jolt_suite=true runGameTestServer
bash "$D/live-round.sh" contacts:prod1 drag:prodDrag prepare:prodStd contacts:prod2
bash "$D/suite.sh" > "$D/save.log"; echo $? > "$D/save.rc"
```

`api.cp` 只记录本地已验证 Jolt 编译依赖的位置，迁移时须改为本次 Gradle 解析到的同版本绑定路径。
将校验通过的上述第三方原始发行文件放入新目录并命名为 `ragdoll-deaths.jar`。
执行 `bash "$D/compat.sh" compat1` 与 `uv run --offline --no-project "$D/compat-check.py" compat1`。
`compat.sh` 在启动前再次核对 SHA-512，第三方文件不进入仓库。

```bash
export CHECK_OUT="$D/isolated"
cp "$E"/{frameclock.py,wire.py,contacts.sh,trace.py,checkstep.py} "$D/"
RUN=$(uv run --offline --no-project tools/ragdoll/live.py prepare | tee "$D/clock.dir")
uv run --offline --no-project "$D/frameclock.py" "$RUN"
bash tools/ragdoll/launch.sh "$RUN"
uv run --offline --no-project tools/ragdoll/analyze.py "$RUN"
uv run --offline --no-project "$D/wire.py" clock
bash "$D/contacts.sh" trace3 trace
uv run --offline --no-project tools/ragdoll/contacts.py "$(head -1 "$D/trace3.dir")"
uv run --offline --no-project "$D/checkstep.py" trace3
```

`live-round.sh` 为每个场景分别写入 `.launch`、`.check` 与 `.rc`，须逐一检查，不能只检查外层脚本。
独立历史保留原始失败与证据边界，未以重跑结果覆盖旧记录。
