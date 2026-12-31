package com.dawnduskterminal.modules.fluid.client;

import com.dawnduskterminal.modules.fluid.block.WaterfallBlock;
import com.dawnduskterminal.modules.fluid.block.entity.WaterfallBlockEntity;
import com.dawnduskterminal.modules.fluid.enums.WaterfallFluid;
import com.dawnduskterminal.registry.ParticleRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.lang.ref.WeakReference;

/** 锚点只负责触发客户端尘粒，瀑布几何由区块的流体网格绘制。 */
public final class WaterfallRenderer implements BlockEntityRenderer<WaterfallBlockEntity> {
    private static final int PARTICLES_PER_TICK = 24;
    private static final double PARTICLE_DISTANCE_SQUARED = 32 * 32;

    // 所有锚点共享每刻的尘粒配额。切换世界时即使游戏时间相同，也须重新分配配额。
    private WeakReference<ClientLevel> particleLevel = new WeakReference<>(null);
    private long budgetTick = Long.MIN_VALUE;
    private int particlesLeft;

    public WaterfallRenderer(BlockEntityRendererProvider.Context context) {}

    private static int visibleLength(WaterfallBlockEntity anchor) {
        int length = anchor.getBlockState().getValue(WaterfallBlock.LENGTH);
        var level = anchor.getLevel();
        return level == null
                ? length
                : WaterfallFade.visibleLength(length, anchor.getBlockPos().getY(), level.getMinBuildHeight());
    }

    @Override
    public AABB getRenderBoundingBox(WaterfallBlockEntity anchor) {
        BlockPos pos = anchor.getBlockPos();
        int length = visibleLength(anchor);
        return new AABB(
                pos.getX(), pos.getY() + 1 - length, pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1);
    }

    @Override
    public boolean shouldRenderOffScreen(WaterfallBlockEntity anchor) {
        return true;
    }

    @Override
    public boolean shouldRender(WaterfallBlockEntity anchor, Vec3 camera) {
        return getRenderBoundingBox(anchor).distanceToSqr(camera) < 64 * 64;
    }

    @Override
    public void render(
            WaterfallBlockEntity anchor,
            float partialTick,
            PoseStack poses,
            MultiBufferSource buffers,
            int packedLight,
            int packedOverlay) {
        // 尘粒只属于不稳定液体；热情的暮光、水与岩浆的装饰段沿用各自的流体外观，不生成尘粒
        if (!(anchor.getLevel() instanceof ClientLevel level)
                || anchor.getBlockState().getValue(WaterfallBlock.FLUID) != WaterfallFluid.UNSTABLE_LIQUID) {
            return;
        }
        emitDust(anchor, level, Minecraft.getInstance(), visibleLength(anchor));
    }

    private static float dustDensity(double depth, int length) {
        double fade = Mth.clamp(length * 0.25, 4, 12);
        double t = Mth.clamp((length - depth) / fade, 0, 1);
        return (float) (t * t);
    }

    private void emitDust(WaterfallBlockEntity anchor, ClientLevel level, Minecraft minecraft, int length) {
        long time = level.getGameTime();
        if (!anchor.beginParticleTick(time)) {
            return;
        }
        if (particleLevel.get() != level || budgetTick != time) {
            if (particleLevel.get() != level) {
                particleLevel = new WeakReference<>(level);
            }
            budgetTick = time;
            particlesLeft = PARTICLES_PER_TICK;
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        if (particlesLeft <= 0 || getRenderBoundingBox(anchor).distanceToSqr(camera) > PARTICLE_DISTANCE_SQUARED) {
            return;
        }
        ParticleStatus setting = minecraft.options.particles().get();
        if (setting == ParticleStatus.MINIMAL) {
            return;
        }
        var random = level.getRandom();
        if (random.nextInt(setting == ParticleStatus.DECREASED ? 5 : 2) != 0) {
            return;
        }
        BlockPos pos = anchor.getBlockPos();
        double cameraDepth = pos.getY() + 1 - camera.y;
        double near = Math.max(0, cameraDepth - 32);
        double far = Math.min(length, cameraDepth + 32);
        double depth = Mth.lerp(random.nextDouble(), near, far);
        if (random.nextFloat() > dustDensity(depth, length)) {
            return;
        }
        double angle = random.nextDouble() * Mth.TWO_PI;
        double dx = Math.cos(angle);
        double dz = Math.sin(angle);
        double x = pos.getX() + 0.12 + random.nextDouble() * 0.76;
        double y = pos.getY() + 1 - depth;
        double z = pos.getZ() + 0.12 + random.nextDouble() * 0.76;
        if (camera.distanceToSqr(x, y, z) > PARTICLE_DISTANCE_SQUARED) {
            return;
        }
        double drift = 0.0007 + 0.0011 * random.nextDouble();
        if (minecraft.particleEngine.createParticle(
                        ParticleRegistry.PORTAL_WATERFALL_DUST.get(), x, y, z, dx * drift, 0, dz * drift)
                != null) {
            particlesLeft--;
        }
    }
}
