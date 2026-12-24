package com.dawnduskterminal.world;

import com.dawnduskterminal.registry.DimensionRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * 晨昏线降水期间的极寒缺氧判定。
 * 以群系基础温度与本列高度图为准，允许地表附近有遮挡。
 */
public final class ChronoCold {
    /** 极夜带的温度门槛，单位与原版群系温度一致 */
    public static final float FREEZING_TEMPERATURE = -1.0F;

    /** 地表判定的竖直余量，格 */
    public static final int SURFACE_MARGIN = 8;

    /** 每 tick 消耗的氧气，与水下同一节拍（300 点，15 秒） */
    public static final int AIR_CONSUME = 1;

    /** 氧气耗尽后每次结算的伤害，点 */
    public static final float DAMAGE = 2.0F;

    /** 两次伤害之间的间隔，tick：20 tick 一次即每秒 2 点 */
    public static final int DAMAGE_INTERVAL_TICKS = 20;

    /** 霜冻效果的续期时长，tick；每 tick 续期，不设总时长 */
    public static final int FROST_DURATION_TICKS = 40;

    private ChronoCold() {}

    /** 这一格所在群系的温度是否低于极寒门槛 */
    public static boolean extremeCold(LevelReader level, BlockPos pos) {
        return level.getBiome(pos).value().getBaseTemperature() < FREEZING_TEMPERATURE;
    }

    /** 这一格是否在地表附近：不低于本列顶面减去余量 */
    public static boolean atSurface(LevelReader level, BlockPos pos) {
        return pos.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) - SURFACE_MARGIN;
    }

    /**
     * 这个活物还算「能呼吸」吗：水下那套手段与本来就能水下呼吸的生物都算
     *
     * <p>这是水下逻辑干涉本机制的入口。稳定效果不在其中。
     */
    public static boolean breathesFreely(LivingEntity entity) {
        if (entity instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return true;
        }
        return MobEffectUtil.hasWaterBreathing(entity) || entity.getType().is(EntityTypeTags.CAN_BREATHE_UNDER_WATER);
    }

    /** 会挨这一下的生物：玩家与非敌对生物；敌对生物不算 */
    public static boolean eligible(LivingEntity entity) {
        if (!entity.isAlive()) {
            return false;
        }
        if (entity instanceof Enemy) {
            return false;
        }
        if (entity instanceof Mob mob && mob.isNoAi()) {
            return false;
        }
        return !breathesFreely(entity);
    }

    /** 完整的极寒判据：维度、天气、地表、温度、资格 */
    public static boolean freezes(LivingEntity entity) {
        Level level = entity.level();
        if (level.isClientSide() || !level.dimension().equals(DimensionRegistry.CHRONO)) {
            return false;
        }
        if (!level.isRaining()) {
            return false;
        }
        BlockPos pos = entity.blockPosition();
        return extremeCold(level, pos) && atSurface(level, pos) && eligible(entity);
    }
}
