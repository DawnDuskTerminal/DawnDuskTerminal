package com.dawnduskterminal.modules.creature.jolt.isolated;

import com.dawnduskterminal.modules.creature.entity.RagdollSolver;
import com.dawnduskterminal.modules.creature.jolt.JoltLocalWorld;
import com.dawnduskterminal.modules.creature.jolt.JoltRuntime.Binding;
import com.github.stephengold.joltjni.Jolt;

import java.nio.file.Path;

/** JNI 库随私有类加载器存活，工厂则只在存在租约时存活。 */
public final class JoltBinding implements Binding {
    @Override
    public void load(Path library) {
        if (getClass().getClassLoader() == Binding.class.getClassLoader()
                || getClass().getClassLoader() != Jolt.class.getClassLoader()) {
            throw new IllegalStateException("Jolt 绑定未隔离。");
        }
        System.load(library.toString());
        Binding.verifyAbi(Jolt.versionString(), Jolt.buildType(), Jolt.isDoublePrecision(), Jolt.objectLayerBits());
        Jolt.registerDefaultAllocator();
    }

    @Override
    public void initialize() {
        initialize(Jolt::registerTypes);
    }

    void initialize(Runnable registerTypes) {
        if (!Jolt.newFactory()) {
            throw new IllegalStateException("Jolt 工厂创建失败。");
        }
        try {
            registerTypes.run();
        } catch (RuntimeException | Error failure) {
            try {
                shutdown();
            } catch (RuntimeException | Error cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
    }

    @Override
    public RagdollSolver createWorld(Runnable release) {
        return new JoltWorld(release);
    }

    @Override
    public JoltLocalWorld createLocalWorld(Runnable release) {
        return new JoltLocalBinding(release);
    }

    @Override
    public void shutdown() {
        try {
            Jolt.unregisterTypes();
        } finally {
            Jolt.destroyFactory();
        }
    }
}
