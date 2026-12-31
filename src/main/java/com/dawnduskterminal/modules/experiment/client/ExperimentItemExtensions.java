package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.modules.experiment.e045.client.Experiment045ShieldRenderer;
import com.dawnduskterminal.modules.experiment.e045.content.Experiment045;
import com.dawnduskterminal.modules.experiment.e076.client.Experiment076ItemRenderer;
import com.dawnduskterminal.modules.experiment.e076.content.Experiment076;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.jetbrains.annotations.Nullable;

/** 各试验物品的客户端扩展在首次请求渲染器时创建实例，供后续渲染复用。 */
public final class ExperimentItemExtensions {
    private ExperimentItemExtensions() {}

    public static void register(RegisterClientExtensionsEvent event) {
        // 原版盾面渲染仅适用于原版盾牌，因此试验物品 045 需要独立的盾面渲染器。
        event.registerItem(
                new IClientItemExtensions() {
                    @Nullable
                    private Experiment045ShieldRenderer renderer;

                    @Override
                    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                        if (renderer == null) {
                            renderer = new Experiment045ShieldRenderer();
                        }
                        return renderer;
                    }
                },
                Experiment045.ITEM.get());
        // 试验物品 076 的图标与手持模型需要动态切换纹理，方块实体的渲染器另行注册。
        event.registerItem(
                new IClientItemExtensions() {
                    @Nullable
                    private Experiment076ItemRenderer renderer;

                    @Override
                    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                        if (renderer == null) {
                            renderer = new Experiment076ItemRenderer();
                        }
                        return renderer;
                    }
                },
                Experiment076.ITEM.get());
    }
}
