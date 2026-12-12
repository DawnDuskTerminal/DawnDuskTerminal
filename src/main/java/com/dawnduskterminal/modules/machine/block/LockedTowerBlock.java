package com.dawnduskterminal.modules.machine.block;

import com.dawnduskterminal.mixin.VanishingBlockAccess;
import com.dawnduskterminal.modules.machine.block.entity.LockedTowerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import twilightforest.block.VanishingBlock;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFItems;
import twilightforest.init.TFSounds;

import java.util.UUID;

public final class LockedTowerBlock extends Block implements EntityBlock {
    private record Opening(Level level, BlockPos lock) {}

    private static final ThreadLocal<Opening> OPENING = new ThreadLocal<>();

    public LockedTowerBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LockedTowerBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        if (!stack.is(TFItems.TOWER_KEY.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof LockedTowerBlockEntity lock)) {
            return ItemInteractionResult.FAIL;
        }
        CompoundTag keyData =
                stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        UUID keyId = keyData.hasUUID(LockedTowerBlockEntity.LOCK_ID)
                ? keyData.getUUID(LockedTowerBlockEntity.LOCK_ID)
                : null;
        if (lock.lockId() == null && keyId == null) {
            UUID newId = UUID.randomUUID();
            ItemStack boundKey = stack.split(1);
            CustomData.update(
                    DataComponents.CUSTOM_DATA, boundKey, tag -> tag.putUUID(LockedTowerBlockEntity.LOCK_ID, newId));
            if (stack.isEmpty()) {
                player.setItemInHand(hand, boundKey);
            } else {
                player.getInventory().placeItemBackInInventory(boundKey);
            }
            lock.bind(newId);
        } else if (keyId == null || !keyId.equals(lock.lockId())) {
            level.playSound(null, pos, TFSounds.LOCKED_VANISHING_BLOCK.get(), SoundSource.BLOCKS, 1.0F, 0.3F);
            return ItemInteractionResult.CONSUME;
        }
        openConnectedBlocks(level, pos);
        return ItemInteractionResult.CONSUME;
    }

    private static void openConnectedBlocks(Level level, BlockPos pos) {
        Opening previous = OPENING.get();
        OPENING.set(new Opening(level, pos));
        try {
            VanishingBlock reappearing = (VanishingBlock) TFBlocks.REAPPEARING_BLOCK.get();
            for (Direction direction : Direction.values()) {
                BlockPos neighbor = pos.relative(direction);
                if (level.getChunkSource().hasChunk(neighbor.getX() >> 4, neighbor.getZ() >> 4)
                        && level.getBlockState(neighbor).is(reappearing)
                        && !VanishingBlockAccess.ddt$areBlocksLocked(level, neighbor)) {
                    ((VanishingBlockAccess) reappearing).ddt$activate(level, neighbor);
                }
            }
        } finally {
            if (previous == null) {
                OPENING.remove();
            } else {
                OPENING.set(previous);
            }
        }
    }

    public static boolean blocksActivation(BlockGetter level, BlockPos pos) {
        Opening opening = OPENING.get();
        return opening == null || opening.level() != level || !opening.lock().equals(pos);
    }
}
