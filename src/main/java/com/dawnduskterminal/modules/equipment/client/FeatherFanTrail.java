package com.dawnduskterminal.modules.equipment.client;

import com.dawnduskterminal.modules.equipment.entity.FeatherFanProjectile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** 客户端沿射弹每刻飞过的线段生成粒子。 */
public final class FeatherFanTrail {
    private FeatherFanTrail() {}

    public static void emit(FeatherFanProjectile shot, ParticleOptions trail) {
        int count = trail instanceof DustParticleOptions ? 4 : 2;
        Vec3 step = shot.getDeltaMovement().scale(1.0 / count);
        for (int i = 0; i < count; i++) {
            Vec3 pos = shot.position().add(step.scale(i));
            if (trail instanceof DustParticleOptions dust) {
                scatterDust(dust, pos, shot.getRandom());
            } else {
                shot.level().addParticle(trail, pos.x, pos.y, pos.z, 0, 0, 0);
            }
        }
    }

    private static void scatterDust(DustParticleOptions trail, Vec3 pos, RandomSource random) {
        Minecraft minecraft = Minecraft.getInstance();
        ParticleStatus setting = minecraft.options.particles().get();
        if (setting == ParticleStatus.MINIMAL || (setting == ParticleStatus.DECREASED && random.nextInt(3) == 0)) {
            return;
        }
        if (minecraft.gameRenderer.getMainCamera().getPosition().distanceToSqr(pos) > 32 * 32) return;
        DustParticleOptions dust = FeatherFanProjectile.randomDust(trail, random);
        Particle particle = minecraft.particleEngine.createParticle(dust, pos.x, pos.y, pos.z, 0, 0, 0);
        if (particle != null) {
            // 原版会在构造时随机调整各颜色通道并缩小速度，故在创建后还原所选颜色并设置散开速度。
            var color = dust.getColor();
            particle.setColor(color.x(), color.y(), color.z());
            particle.setParticleSpeed(random.triangle(0, 0.12), random.triangle(0, 0.12), random.triangle(0, 0.12));
        }
    }
}
