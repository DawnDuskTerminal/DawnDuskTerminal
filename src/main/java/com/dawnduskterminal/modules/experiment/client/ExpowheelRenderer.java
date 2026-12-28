package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;
import com.dawnduskterminal.modules.experiment.entity.ExpowheelEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** 飞轮的默认模型借用高塔恶魂的贴图，由并行层驱动发光环节。 */
public final class ExpowheelRenderer extends YsmProjectileRenderer<ExpowheelEntity> {
    private ExpowheelRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ExpowheelFleshbook.EXPOWHEEL.get(), ExpowheelRenderer::new);
        event.registerEntityRenderer(ExpowheelFleshbook.ORBIT.get(), ExpowheelRingRenderer::new);
    }
}
