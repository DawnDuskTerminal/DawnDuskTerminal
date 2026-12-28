package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;
import com.dawnduskterminal.modules.experiment.entity.ExpowheelRingEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/** 手持、环绕与格挡共用飞轮模型及动画。 */
public final class ExpowheelRingRenderer extends YsmProjectileRenderer<ExpowheelRingEntity> {
    ExpowheelRingRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0;
    }

    @Override
    protected void orient(ExpowheelRingEntity ring, PoseStack poses, float partialTick) {
        poses.mulPose(Axis.YP.rotationDegrees(-ring.getYRot()));
        poses.mulPose(Axis.XP.rotationDegrees(ring.getXRot()));
        poses.mulPose(Axis.ZP.rotationDegrees(ring.roll()));
        poses.mulPose(Axis.YP.rotationDegrees(-90));
    }

    @Override
    public void render(
            ExpowheelRingEntity ring,
            float yaw,
            float partialTick,
            PoseStack poses,
            MultiBufferSource buffers,
            int light) {
        poses.pushPose();
        poses.translate(0, ring.getBbHeight() * 0.5, 0);
        poses.scale(0.42F, 0.42F, 0.42F);
        super.render(ring, yaw, partialTick, poses, buffers, light);
        poses.popPose();
    }

    public static final class HandExtension implements IClientItemExtensions {
        private HandRenderer renderer;

        @Override
        public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (renderer == null) renderer = new HandRenderer(Minecraft.getInstance());
            return renderer;
        }
    }

    // 预览实体只用于动画求值，不加入世界，不产生音效、余烬或接触伤害。
    private static ExpowheelRingEntity preview;

    public static void clear() {
        preview = null;
    }

    private static void drawWheel(
            Minecraft client, PoseStack poses, MultiBufferSource buffers, int light, float partialTick) {
        if (preview == null || preview.level() != client.level) {
            preview = new ExpowheelRingEntity(ExpowheelFleshbook.ORBIT.get(), client.level);
        }
        preview.tickCount = (int) client.level.getGameTime();
        poses.translate(0, -preview.getBbHeight() * 0.5, 0);
        client.getEntityRenderDispatcher().getRenderer(preview).render(preview, 0, partialTick, poses, buffers, light);
    }

    /** 第一人称使用原版手部矩阵，镜头已经应用俯仰角。按实际持盾手臂镜像盾的位置。 */
    public static void renderGuardInHand(RenderHandEvent event) {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null
                || !player.isUsingItem()
                || player.getUsedItemHand() != event.getHand()
                || !player.getUseItem().is(ExpowheelFleshbook.RING.get())) return;
        event.setCanceled(true);
        boolean main = event.getHand() == InteractionHand.MAIN_HAND;
        int side = main == (player.getMainArm() == HumanoidArm.RIGHT) ? 1 : -1;
        var poses = event.getPoseStack();
        poses.pushPose();
        // 视角晃动已包含在手部矩阵中。换手时沿用原版举盾的装备进度。
        poses.translate(side * 0.49, -0.39 - 0.6 * event.getEquipProgress(), -0.94);
        poses.mulPose(Axis.YP.rotationDegrees(180 - side * 8));
        poses.mulPose(Axis.XP.rotationDegrees(90));
        poses.scale(0.60F, 0.60F, 0.60F);
        drawWheel(client, poses, event.getMultiBufferSource(), event.getPackedLight(), event.getPartialTick());
        poses.popPose();
    }

    /** 轮心位于从眼睛出发的准星射线上，轮面垂直于该射线。 */
    public static void renderGuard(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var client = Minecraft.getInstance();
        if (client.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var poses = event.getPoseStack();
        var camera = event.getCamera();
        for (var player : client.level.players()) {
            if (!player.isUsingItem()
                    || !player.getUseItem().is(ExpowheelFleshbook.RING.get())
                    || player.isSpectator()
                    || (camera.getEntity() == player && !camera.isDetached())
                    || player.distanceToSqr(camera.getPosition()) > 64 * 64) continue;
            var center = player.getEyePosition(partial)
                    .add(player.getViewVector(partial).scale(0.88))
                    .subtract(camera.getPosition());
            poses.pushPose();
            poses.translate(center.x, center.y, center.z);
            poses.mulPose(Axis.YP.rotationDegrees(-player.getViewYRot(partial)));
            poses.scale(0.85F, 0.85F, 0.85F);
            poses.mulPose(Axis.XP.rotationDegrees(90 + player.getViewXRot(partial)));
            drawWheel(client, poses, client.renderBuffers().bufferSource(), LightTexture.FULL_BRIGHT, partial);
            poses.popPose();
        }
    }

    private static final class HandRenderer extends BlockEntityWithoutLevelRenderer {
        HandRenderer(Minecraft minecraft) {
            super(minecraft.getBlockEntityRenderDispatcher(), minecraft.getEntityModels());
        }

        @Override
        public void renderByItem(
                ItemStack stack,
                ItemDisplayContext context,
                PoseStack poses,
                MultiBufferSource buffers,
                int light,
                int overlay) {
            var client = Minecraft.getInstance();
            if (client.level == null) return;
            int side = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                            || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                    ? -1
                    : 1;
            poses.pushPose();
            poses.translate(0.5, 0.5, 0.5);
            if (context.firstPerson()) {
                poses.translate(-side * 0.10, 0.26, -0.32);
                poses.mulPose(Axis.YP.rotationDegrees(side * 22));
                poses.scale(0.43F, 0.43F, 0.43F);
            } else {
                // 还原手部挂点，按高塔恶魂手掌与轮轴的相对位置放置飞轮。
                poses.mulPose(Axis.XP.rotationDegrees(90));
                poses.translate(0, 0.0625, 0.1);
                poses.translate(side * 2.61905 / 16, 0.40156 / 16, -0.064 / 16);
                poses.scale(0.8F, 0.8F, 0.8F);
            }
            if (side < 0) poses.scale(-1, 1, 1);
            // 抵消飞轮根骨骼的九十度偏转与飞行渲染的朝向校正。
            poses.mulPose(Axis.ZP.rotationDegrees(-90));
            poses.translate(0, -0.42 * 1.5 / 16, 0);
            poses.mulPose(Axis.YP.rotationDegrees(90));
            drawWheel(client, poses, buffers, light, client.getTimer().getGameTimeDeltaPartialTick(false));
            poses.popPose();
        }
    }
}
