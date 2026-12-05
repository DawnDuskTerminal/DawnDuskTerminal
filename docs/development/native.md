# 原生网格内核

[返回开发与构建](README.md)

## native 网格内核

`src/main/native/ddt_native.cpp` 是 C++17 与 `std::thread` 实现的通用变换内核，不识别实体、方块或骨骼。
每个 piece 输入顶点区间、4×4 矩阵、3×3 法线矩阵与法线取反标志。
标志低三位依次对应 X、Y、Z，只对负法线取反，保留 Bedrock 退化平面语义。
`NativeGeoMesh` 摊平 Bedrock 几何，`NativeMeshBatch` 每帧收集后一次提交 JNI。
实体与方块实体共用该流程。

### SIMD 分发与数值检查

| 内核 | 平台 | 每批顶点 |
|---|---|---|
| `scalar` | 全平台，兼作余数处理 | 1 |
| `sse2` | x86-64 基线 | 4 |
| `avx2+fma` | CPU 与操作系统均支持的 x86-64 | 8 |
| `neon` | aarch64 基线 | 4 |

顶点采用 AoS，每个顶点连续 8 个 float；SIMD 在转置后计算六个通道，再转回原布局。
负法线取反使用比较掩码与符号位异或，`-0` 与 `NaN` 不翻转。
x86-64 通过 CPUID 检查 SSE2、AVX、FMA 与 AVX2，再用 XGETBV 确认 XCR0 的 SSE、YMM 位均已设置。
AVX2 函数单独使用 `target("avx2,fma")`，基线编译不得含 AVX 指令。
运行期仅选择一次函数指针，不使用 Windows、macOS 不支持的 ELF ifunc 或 `target_clones`。

选择前以 16 个固定顶点及非单位矩阵同标量比对，再用 13 个顶点检查尾部路径。
分别检查无取反与 X、Y、Z 单轴取反，容差由 `withinKernelTolerance` 按量级采用 `1e-4` 相对阈值。
超差时回退标量，选中内核可在加载日志或 `NativeMesh.kernelName()` 查询。

`tools/native/benchmark.cpp` 直接包含产物内核，共用 `fillKernelProbe` 与同一容差。
编译需要 JDK 的 `include` 与仓库平台头文件；Windows 示例为：

```text
zig c++ -O3 -std=c++17 -I<JDK>/include -Isrc/main/native/win32 tools/native/benchmark.cpp -o benchmark
```

Linux 与 macOS 将头文件目录改为 `src/main/native/posix`。
基准同时报告各内核误差、大块吞吐和 712 个 24 顶点 piece 的逐帧耗时。
无取反与三轴取反均须检查；评估游戏收益应以多 piece 路径为准，不能只测大块吞吐。
性能结果依赖机器和编译器，不写入面向玩家的说明。

### 五平台单文件构建

`installZig` 自动下载工具链至 Gradle 用户目录 `ddt-zig/<version>`，无需预装编译器。
工具链及 `ddt-zig-cache/` 缓存须位于工程目录之外，避免受目录权限限制而出现 `manifest_create AccessDenied`。
下载支持断点续传、重试、zip/xz 结构检查及官方 SHA-256 验证。
中断后保留包以便续传；不能跳过哈希验证或将残缺包当作可用缓存。
使用 `-Pddt_zig_version=0.13.0` 指定版本，非内置版本须补充 `zigKnownSha256`。
也可显式传入 `-Pddt_zig_sha256=<hex>`，不得无校验下载。
必要时可从可信镜像取得同一工具链并核验官方哈希，解压到 `~/.gradle/ddt-zig/<version>` 后复用。

| target | triple | 产物 |
|---|---|---|
| `windows-x86_64` | `x86_64-windows-gnu` | `ddt_native.dll` |
| `linux-x86_64` | `x86_64-linux-gnu.2.17` | `libddt_native.so` |
| `linux-aarch64` | `aarch64-linux-gnu.2.17` | `libddt_native.so` |
| `macos-x86_64` | `x86_64-macos` | `libddt_native.dylib` |
| `macos-aarch64` | `aarch64-macos` | `libddt_native.dylib` |

`./gradlew build` 在任意宿主编译全部五个平台，并将 `build/native/<target>/` 打入 jar 的 `native/<target>/`。
临时产物放在 `build/tools/native-work`，只复制目标库，不能把 Windows `.lib` 或 `.pdb` 打包。
`jni.h` 来自构建 JDK，`jni_md.h` 使用仓库 `win32` 或 `posix` 版本。
Windows DLL 只依赖 UCRT 与 `kernel32.dll`，不得依赖 `libwinpthread-1.dll`。
任一目标失败即构建失败，发布流程再次检查五个平台库，玩家只需要一个 jar。

### ABI 协议

`NativeMesh.ABI_VERSION`、native 的 `ddt::kAbiVersion` 与 `ddt_native_abi_version` 必须一致，当前为 3。
Gradle 属性以 `-DDDT_NATIVE_ABI_VERSION` 传给 C++，`verifyNativeAbi` 已挂入 `check`。
加载后比对 `nativeAbiVersion`、`nativeVertexFloats`、`nativeMatrixFloats` 与 `nativeNormalFloats`。
随后以两条顶点及单位矩阵作真实调用探针，逐 float 比较输入与输出，`nativeKernelName` 返回选中内核。
JNI 签名、参数含义、顶点或 piece 布局、返回值语义变化时，必须同步升级协议版本。

矩阵、法线与 piece ID 使用直接缓冲，不能改回每 piece 拷贝的 Java 数组。
`NativeMeshBatch` 只在构造或扩容时分配；容量超过初始 1024 段时，`growInputs` 须搬运已收集数据。
不得每帧分配缓冲或在中途扩容时丢弃先前矩阵。
Java 21 的 FFM 仍为 preview，玩家启动不能要求 `--enable-preview`，发布产物继续使用 JNI。

### native 的失败与安全模式

| 阶段 | 失败 | 处理 |
|---|---|---|
| 加载 | 平台或资源缺失、`System.load` 失败 | 记录警告并禁用 native |
| 校验 | ABI、布局或真实调用探针失败 | 记录错误并禁用 native |
| 运行 | JNI 异常、负错误码或失效句柄 | 整个进程熔断，当帧回退 Java |
| 硬崩溃 | SIGSEGV 等无法在进程内捕获的错误 | 下次启动依据崩溃标记禁用 native |

Java 回退使用 `YsmEntityRenderer#renderCubesOfBone`，不是 `NativeMesh` 内另写一套变换。
native 仅重试几何输出，不能重复实体事件、动画推进、牵引绳、图层或名称栏。
关闭开关、启动参数和崩溃标记的恢复步骤统一见 [render 配置](configuration.md#render)。
崩溃标记须在接触 native 库前建立，正常退出时由 `deleteOnExit` 删除。
排查硬崩溃时先保留标记并使用 Java 路径，确认原因和稳定性后再按配置专题恢复。

所有 native 导出函数在 `try/catch(...)` 内返回错误码，C++ 异常不能穿过 JNI。
句柄采用自增 ID 而非裸指针，失效、重复释放与类型错误返回 `kInvalidHandle`，不解引用失效地址。
`nativeCreateMesh` 验证每段 `offset/count` 不越过顶点数组。
`nativeTransform` 验证直接缓冲容量、输出容量与 piece ID 范围，不得为精简删除这些检查。

故障注入检查使用独立 native 命名空间，详见 [游戏内测试](testing.md#游戏内测试)。
它必须加载真实内核并检查失效句柄触发熔断且不写出部分顶点。
服务端检查不能替代客户端对事件次数、动画连续性、画面与重载资源释放的验收。
