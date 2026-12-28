package com.dawnduskterminal.modules.terrain.block;

import com.dawnduskterminal.modules.terrain.content.TowerRunes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

/** 镶嵌保留塔木的方块身份，连接判定与机关逻辑均不受符文影响。 */
public final class TowerWoodBlock extends Block {
    public static final EnumProperty<TowerRune> RUNE = EnumProperty.create("rune", TowerRune.class);

    public TowerWoodBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(RUNE, TowerRune.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RUNE);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return state.getValue(RUNE) == TowerRune.NONE ? super.getDestroyProgress(state, player, level, pos) : 1.0F;
    }

    @Override
    public boolean onDestroyedByPlayer(
            BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        if (state.getValue(RUNE) == TowerRune.NONE) {
            return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        }
        return level.setBlockAndUpdate(pos, state.setValue(RUNE, TowerRune.NONE));
    }

    @Override
    public void playerDestroy(
            Level level, Player player, BlockPos pos, BlockState state, @Nullable BlockEntity entity, ItemStack tool) {
        TowerRune rune = state.getValue(RUNE);
        if (rune == TowerRune.NONE) {
            super.playerDestroy(level, player, pos, state, entity, tool);
            return;
        }
        // 生存模式沿用独立符文的战利品表与挖掘统计，创造模式不会进入此回调。
        Block block = TowerRunes.block(rune);
        block.playerDestroy(level, player, pos, block.defaultBlockState(), null, tool);
    }
}
