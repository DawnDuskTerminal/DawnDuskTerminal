package com.dawnduskterminal.modules.material.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** 床头和床尾分别使用静态方块模型，放置、睡眠、重生与弹跳沿用原版床的逻辑。 */
public final class CarminitedLeatherBedBlock extends BedBlock {
    public CarminitedLeatherBedBlock(Properties properties) {
        super(DyeColor.WHITE, properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** 原版床的方块实体仅供染色床渲染，且不接受模组方块。 */
    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return null;
    }
}
