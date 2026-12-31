package com.dawnduskterminal.debug;

import com.dawnduskterminal.DawnDuskTerminal;
import com.google.common.collect.MapMaker;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.level.ChunkEvent;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;

/** 仅为本模组注册的测试统计各服务端世界的区块加载进度。 */
public final class ChunkLoadProgress {
    // 弱键按实例身份比较，避免混淆内容相同的测试，也不保留已关闭的世界。
    private static final Set<TestFunction> TESTS =
            Collections.newSetFromMap(new MapMaker().weakKeys().makeMap());
    // 等待测试区块时只比较累计加载次数，避免同一世界中区块的卸载抵消加载进度。
    private static final ConcurrentMap<ServerLevel, AtomicLong> LOADED =
            new MapMaker().weakKeys().makeMap();

    public static void recordRegistration(Class<?> declaringClass, TestFunction function) {
        String root = DawnDuskTerminal.class.getPackageName();
        String owner = declaringClass.getPackageName();
        if (owner.equals(root) || owner.startsWith(root + ".")) {
            TESTS.add(function);
        }
    }

    public static boolean tracks(TestFunction function) {
        return TESTS.contains(function);
    }

    public static long loaded(ServerLevel level) {
        AtomicLong count = LOADED.get(level);
        return count == null ? 0L : count.get();
    }

    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            LOADED.computeIfAbsent(level, ignored -> new AtomicLong()).incrementAndGet();
        }
    }

    private ChunkLoadProgress() {}
}
