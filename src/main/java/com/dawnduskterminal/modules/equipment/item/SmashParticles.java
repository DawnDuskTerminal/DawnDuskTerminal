package com.dawnduskterminal.modules.equipment.item;

import com.dawnduskterminal.modules.terrain.content.CanopyFrost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.ParticleUtils;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** 棱镜权杖和大号角的重锤粒子在无可见方块时均取用凝固的苍穹。 */
public final class SmashParticles {
    private SmashParticles() {}

    static BlockState state(@Nullable BlockState hitState) {
        if (hitState == null
                || hitState.isAir()
                || hitState.getRenderShape() == RenderShape.INVISIBLE
                || hitState.is(Blocks.MOVING_PISTON)
                || !hitState.shouldSpawnTerrainParticles()) {
            return CanopyFrost.FROZEN_CANOPY.get().defaultBlockState();
        }
        return hitState;
    }

    /** 原版重锤直接读取落点方块，仅在该方块无法产生粒子时才需要替换材质。 */
    public static void spawn(LevelAccessor level, BlockPos ground, int power) {
        BlockState surface = level.getBlockState(ground);
        BlockState material = state(surface);
        if (material == surface) {
            ParticleUtils.spawnSmashAttackParticles(level, ground, power);
            return;
        }

        // 与 ParticleUtils.spawnSmashAttackParticles 一致，中心尘柱和半径 3.5 格的外环共用一个水平面。
        var dust = new BlockParticleOption(ParticleTypes.DUST_PILLAR, material);
        Vec3 center = ground.getCenter().add(0, 0.5, 0);
        for (int i = 0; i < power / 3.0F; i++) {
            emit(level, dust, center, 0.2F);
        }
        for (int i = 0; i < power / 1.5F; i++) {
            emit(level, dust, center.add(3.5 * Math.cos(i), 0, 3.5 * Math.sin(i)), 0.05F);
        }
    }

    private static void emit(LevelAccessor level, BlockParticleOption dust, Vec3 pos, float speed) {
        RandomSource random = level.getRandom();
        level.addParticle(
                dust,
                pos.x + random.nextGaussian() / 2,
                pos.y,
                pos.z + random.nextGaussian() / 2,
                random.nextGaussian() * speed,
                random.nextGaussian() * speed,
                random.nextGaussian() * speed);
    }
}
