package com.dawnduskterminal.modules.creature.jolt;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public final class JoltRuntimeTest {
    private JoltRuntimeTest() {}

    public static void main(String[] args) throws Exception {
        for (var platform : JoltLibrary.Platform.values()) {
            if (platform.nativeBytes().length == 0) {
                throw new AssertionError(platform);
            }
        }
        reject(() -> JoltLibrary.Platform.detect("Windows 11", "arm64"), "Windows 11/arm64");
        reject(() -> JoltLibrary.Platform.detect("Linux", "x86"), "Linux/x86");
        reject(() -> JoltRuntime.Binding.verifyAbi("7.0.0", "Release", true, 16), "ABI");
        reject(() -> JoltRuntime.Binding.verifyAbi("8.0.0", "Release", false, 16), "doublePrecision=false");
        reject(() -> JoltRuntime.Binding.verifyAbi("8.0.0", "Debug", true, 16), "Debug");
        reject(() -> JoltRuntime.Binding.verifyAbi("8.0.0", "Release", true, 32), "objectLayerBits=32");
        var platform = JoltLibrary.Platform.detect(System.getProperty("os.name"), System.getProperty("os.arch"));
        Path badCache = Files.createTempDirectory(Path.of("."), "invalid-");
        Path badLibrary = platform.extract(badCache);
        byte[] changed = Files.readAllBytes(badLibrary);
        changed[changed.length - 1] ^= 1;
        Files.write(badLibrary, changed);
        try {
            JoltLibrary.load(badCache);
            throw new AssertionError("不应加载损坏的原生库。");
        } catch (IOException expected) {
            if (!expected.getMessage().contains("缓存校验失败") || !Arrays.equals(changed, Files.readAllBytes(badLibrary))) {
                throw expected;
            }
        }
        System.out.println("PASS Jolt platform, ABI and cache rejection");

        Path cache = Path.of("cache");
        var first = JoltRuntime.acquire(cache);
        Runnable registrationFailure;
        try (first;
                var second = JoltRuntime.acquire(cache)) {
            if (first.loader() != second.loader()) {
                throw new AssertionError("同一进程的 Jolt 工厂应共享。");
            }
            first.close();
            first.close();
            reject(first::loader, "已归还");
            task(second, "JoltScene").run();
            registrationFailure = task(second, "JoltScene$RegistrationFailure");
        }
        registrationFailure.run();
        try (var reopened = JoltRuntime.acquire(cache)) {
            task(reopened, "JoltScene").run();
        }
        try {
            Class.forName("com.github.stephengold.joltjni.Jolt");
            throw new AssertionError("Jolt 绑定泄漏到宿主类路径。");
        } catch (ClassNotFoundException expected) {
            System.out.println("PASS Jolt isolation, overlapping leases and reopen");
        }
    }

    private static Runnable task(JoltRuntime lease, String name) throws ReflectiveOperationException {
        Class<?> scene = lease.loader().loadClass(JoltRuntimeTest.class.getPackageName() + ".isolated." + name);
        return scene.asSubclass(Runnable.class).getConstructor().newInstance();
    }

    private static void reject(Runnable action, String reason) {
        try {
            action.run();
            throw new AssertionError("Jolt 应当拒绝：" + reason);
        } catch (IllegalStateException expected) {
            if (!expected.getMessage().contains(reason)) {
                throw expected;
            }
        }
    }
}
