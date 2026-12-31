# 原生网格内核

[返回开发与构建](README.md)

## native 网格内核

native 网格内核由 C++20 实现，是通用变换内核，不识别实体、方块或骨骼。
每个 piece 输入顶点区间、4×4 矩阵、3×3 法线矩阵与法线取反标志。
标志低三位依次对应 X、Y、Z，只对负法线取反，保留 Bedrock 退化平面语义。
Java 侧摊平 Bedrock 几何，每帧收集全部 piece 后一次提交 JNI。
实体与方块实体共用该流程。

### 线程池与亲和性

每个 job 前按线程数把 piece 均分给连续区间，每个 worker 只处理自己的区间，不再争抢共享原子计数器。
线程随线程池销毁自动回收，最后一个引用释放时析构。
Java 侧共享线程池上限为 2，依据是 712 个 piece 的扫描在参考机器上 4 线程反而更慢。
CPU 亲和性默认关闭，仅当 `DAWNDUSKTERMINAL_NATIVE_AFFINITY=1` 时启用。
Windows 使用能感知处理器组的亲和设置，Linux 从进程允许的 CPU 集合中选取 CPU。
macOS 没有公开的硬亲和 API，该环境变量无效。
硬亲和可能让每帧被唤醒的 worker 绑在停核的 CPU 上，实测多线程时可能变慢，不确定机器拓扑时不要开启。

### SIMD 分发与数值检查

| 内核 | 平台 | 每批顶点 |
|---|---|---|
| `scalar` | 全平台，兼作余数处理 | 1 |
| `sse2` | x86-64 基线 | 4 |
| `avx2+fma` | CPU 与操作系统均支持的 x86-64 | 8 |
| `neon` | aarch64 基线 | 4 |

顶点采用 AoS，每个顶点连续 8 个 float；SIMD 在转置后计算六个通道，再转回原布局。
SoA 原型在同套 benchmark 上更慢，生产代码保留 AoS。
负法线取反使用比较掩码与符号位异或，`-0` 与 `NaN` 不翻转。
x86-64 通过 CPUID 检查 SSE2、AVX、FMA 与 AVX2，再用 XGETBV 确认 XCR0 的 SSE、YMM 位均已设置。
AVX2 路径单独按该指令集编译，基线目标不得含 AVX 指令。
运行期仅选择一次内核入口，不使用 Windows 与 macOS 不支持的 ELF ifunc 或按目标克隆机制。

选择前以 16 个固定顶点及非单位矩阵同标量比对，再用 13 个顶点检查尾部路径。
分别检查无取反与 X、Y、Z 单轴取反，容差按量级采用 `1e-4` 相对阈值。
超差时回退标量，选中内核可在加载日志中查询。

`tools/native/benchmark.cpp` 与内核共用同一套探针填充与容差。
编译需要 JDK 的 `include` 与仓库平台头文件；Windows 示例为：

```text
zig c++ -O3 -std=c++20 -D_LIBCPP_ENABLE_EXPERIMENTAL -I<JDK>/include \
  -Isrc/main/native/win32 tools/native/benchmark.cpp -o benchmark
```

Linux 与 macOS 将头文件目录改为 `src/main/native/posix`。
基准同时报告各内核误差、大块吞吐、712 个 24 顶点 piece 的逐帧耗时与 1 至 16 线程扫描。
无取反与三轴取反均须检查；评估游戏收益应以多 piece 路径为准，不能只测大块吞吐。
性能结果依赖机器和编译器，不写入面向玩家的说明。

`tools/native/fuzz_abi.cpp` 使用伪造的 JNI 调用表覆盖异常输入。
覆盖空数组、长度不匹配、负 count、缓冲容量不足、越界 piece 与 NaN/Inf 顶点。
Linux 与 macOS 使用 clang libFuzzer；Windows 以 `-DDDT_FUZZ_STANDALONE` 编译后运行固定畸形语料。
该工具只在本机运行，不打包进 jar。

### 五平台单文件构建

`installZig` 自动下载工具链至 Gradle 用户目录 `ddt-zig/<version>`，无需预装编译器。
工具链及 `ddt-zig-cache/` 缓存须位于工程目录之外，避免受目录权限限制而出现 `manifest_create AccessDenied`。
下载支持断点续传、重试、zip/xz 结构检查及官方 SHA-256 验证。
中断后保留包以便续传；不能跳过哈希验证或将残缺包当作可用缓存。
使用 `-Pddt_zig_version=0.13.0` 指定版本，非内置版本须在构建脚本中补充官方哈希。
也可显式传入 `-Pddt_zig_sha256=<hex>`，不得无校验下载。
必要时可从可信镜像取得同一工具链并核验官方哈希，解压到 `~/.gradle/ddt-zig/<version>` 后复用。

| target | triple | 产物 |
|---|---|---|
| `windows-x86_64` | `x86_64-windows-gnu` | `ddt_native.dll` |
| `linux-x86_64` | `x86_64-linux-gnu.2.17` | `libddt_native.so` |
| `linux-aarch64` | `aarch64-linux-gnu.2.17` | `libddt_native.so` |
| `macos-x86_64` | `x86_64-macos` | `libddt_native.dylib` |
| `macos-aarch64` | `aarch64-macos` | `libddt_native.dylib` |

执行 `./gradlew build` 时，`buildNative` 在任一受支持的宿主上使用 Zig 依次交叉编译五个目标。
`processResources` 将 `build/native/<target>/` 中的库纳入 jar 的 `native/<target>/`。
临时产物放在 `build/tools/native-work`，只复制目标库，不能把 Windows `.lib` 或 `.pdb` 打包。
`jni.h` 来自构建 JDK，`jni_md.h` 使用仓库 `win32` 或 `posix` 版本。
Windows DLL 使用 MinGW 目标构建，只依赖 UCRT 与 `kernel32.dll`，不得依赖 `libwinpthread-1.dll`。
任一目标失败即构建失败，发布流程再次检查五个平台库，玩家只需要一个 jar。

### ABI 协议

Java 侧、C++ 内核与导出函数声明的 ABI 版本号必须一致，当前为 3。
Gradle 属性以 `-DDDT_NATIVE_ABI_VERSION` 传给 C++ 构建，`verifyNativeAbi` 已挂入 `check`。
加载后比对原生 ABI 版本与顶点、矩阵、法线的浮点布局常量。
随后以两条顶点及单位矩阵作真实调用探针，逐 float 比较输入与输出，并取回选中的内核名。
JNI 签名、参数含义、顶点或 piece 布局、返回值语义变化时，必须同步升级协议版本。

矩阵、法线与 piece ID 使用直接缓冲，不能改回每 piece 拷贝的 Java 数组。
批量缓冲只在构造或扩容时分配；容量超过初始 1024 段时，扩容须搬运已收集数据。
不得每帧分配缓冲或在中途扩容时丢弃先前矩阵。
Java 21 的 FFM 仍为 preview，玩家启动不能要求 `--enable-preview`，发布产物继续使用 JNI。

### native 的失败与安全模式

| 阶段 | 失败 | 处理 |
|---|---|---|
| 加载 | 平台或资源缺失、动态库加载失败 | 记录警告并禁用 native |
| 校验 | ABI、布局或真实调用探针失败 | 记录错误并禁用 native |
| 运行 | JNI 异常、负错误码或失效句柄 | 整个进程熔断，当帧回退 Java |
| 硬崩溃 | SIGSEGV 等无法在进程内捕获的错误 | 下次启动依据崩溃标记禁用 native |

Java 回退沿用原有的立方体渲染路径，不在 native 内核内另写一套变换。
native 仅重试几何输出，不能重复实体事件、动画推进、牵引绳、图层或名称栏。
关闭开关、启动参数和崩溃标记的恢复步骤统一见 [render 配置](configuration.md#render)。

内核缓存在 `config/dawnduskterminal/native/` 下，按平台、模组版本与库文件的 SHA-256 摘要隔离。
复用前须核对库文件本身的摘要，不能依据文件长度或旁路摘要判定。
缓存缺失或损坏时，进程在同一目录写入独立的临时文件，关闭并校验后再以原子操作发布。
发布失败时，仅当目标库通过复核才可复用，否则回退至 Java。

各进程在加载动态库前分别创建运行标记，并持有对应的独占锁。
目录锁协调各进程对标记的检查、创建与清理，锁文件 `config/dawnduskterminal-native.lock` 可长期保留。
正常退出或加载失败时仅删除本进程的标记，其他进程仍持锁的标记不视为崩溃证据。
排查硬崩溃时先保留标记并使用 Java 路径，确认原因和稳定性后再按配置专题恢复。

所有 native 导出函数捕获全部 C++ 异常并返回错误码，异常不能穿过 JNI。
句柄采用自增 ID 而非裸指针，失效、重复释放与类型错误返回统一的无效句柄错误码，不解引用失效地址。
创建网格时验证每段偏移与计数不越过顶点数组；执行变换时验证直接缓冲容量、输出容量与 piece ID 范围，
不得为精简删除这些检查。

故障注入检查使用独立 native 命名空间，详见 [游戏内测试](testing.md#游戏内测试)。
它必须加载真实内核并检查失效句柄触发熔断且不写出部分顶点。
服务端检查不能替代客户端对事件次数、动画连续性、画面与重载资源释放的验收。
