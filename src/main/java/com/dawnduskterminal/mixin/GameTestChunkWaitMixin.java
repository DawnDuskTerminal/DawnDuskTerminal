package com.dawnduskterminal.mixin;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.debug.ChunkLoadProgress;
import net.minecraft.Util;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestTimeoutException;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;

/**
 * 测试区块等待实体刻资格停滞超时后明确失败，避免跳过准备条件或无限等待。
 *
 * <p>原版只在区块就绪后推进测试超时，因此此处另设墙钟期限。
 * 注入点位于原版刻的末尾，使刚刚就绪的区块优先进入正常执行路径。
 *
 * <p>期限按「停滞」而不是「总时长」计：一个批次的上限是 50 个测试，在随机远点摊开上百个未曾生成的区块，
 * 生成这些区块要好几秒是常态，按总时长计就会在生成尚在推进时误判。
 * 本模组注册的测试仅以所在服务端世界的区块加载事件重置期限，
 * 连续 {@link #DDT$STALL_MILLIS} 毫秒没有区块加载才判定失败。
 *
 * <p>期限取 15 秒而不是 5 秒：区块生成跑在共用的 {@code ForkJoinPool} 上，暮色森林维度里
 * {@code BiomeDensitySource} 的逐列采样很慢，传送门那批测试留下的暮色区块会在后续批次期间继续占用线程池，
 * 实测有整批区块连续 5 秒以上没有一个完成。5 秒会把这正常的排队当成死锁。
 *
 * <p>不能用已加载区块句柄数（{@code ChunkMap#size}）当信号：句柄在票据出现时就已计入，
 * 计数在生成开始前就饱和，生成再久也不会变化。
 *
 * <p>等待超时必须通知监听器，否则后续测试批次仍无法启动。
 */
@Mixin(GameTestInfo.class)
public abstract class GameTestChunkWaitMixin {
    /** 停滞期限使用墙钟毫秒，不受测试服务器的刻速率影响 */
    @Unique
    private static final long DDT$STALL_MILLIS = 15000L;

    @Shadow
    private boolean chunksLoaded;

    @Shadow
    @Final
    private Collection<GameTestListener> listeners;

    /** 上一次观察到区块进图的墙钟时刻，{@code -1} 表示尚未取样 */
    @Unique
    private long ddt$lastProgressMillis = -1L;

    /** 上一次取样时的区块加载计数，{@code -1} 表示尚未取样 */
    @Unique
    private long ddt$loadedChunks = -1L;

    @Inject(method = "tick", at = @At("RETURN"))
    private void ddt$failWhenChunkLoadingStalls(GameTestRunner runner, CallbackInfo ci) {
        GameTestInfo self = (GameTestInfo) (Object) this;
        if (this.chunksLoaded || self.isDone() || !ChunkLoadProgress.tracks(self.getTestFunction())) {
            return;
        }
        long now = Util.getMillis();
        long loaded = ChunkLoadProgress.loaded(self.getLevel());
        if (this.ddt$lastProgressMillis < 0L || loaded != this.ddt$loadedChunks) {
            this.ddt$lastProgressMillis = now;
            this.ddt$loadedChunks = loaded;
            return;
        }
        long stalled = now - this.ddt$lastProgressMillis;
        if (stalled < DDT$STALL_MILLIS) {
            return;
        }
        self.fail(new GameTestTimeoutException("No chunk finished loading for " + stalled
                + " ms while waiting for entity-ticking chunks; refusing to run " + self.getTestName()));
        DawnDuskTerminal.LOGGER.error(
                "DawnDuskTerminal game test {} still waits for entity-ticking chunks after {} ms without a newly loaded chunk",
                self.getTestName(),
                stalled);
        this.listeners.forEach(listener -> listener.testFailed(self, runner));
    }
}
