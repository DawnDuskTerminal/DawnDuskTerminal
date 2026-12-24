package com.dawnduskterminal.modules.experiment.item;

import com.dawnduskterminal.modules.experiment.block.Experiment114Block;
import com.dawnduskterminal.modules.food.common.FoodValue;
import com.dawnduskterminal.modules.food.common.SlicedCakeBlock;
import com.dawnduskterminal.modules.food.common.SlicedCakeItem;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * 试验物品 114：既能吃又能摆的方块物品，物品行为照抄暮色森林的试验物品 115
 *
 * <p>吃一份的效果按下 8 片试验物品 115 算：一块 8 片的数值就是
 * {@link Experiment114Block#SLICE_VALUE} 乘 {@link SlicedCakeBlock#FULL_SLICES}，即 {@link #FOOD_VALUE}
 *
 * <p>{@link #useOn} 沿用 {@link SlicedCakeItem} 的照 115 写法：点在自己那一块上不动手
 * （把交互让给方块，方块自己补片或撒粉），不是潜行就摆，摆不下才转成吃
 *
 * <p>与 115 的差别：咽下去那一下随机甩一声恶魂受伤，见 {@link #playGhastHurt}
 */
public class Experiment114Item extends SlicedCakeItem {
    /** 整块 8 片的数值：8 片 × 每片 4 点饥饿、2.4 点饱和度 = 32 点饥饿、19.2 点饱和度 */
    public static final FoodValue FOOD_VALUE = new FoodValue(
            Experiment114Block.SLICE_VALUE.nutrition() * SlicedCakeBlock.FULL_SLICES,
            Experiment114Block.SLICE_VALUE.saturation() * SlicedCakeBlock.FULL_SLICES);

    private static final float MIN_PITCH = 0.7F;
    private static final float MAX_PITCH = 1.3F;
    private static final float MIN_VOLUME = 0.8F;
    private static final float MAX_VOLUME = 1.2F;

    public Experiment114Item(Block block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        // 只在服务端放：服务端的音效会广播给附近所有人，两边都放就响两次
        if (!level.isClientSide) {
            playGhastHurt(level, entity.blockPosition());
        }
        return super.finishUsingItem(stack, level, entity);
    }

    /**
     * 随机音高音量的恶魂受伤声
     *
     * <p>两处共用：吃下 114 的那一下，以及方块吃掉一片、{@code wailing} 版收到一次红石信号的那一下
     */
    public static void playGhastHurt(Level level, BlockPos pos) {
        RandomSource random = level.getRandom();
        float pitch = MIN_PITCH + random.nextFloat() * (MAX_PITCH - MIN_PITCH);
        float volume = MIN_VOLUME + random.nextFloat() * (MAX_VOLUME - MIN_VOLUME);
        // 恶魂自己受伤走的是 HOSTILE 声道，字幕才会显示成「恶魂：受伤」
        level.playSound(null, pos, SoundEvents.GHAST_HURT, SoundSource.HOSTILE, volume, pitch);
    }
}
