package com.dawnduskterminal.debug;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.level.ChunkEvent;

import java.util.concurrent.atomic.AtomicLong;

/**
 * 区块加载进度计数器：每有一个区块进图就加一
 *
 * <p>只给 {@code mixin/GameTestChunkWaitMixin} 当进展信号用。测试服务器在随机远点摊开上百个未曾生成的区块，
 * 「还在生成」与「卡死了」在单个测试看来都是「自己的区块还没好」，只有全区块范围的计数能区分两者。
 *
 * <p>客户端不计：测试服务器没有客户端，计数只反映服务端生成进度。
 */
public final class ChunkLoadProgress {
    private static final AtomicLong LOADED = new AtomicLong();

    /** 已经进图的区块总数，单调递增 */
    public static long loaded() {
        return LOADED.get();
    }

    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel) {
            LOADED.incrementAndGet();
        }
    }

    private ChunkLoadProgress() {}
}
