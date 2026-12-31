package com.dawnduskterminal.modules.experiment.e057.client;

import com.dawnduskterminal.modules.experiment.client.YsmProjectileRenderer;
import com.dawnduskterminal.modules.experiment.e057.Experiment057BladeEntity;
import com.dawnduskterminal.modules.experiment.e057.content.Experiment057;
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
