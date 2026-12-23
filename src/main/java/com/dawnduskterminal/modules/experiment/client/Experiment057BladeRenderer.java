package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.modules.experiment.content.Experiment057;
import com.dawnduskterminal.modules.experiment.entity.Experiment057BladeEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** 飞刃的默认模型由并行层驱动两根反向旋转的骨骼。 */
public final class Experiment057BladeRenderer extends YsmProjectileRenderer<Experiment057BladeEntity> {
    private Experiment057BladeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Experiment057.BLADE.get(), Experiment057BladeRenderer::new);
    }
}
