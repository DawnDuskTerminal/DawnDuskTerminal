package com.dawnduskterminal.modules.terrain.block;

import com.dawnduskterminal.modules.terrain.block.entity.PottedFlowerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 花盆里的向日葵与月葵：原版 {@link FlowerPotBlock} 加一个只为挂渲染器的方块实体
 *
 * <h2>为什么必须是 FlowerPotBlock</h2>
 *
 * <p>原版「能不能塞进花盆」只有一条路：{@code FlowerPotBlock} 构造时把自己连同被栽的方块一起登记进
 * 那张私有静态表 {@code POTTED_BY_CONTENT}，{@code useItemOn} 拿着手上的方块去查表，查不到就当空气。
 * 所以「允许种进花盆」这件事的判据就是存在一个内容为那朵花的 {@code FlowerPotBlock}，见
 * {@code Sunflowers#POTTED_SUNFLOWER} 与 {@code Sunflowers#POTTED_MOONFLOWER}
 *
 * <h2>为什么还要一个方块实体</h2>
 *
 * <p>花与茎的几何全部由 {@code client/SunflowerRenderer} 现算，它们的方块模型没有 element，
 * 而花盆的内容是按方块模型画的：只写一个 {@code flower_pot_cross} 那样的十字面片，
 * 得到的是一张摊平的图集而不是那株花。所以这里挂一个空方块实体，
 * 由 {@code client/PottedFlowerRenderer} 照地上那一格高的植株重画一遍
 *
 * <p>方块模型因此只画花盆本身（父模型 {@code minecraft:block/flower_pot}），
 * 见 {@code assets/dawnduskterminal/models/block/potted_sunflower.json}。
 * 方块没有物品形态，敲下来掉「空花盆 + 那朵花」，走各自的战利品表
 */
public final class PottedFlowerBlock extends FlowerPotBlock implements EntityBlock {
    public PottedFlowerBlock(Block content, Properties properties) {
        super(content, properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PottedFlowerBlockEntity(pos, state);
    }
}
