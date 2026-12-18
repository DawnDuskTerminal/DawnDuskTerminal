# 布娃娃回归与历史配对压测

当前三引擎回归见[验收命令](regression.md)，快速夹具与双端观测见[实验脚本](#实验脚本)。

## 历史配对压测

本节至 P0-C 的命令仅用于历史快照，旧版本依赖的 ODE4j 须在相应离线缓存中备齐。
固定提交导出沿用当时的参数，不传当前引擎选项；`stack-escape` 还须使用当时的候选工作树。
在仓库根目录运行以下命令，默认仅验证一轮。
需要 Git、uv、Python 3.12 以上版本、Java 21 及完整的 Gradle 离线缓存。

```bash
uv run --offline --no-project tools/ragdoll/paired.py --rounds 1
```

脚本首行输出新的临时目录，以下命令中的 `OUT` 指该目录。
复算会更新该目录内的 `summary.tsv`，不会启动服务端。

```bash
uv run --offline --no-project tools/ragdoll/paired.py --summarize "$OUT"
```

## 隔离与复现

脚本从固定提交 `bc47d04` 导出两份源码，仅 `stack-escape` 候选使用工作树中的物理实现与测试。
两版均将上限临时提高至 32，替换测试入口并添加相同的计时逻辑。
默认候选 `iter32` 仅在物理世界与离线探针中将迭代次数从 48 改为 32。
指定 `--candidate arms8` 时比较 10 段与 8 段，两版均保持 48 次迭代。
8 段候选仅合并双臂，按质量加权计算质心与半径，按合并后的胶囊重新计算转动惯量。
运行骨架和离线探针分别依据各自的原始尺寸合并，不共用胶囊参数。
每轮每版启动一个独立的离线 GameTest 服务端，首轮先运行基线版，后续轮次交替顺序。
服务端不按实际时钟限速，不连接客户端，压测不替代离线探针或常规回归测试。

每个场景的 ODE 随机种子重置为 591，场景起始时间相隔 520 刻。
世界种子与场地原点记录在日志的 `DDT_ORIGIN` 行，绝对坐标由 GameTest 分配。
静止组在石质地面按每行 8 具投放，横向间隔 3 格，纵向间隔 6 格。
密集组在 1×3、深 4 格的窄坑中分层投放，每层至多 3 具，朝向交替。

| 场景编号 | 负载 | 预热刻数 | 采样刻数 |
|---|---|---:|---:|
| 0 | 8 具静止 | 300 | 150 |
| 1 | 32 具静止 | 300 | 150 |
| 2 | 6 具密集活动 | 100 | 100 |
| 3 | 8 具密集活动 | 100 | 100 |

## 8 段实验复现

以下两条命令分别生成行为验证副本和执行三轮压测，输出目录不同。

```bash
uv run --offline --no-project tools/ragdoll/paired.py --candidate arms8 --prepare-behavior
uv run --offline --no-project tools/ragdoll/paired.py --candidate arms8 --rounds 3
```

将 `OUT` 设为第一条命令输出的目录。
行为副本保留原有上限、六项测试及探针断言，不插入计时代码。
两版探针与候选五轮回归分别运行，任一轮失败均须记录。

```bash
for version in arms10 arms8; do
  (cd "$OUT/$version" && ./gradlew ragdollPhysicsProbe --offline)
done
for i in 1 2 3 4 5; do
  (cd "$OUT/arms8" && ./gradlew runGameTestServer -Pddt_ragdoll_dev=true -Pgametest_directory="$OUT/game-$i" --offline)
done
```

## 全休眠跳过实验复现

```bash
uv run --offline --no-project tools/ragdoll/paired.py --candidate sleep-skip --prepare-behavior
uv run --offline --no-project tools/ragdoll/paired.py --candidate sleep-skip --rounds 3
```

将 `OUT` 设为第一条命令输出的行为副本目录。
`base` 保留原始六项测试，`skip` 新增半砖抬升与静止姿态及寿命两项测试。
候选在刷新地形后检查全场休眠状态，并在新建地形碰撞体时唤醒邻近尸体。
离线探针未修改，不直接覆盖候选的维度级跳过逻辑。

```bash
(cd "$OUT/skip" && ./gradlew ragdollPhysicsProbe --offline)
for i in 1 2 3 4 5; do
  (cd "$OUT/skip" && ./gradlew runGameTestServer -Pddt_ragdoll_dev=true -Pgametest_directory="$OUT/game-$i" --offline)
done
```

第二条命令输出的压测目录中，逐刻 TSV 增加 `skipped`、`collide_calls` 和 `solve_calls`。
汇总表中的三列分别为跳过刻数、空间碰撞检测次数和求解次数的总和。
只有候选跳过且全部休眠时，碰撞和求解计时、调用次数与接触对数才应同时为零。
未跳过时每刻必须执行三次空间碰撞检测与三次求解，地形和发布计时始终须为正。
候选静止组须在整个采样窗口内均跳过，密集活动组不得跳过。

## P0-B 地形重叠候选（堆叠场景未通过验收）

```bash
uv run --offline --no-project tools/ragdoll/paired.py --candidate overlap-fix --prepare-behavior
```

将 `OUT` 设为上述命令输出的临时目录。
`base` 为原始版本，`skip` 为保留全休眠跳过逻辑并增加整具平移的候选。
在 `skip` 中运行以下命令，使用新的运行目录并保留完整日志。

```bash
(cd "$OUT/skip" && ./gradlew ragdollPhysicsProbe --offline)
(cd "$OUT/skip" && ./gradlew runGameTestServer -Pddt_ragdoll_dev=true -Pgametest_directory="$OUT/game-1" --offline)
```

候选只处理上一刻已覆盖区域中新增或变化的非空碰撞形状。
实际穿透大于 0.04 格时，按 1/32 格步长依次检查六个轴向，最多检查 40 级。
水平候选额外抬高 1/64 格，搜索结果不保证是任意方向的最短位移。
若无可行结果，恢复试探前的刚体位置并输出 `DDT_NO_ESCAPE`，不删除尸体。

`DDT_SLAB` 记录半砖场景的升幅和最大地形穿透。
须按测试批次检查 `DDT_NO_ESCAPE`，不能仅依据 Gradle 的成功状态判定通过。
`escape_closed` 故意封闭空间，预期触发回退；`escape_stack` 出现相同记录时须停止验收。
当前堆叠用例仅限制尸体之间的穿透，尚未断言相对地形的残余穿透。
待行为问题解决后再验证 `--candidate overlap-fix --rounds 3`，不得沿用 P0-A 的性能结果。

## P0-C 双具协同脱离实验

```bash
uv run --offline --no-project tools/ragdoll/paired.py --candidate stack-escape --prepare-behavior
```

将 `OUT` 设为输出的全新临时目录，`base` 为固定提交 `bc47d04` 的副本。
`skip` 从工作树读取 `RagdollPhysicsWorld.java`、`RangerRagdollPose.java`、`RangerCorpseEntity.java`、
`RangerCorpseTests.java`、`RagdollEntityMoveMixin.java`、`dawnduskterminal.ragdoll.mixins.json` 与 `build.gradle`。
其余文件沿用基线，不包括客户端视觉交接改动。
行为副本不插桩，脚本逐字节核对上述源码，并将 SHA-256 摘要写入 `commands.txt`。
基线中不存在的文件（姿态、移动注入与开发专用 Mixin 配置）标记为 `absent`。
移动注入只随行为副本导出，压测副本仍保留基线代码且不含移动实体。
基线中不存在的姿态文件标记为 `absent`。
未提交的修改也会进入候选副本，复现实验时须保留与摘要对应的工作树版本。

```bash
(cd "$OUT/skip" && ./gradlew ragdollPhysicsProbe --offline --console=plain) > "$OUT/probe.log" 2>&1
for i in 1 2 3 4 5; do
  (cd "$OUT/skip" && ./gradlew runGameTestServer -Pddt_ragdoll_dev=true \
    -Pgametest_directory="$OUT/game-$i" --offline --console=plain) > "$OUT/test-$i.log" 2>&1
  printf '第 %s 轮退出码：%s\n' "$i" "$?"
done
```

每轮 13 项，短窗口在第 470 刻换块，长窗口在第 400 刻换块，所有回调均预先注册。
堆叠测试逐刻断言穿透深度，不再输出逐刻诊断。
尸体间穿透每刻须小于 0.04 格，地形穿透从第 25 刻起也须小于 0.04 格。
长窗口另要求第 90 刻双方均已休眠。

单具向上移动受阻时，独立检查该位置的尸体接触，不以碰撞回调的首个阻挡对象为准。
仅当存在唯一阻挡尸体且原位置存在承重接触时，才尝试双具同步上移。
若搜索步长将跨越新增支撑面，先检查下层底部贴合支撑面的位移，避免上移后悬空。

无解时通过模组日志记录 `DDT_NO_ESCAPE` 警告。
须按批次核对警告，完全封闭用例预期触发回退，堆叠用例触发回退时须停止验收。

五轮独立回归通过后运行以下命令，`base` 为固定提交，`skip` 为完整组合候选。

```bash
uv run --offline --no-project tools/ragdoll/paired.py --candidate stack-escape --rounds 3
```

该压测复用全休眠跳过实验的调用计数与校验规则，不测量批量新增地形的瞬时开销。
脚本对两版物理世界使用相同的计时与计数逻辑，仅候选另行标记实际跳过的刻。
运行前分别依据基线与工作树源码核对插桩结果，并检查替换后的压测入口完全一致。
压测两侧均从基线生成测试夹具，不使用工作树的动作测试。
该夹具不模拟运动中死亡，不能据此估算非站姿的初始化开销。

## 实验脚本

以下脚本位于 `tools/ragdoll/`，在仓库根目录或任意目录均可调用。
脚本从自身位置推导仓库根目录，默认输出到仓库内的 `tmp/ragdoll/`。
设置环境变量 `RAGDOLL_OUT` 或传入 `--out=目录` 可覆盖输出根目录。
公共前置条件：Java 21、uv、完整的 Gradle 离线缓存，以及已生成的 `build/moddev` 与主源集构建产物。
首次使用或更换版本后先重新生成运行参数和类路径，不能沿用旧版 `legacy` 文件。
当前工具从 `GRADLE_USER_HOME` 读取暮色森林和 MixinExtras，不需要旧物理库。

```bash
./gradlew --offline -Pddt_ragdoll_dev=true classes processRagdollDevResources \
  prepareGameTestServerRun prepareClientRun prepareServerRun
```

### 环境变量

`env.sh` 供其他脚本或交互命令加载，不单独执行。

```bash
source tools/ragdoll/env.sh
```

加载后导出 `RAGDOLL_ROOT`、`RAGDOLL_OUT`、`TMPDIR` 与 `UV_CACHE_DIR`。
同时提供 `run` 函数，等价于 `uv run --offline --no-project`。

### 隔离回归：check.sh

`check.sh` 为 Gradle 命令分配独立的构建目录、项目缓存与 GameTest 实例目录。
`check.gradle` 将 `buildDirectory` 重定向至该实例目录，二者必须放在同一目录。
输出目录为 `$RAGDOLL_OUT/check-XXXXXXXX`，标准输出给出目录路径，日志写入其 `gradle.log`。

```bash
bash tools/ragdoll/check.sh -Pddt_ragdoll_engine=jolt spotlessCheck ragdollPhysicsProbe runGameTestServer --continue
```

### 快速夹具：run.py

`run.py` 直接调用 `javac` 编译开发源集与探针，并启动 GameTest 服务端，不经过 Gradle。
`probe.java.inc` 为推压场景探针，`RangerCorpseTests.java` 提供地面与投放辅助方法。
模式为 `test`、`prepare` 或 `compile`，输出目录为 `$RAGDOLL_OUT/stack-XXXXXXXX`。
`run.py test` 与 `live.py test` 必须显式指定 `jolt`、`rapier` 或 `frostfleee`，不传参数时显示用法。
两者均检查 `RAGDOLL_SUITE` 的引擎和服务端模式，并要求测试全部通过。
前者以 18 项堆叠探针替换 29 项游侠用例，共 37 项；后者运行完整的 48 项普通开发测试。
`compile` 仅编译，`prepare` 生成双端启动文件，两种模式均不指定测试引擎。
该夹具来自 P2 推压实验，探针已改为当前实体类 `RagdollCorpseEntity`，其余辅助方法沿用当前源码。

```bash
source tools/ragdoll/env.sh
uv run --offline --no-project tools/ragdoll/run.py test rapier
uv run --offline --no-project tools/ragdoll/live.py test frostfleee
uv run --offline --no-project tools/ragdoll/run.py compile --out=/path/to/output
```

### 双客户端实机：live.py、launch.sh、analyze.py

[受限回归与实机用法](regression.md)列出离线预检、Jolt 套件、独立卸载和双客户端启动条件。
普通 `check.sh` 和 `launch.sh` 不提供受限入口的运行时网络防护。

### 客户端安全试放：placement.py

使用[受限入口](regression.md)的 `live` 子命令复测试放和分段初速度，使用 `verify` 只读复查。
试放还须逐端目检截图。

### 双端接触：contacts.py

下列命令沿用 `live.py` 的隔离构建和启动条件。
`ContactLive.java.inc` 执行单人前进、双人并行、迎面碰撞与击退、原版小麦引诱四轮场景。
每轮另有三组启用人工智能的牛，分别位于半砖台阶、两格宽的窄坑与水槽。
前三轮通过寻路器指定目的地，最后一轮仅由原版目标选择器驱动。
客户端使用真实前进按键，未直接提交服务端位置或尸体姿态。

```bash
RUN=$(uv run --offline --no-project tools/ragdoll/live.py contacts)
bash tools/ragdoll/launch.sh "$RUN"
uv run --offline --no-project tools/ragdoll/contacts.py "$RUN"
```

`contact_probe.py` 只为本轮编译副本加入记录，未改动运行时的类加载边界。
`server/contact.tsv` 前三列为场景编号、相对刻、事件名。
`plan` 为每次原版试移，`merge` 为同源合包，`motion` 为地形裁剪后参与接触的位移。
`hit` 与 `share` 是接触候选及冲量份额，不能用作施力证明。
`impulse` 的末两列是提交值及由同一刚体施力前后的线速度差乘以质量得到的实测值。
`reply` 记录活体的原速度、响应增量、合成速度及待发击退标志。
`pose` 分开记录服务端实时根段、整具休眠、地形穿透和发布姿态。
两端的 `client-events-*.csv`、`frames.tsv`、`draws.tsv` 分别记录本机速度、同步姿态和插值采样。
双人同刻移动不保证同子步接触，也不能由最终位移反推冲量。
未取得要求的同子步冲量、击退合速度、双向响应或末帧时，检查以非零状态退出。

### 多人拖动与两种僵尸：drag.py

下列命令使用与 `contacts.py` 相同的隔离环境。

```bash
RUN=$(uv run --offline --no-project tools/ragdoll/live.py drag)
bash tools/ragdoll/launch.sh "$RUN"
uv run --offline --no-project tools/ragdoll/drag.py "$RUN"
```

两个客户端分别提交左前臂和右前臂拖动指令，随后由服务端按各自的玩家上下文测试同段拖动与释放。
`server/drag.tsv` 记录命令结果、分段、拖动人数、冲量和实测速度变化。
`client*/drag.tsv` 记录原死亡模型取消、真实绘制的外观、装备、四肢顶点数量与插值姿态。
松手后以两种尸体各自的休眠终态核对双端实际绘制，之后再检查断线、到期和清除。
原版幼年僵尸不应创建尸体；第二端断线后新增的清除用成年僵尸仅由第一端接收。

### 性能汇总：perf.py

`perf.py` 读取服务端日志中的 `DDTPERF` 与 `DDTSYNC` 行，按场上尸体构成输出耗时分位与同步载荷。

```bash
uv run --offline --no-project tools/ragdoll/perf.py tmp/ragdoll/p42/perf-2.log
```

## 历史配对压测的输出与判定

- `commands.txt` 记录基线提交、改动文件摘要及各轮 Gradle 命令。
- `run-轮次-迭代数.log` 保存服务端日志；同名 TSV 记录逐刻原始数据，耗时单位为纳秒。
- `summary.tsv` 按场景输出最近秩 P95（毫秒）、数量中位数及超过 50 ms 的刻数与总刻数。

整刻耗时取服务端刻前后事件之间的时间，系统耗时取物理世界 `tick()` 主体耗时。
地形刷新、碰撞与约束生成、求解、姿态发布分别计时，求解不含约束清理。
接触对按每个子步产生接触的几何体对累计，`inter` 仅计不同尸体之间的接触。
`active_mask` 按尸体列表顺序记录活动位，`always_active` 表示整个窗口持续活动的尸体数。

静止场景要求每刻全部休眠且尸体之间无接触，密集场景要求每刻全部活动且存在尸体间接触。
若条件不满足，须保留原始记录并分析失败原因，不得舍弃退化轮次。
状态有效仅表示该场景符合采样条件，比较前仍须检查两版负载和场地差异。
本工具重建了测量口径，不应与旧脚本的历史数据直接比较。
临时目录可能被系统清理，长期留存时应另存命令、日志与 TSV。
