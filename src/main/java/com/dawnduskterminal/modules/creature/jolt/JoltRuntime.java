package com.dawnduskterminal.modules.creature.jolt;

import com.dawnduskterminal.modules.creature.entity.RagdollSolver;

import java.io.IOException;
import java.nio.file.Path;

/** 仅管理本模组的 Jolt 工厂。每个世界在创建原生对象前取得租约，并在销毁全部对象后归还。 */
public final class JoltRuntime implements AutoCloseable {
    /** 此接口跨越私有类加载器边界，不暴露 Jolt 类型。 */
    public interface Binding {
        void load(Path library);

        void initialize();

        void shutdown();

        RagdollSolver createWorld(Runnable release);

        JoltLocalWorld createLocalWorld(Runnable release);

        static void verifyAbi(String version, String build, boolean doublePrecision, int layerBits) {
            if (!"8.0.0".equals(version) || !"Release".equals(build) || !doublePrecision || layerBits != 16) {
                throw new IllegalStateException("Jolt ABI 不匹配：需要 8.0.0 ReleaseDp，实际为 " + version + " " + build
                        + " doublePrecision=" + doublePrecision + " objectLayerBits=" + layerBits);
            }
        }
    }

    private static Binding binding;
    private static int leases;
    private static IllegalStateException failure;
    private boolean closed;

    private JoltRuntime() {}

    public static void checkPlatform(String os, String arch) {
        JoltLibrary.Platform.detect(os, arch);
    }

    public static synchronized JoltRuntime acquire(Path cacheDirectory) {
        if (failure != null) {
            throw failure;
        }
        try {
            if (binding == null) {
                binding = JoltLibrary.load(cacheDirectory);
            }
            if (leases == 0) {
                binding.initialize();
            }
            leases++;
            return new JoltRuntime();
        } catch (IOException | ReflectiveOperationException | LinkageError | RuntimeException error) {
            failure = new IllegalStateException("Jolt 初始化失败：" + error, error);
            throw failure;
        }
    }

    public static RagdollSolver openWorld(Path cacheDirectory) {
        JoltRuntime lease = acquire(cacheDirectory);
        try {
            return binding.createWorld(lease::close);
        } catch (RuntimeException | Error failure) {
            lease.close();
            throw failure;
        }
    }

    public static JoltLocalWorld openLocalWorld(Path cacheDirectory) {
        JoltRuntime lease = acquire(cacheDirectory);
        try {
            return binding.createLocalWorld(lease::close);
        } catch (RuntimeException | Error failure) {
            lease.close();
            throw failure;
        }
    }

    ClassLoader loader() {
        synchronized (JoltRuntime.class) {
            if (closed) {
                throw new IllegalStateException("Jolt 租约已归还。");
            }
            return binding.getClass().getClassLoader();
        }
    }

    @Override
    public void close() {
        synchronized (JoltRuntime.class) {
            if (closed) {
                return;
            }
            closed = true;
            if (--leases == 0) {
                try {
                    binding.shutdown();
                } catch (LinkageError | RuntimeException error) {
                    failure = new IllegalStateException("Jolt 工厂释放失败：" + error, error);
                    throw failure;
                }
            }
        }
    }
}
