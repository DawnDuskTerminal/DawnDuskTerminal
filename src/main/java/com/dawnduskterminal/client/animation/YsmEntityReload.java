package com.dawnduskterminal.client.animation;

import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * F3+T 与资源包切换时把模型包缓存清掉
 *
 * <p>几何与动画都按文件缓存，而资源重载之后同一路径可能已经是另一份内容；不清理就会一直用旧模型。
 * 清理是整块作废而不是逐个比对：重载本身很慢，重新解析几 MB 的动画在人类感知里是瞬时的。
 *
 * <p>应用阶段关闭本代仍可达的网格，不依赖实体再次进入视野。
 * 已不可达的句柄由 {@code NativeGeoMesh} 的 Cleaner 回收。
 */
public final class YsmEntityReload extends SimplePreparableReloadListener<Void> {
    private YsmEntityReload() {}

    public static void register(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new YsmEntityReload());
    }

    @Override
    protected Void prepare(ResourceManager manager, ProfilerFiller profiler) {
        return null;
    }

    @Override
    protected void apply(Void unused, ResourceManager manager, ProfilerFiller profiler) {
        YsmPacks.invalidate();
        AnimatedStripTexture.invalidate();
    }
}
