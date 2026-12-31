package com.dawnduskterminal.client;

import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/** 每个子进程均初始化真实内核，并共享本次测试独占的配置目录。 */
public final class NativeMeshConcurrencyTest {
    private static final String LEGACY = "dawnduskterminal-native.crash-marker";
    // 子进程绕过关闭钩子以保留运行标记，父进程据此退出码区分预定中止与意外失败。
    private static final int HALTED = 23;

    public static void main(String[] args) throws Exception {
        if (args.length == 3) {
            child(Path.of(args[0]), args[1], args[2]);
            return;
        }
        Path root = Files.createTempDirectory("native-mesh-concurrency").toAbsolutePath();
        try {
            exercise(root);
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }

    private static void exercise(Path root) throws Exception {
        FMLPaths.loadAbsolutePaths(root);
        Path config = FMLPaths.CONFIGDIR.get();
        String classpath = System.getProperty("java.class.path");
        writeArgs(root.resolve("launch.args"), classpath);
        writeArgs(
                root.resolve("broken.args"), root.resolve("broken") + System.getProperty("path.separator") + classpath);

        try (var first = launch(root, "load");
                var second = launch(root, "load")) {
            first.await("waiting");
            second.await("waiting");
            first.signal();
            second.signal();
            first.await("loaded");
            second.await("loaded");
            Set<Path> both = markers(config, 2);
            first.finish();
            check(both.containsAll(markers(config, 1)), "首个进程退出后，另一进程的标记未保留");
            run(root, "load");
            markers(config, 1);
            second.finish();
        }
        markers(config, 0);
        verifyRepair(root, config);

        try (var survivor = launch(root, "load")) {
            survivor.signal();
            survivor.await("loaded");
            Set<Path> live = markers(config, 1);
            try (var broken = launch(root, "broken")) {
                broken.signal();
                broken.await("loaded");
                check(live.equals(markers(config, 1)), "加载失败时未立即清理本进程标记，或误删了其他进程的标记");
                broken.finish();
            }
            run(root, "halt");
            Set<Path> crashed = markers(config, 2);
            survivor.finish();
            Set<Path> stale = markers(config, 1);
            check(crashed.containsAll(stale) && !live.equals(stale), "正常退出删除了其他进程的崩溃证据");
            run(root, "blocked");
            run(root, "force");
            run(root, "blocked");
            check(stale.equals(markers(config, 1)), "强制启动改变了崩溃证据");
            Files.delete(stale.iterator().next());
        }
        Path legacy = Files.writeString(config.resolve(LEGACY), "legacy");
        run(root, "blocked");
        run(root, "force");
        run(root, "disabled");
        check(Files.readString(legacy).equals("legacy"), "旧版崩溃标记已改变");
        markers(config, 0);
    }

    private static void writeArgs(Path args, String classpath) throws IOException {
        Files.writeString(args, "-cp \"" + classpath.replace("\\", "\\\\") + "\"");
    }

    private static void verifyRepair(Path root, Path config) throws Exception {
        Path library;
        Path cache = config.resolve("dawnduskterminal/native");
        try (var paths = Files.walk(cache)) {
            var files = paths.filter(Files::isRegularFile).toList();
            check(files.size() == 1, "冷启动后存在多份缓存或临时文件：" + files);
            library = files.getFirst();
        }
        // 仅在加载失败用例的类路径中遮蔽内置库，不改动其他进程正在使用的资源。
        Path platform = cache.relativize(library).getName(0);
        Path broken = Files.createDirectories(root.resolve("broken/native").resolve(platform));
        Files.writeString(broken.resolve(library.getFileName()), "invalid native library");
        byte[] original = Files.readAllBytes(library);
        String digest =
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(original));
        check(library.getParent().endsWith(digest), "缓存路径没有按内核摘要隔离");
        Files.writeString(library.resolveSibling(library.getFileName() + ".sha256"), digest);
        Files.write(library, new byte[original.length]);
        run(root, "load");
        check(Arrays.equals(original, Files.readAllBytes(library)), "同长度损坏库未修复");
        markers(config, 0);
    }

    private static Set<Path> markers(Path config, int expected) throws IOException {
        try (var paths = Files.list(config)) {
            var result = paths.filter(path -> path.getFileName().toString().startsWith(LEGACY + "-"))
                    .collect(Collectors.toSet());
            check(result.size() == expected, "预期运行标记数为 " + expected + "，实际为 " + result);
            return result;
        }
    }

    private static void child(Path root, String mode, String id) throws Exception {
        FMLPaths.loadAbsolutePaths(root);
        if (mode.equals("force") || mode.equals("disabled")) {
            System.setProperty("dawnduskterminal.forceNative", "true");
        }
        if (mode.equals("disabled")) {
            System.setProperty("dawnduskterminal.disableNative", "true");
        }
        Files.createFile(root.resolve(id + "waiting"));
        check(System.in.read() == 1, "未收到加载指令");
        boolean available = NativeMesh.isAvailable();
        String failure = NativeMesh.failureDescription();
        switch (mode) {
            case "broken" -> check(!available && failure.startsWith("[动态库加载] 加载 /native/"), "未触发动态库加载失败：" + failure);
            case "blocked" -> check(!available && failure.startsWith("[崩溃保护]"), "未执行崩溃保护：" + failure);
            case "disabled" -> check(!available && failure.startsWith("[配置]"), "禁用配置未生效：" + failure);
            default -> check(available, "内核加载失败：" + failure);
        }
        Files.createFile(root.resolve(id + "loaded"));
        check(System.in.read() == 1, "未收到退出指令");
        if (mode.equals("halt")) {
            Runtime.getRuntime().halt(HALTED);
        }
    }

    private static void run(Path root, String mode) throws Exception {
        try (var child = launch(root, mode)) {
            child.signal();
            child.await("loaded");
            child.finish();
        }
    }

    private static Child launch(Path root, String mode) throws IOException {
        String id = Files.createTempFile(root, mode, ".child").getFileName().toString();
        var process = new ProcessBuilder(
                        Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                        "@" + root.resolve(mode.equals("broken") ? "broken.args" : "launch.args"),
                        NativeMeshConcurrencyTest.class.getName(),
                        root.toString(),
                        mode,
                        id)
                .redirectOutput(ProcessBuilder.Redirect.INHERIT)
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .start();
        return new Child(root, id, process, mode.equals("halt") ? HALTED : 0);
    }

    private record Child(Path root, String id, Process process, int expectedExit) implements AutoCloseable {
        void signal() throws IOException {
            process.getOutputStream().write(1);
            process.getOutputStream().flush();
        }

        void await(String phase) throws InterruptedException {
            long start = System.nanoTime();
            while (!Files.exists(root.resolve(id + phase))) {
                check(
                        process.isAlive() && System.nanoTime() - start < TimeUnit.SECONDS.toNanos(60),
                        "子进程未进入指定阶段：" + id + phase);
                Thread.sleep(20);
            }
        }

        void finish() throws Exception {
            signal();
            check(process.waitFor(60, TimeUnit.SECONDS) && process.exitValue() == expectedExit, "子进程退出异常：" + id);
        }

        @Override
        public void close() {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }

    private static void check(boolean condition, String detail) {
        if (!condition) {
            throw new AssertionError(detail);
        }
    }
}
