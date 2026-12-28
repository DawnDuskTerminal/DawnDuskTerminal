package com.dawnduskterminal.modules.terrain.block;

import com.dawnduskterminal.modules.terrain.content.RosyGround;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

/** 霞草与霞土共用耕作规则。工具负责扣除耐久、播放音效和提交方块变化。 */
public final class RosyDirtBlock extends Block {
    public RosyDirtBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    static BlockState cultivate(UseOnContext context, ItemAbility ability) {
        if ((ability != ItemAbilities.HOE_TILL && ability != ItemAbilities.SHOVEL_FLATTEN)
                || !context.getItemInHand().canPerformAction(ability)
                || !HoeItem.onlyIfAirAbove(context)) {
            return null;
        }
        return (ability == ItemAbilities.HOE_TILL ? RosyGround.ROSY_FARMLAND.get() : Blocks.DIRT_PATH)
                .defaultBlockState();
    }

    @Override
    @Nullable
    public BlockState getToolModifiedState(
            BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        BlockState result = cultivate(context, ability);
        return result != null ? result : super.getToolModifiedState(state, context, ability, simulate);
    }
}
