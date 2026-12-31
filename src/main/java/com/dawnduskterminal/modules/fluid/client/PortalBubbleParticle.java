package com.dawnduskterminal.modules.fluid.client;

import com.dawnduskterminal.world.HazardousFluid;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.BubbleParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;

/** 原版气泡会在离开水时消失。垂钓产生的紫色气泡以不稳定液体为存续条件。 */
public final class PortalBubbleParticle extends BubbleParticle {
    public PortalBubbleParticle(
            SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
        super(level, x, y, z, vx, vy, vz);
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (lifetime-- <= 0) {
            remove();
            return;
        }
        yd += 0.002;
        move(xd, yd, zd);
        xd *= 0.85F;
        yd *= 0.85F;
        zd *= 0.85F;
        if (!HazardousFluid.isUnstableLiquid(level.getFluidState(BlockPos.containing(x, y, z)))) {
            remove();
        }
    }
}
