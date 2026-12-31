package com.dawnduskterminal.modules.experiment.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class BladeFlight {
    private BladeFlight() {}

    /** 按罗德里格斯公式将单位向量转向目标方向。方向相反时，选取垂直于原方向的备用转轴。 */
    public static Vec3 turnTowards(Vec3 from, Vec3 to, double maxRadians) {
        double angle = Math.acos(Mth.clamp(from.dot(to), -1.0D, 1.0D));
        if (angle <= maxRadians) {
            return to;
        }
        Vec3 axis = from.cross(to);
        if (axis.lengthSqr() < 1.0E-12D) {
            Vec3 fallback = Math.abs(from.y) > 0.9D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
            axis = from.cross(fallback);
            if (axis.lengthSqr() < 1.0E-12D) {
                return to;
            }
        }
        axis = axis.normalize();
        double cosine = Math.cos(maxRadians);
        double sine = Math.sin(maxRadians);
        return from.scale(cosine).add(axis.cross(from).scale(sine)).normalize();
    }

    public static Vec3 centredRandom(RandomSource random) {
        return new Vec3(
                random.nextDouble() * 2.0D - 1.0D,
                random.nextDouble() * 2.0D - 1.0D,
                random.nextDouble() * 2.0D - 1.0D);
    }

    public static void playImpactSound(Entity projectile, BlockPos pos, Vec3 at) {
        BlockState state = projectile.level().getBlockState(pos);
        SoundType sound = state.getSoundType(projectile.level(), pos, projectile);
        projectile
                .level()
                .playSound(
                        null,
                        at.x,
                        at.y,
                        at.z,
                        sound.getBreakSound(),
                        SoundSource.BLOCKS,
                        sound.getVolume(),
                        sound.getPitch());
    }
}
