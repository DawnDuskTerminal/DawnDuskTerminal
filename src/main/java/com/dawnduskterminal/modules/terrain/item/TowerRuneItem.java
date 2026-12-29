package com.dawnduskterminal.modules.terrain.item;

import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.modules.terrain.block.TowerWoodBlock;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gameevent.GameEvent;

public final class TowerRuneItem extends BlockItem {
    private final TowerRune rune;

    public TowerRuneItem(Block block, TowerRune rune) {
        super(block, new Properties());
        this.rune = rune;
    }

    public TowerRune rune() {
        return rune;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof TowerWoodBlock)) {
            return super.useOn(context);
        }
        var player = context.getPlayer();
        var stack = context.getItemInHand();
        if (state.getValue(TowerWoodBlock.RUNE) != TowerRune.NONE
                || (player != null
                        && (!level.mayInteract(player, pos)
                                || !player.mayUseItemAt(pos, context.getClickedFace(), stack)))) {
            return InteractionResult.FAIL;
        }
        var decorated = state.setValue(TowerWoodBlock.RUNE, rune);
        if (!level.setBlockAndUpdate(pos, decorated)) {
            return InteractionResult.FAIL;
        }
        level.playSound(player, pos, SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, decorated));
        stack.consume(1, player);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
