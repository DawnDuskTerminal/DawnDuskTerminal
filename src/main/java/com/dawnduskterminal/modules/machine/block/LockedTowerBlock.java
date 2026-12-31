package com.dawnduskterminal.modules.machine.block;

import static twilightforest.block.VanishingBlock.ACTIVE;
import static twilightforest.block.VanishingBlock.VANISHED;

import com.dawnduskterminal.mixin.VanishingBlockAccess;
import com.dawnduskterminal.modules.machine.block.entity.LockedTowerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import twilightforest.block.VanishingBlock;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFItems;
import twilightforest.init.TFSounds;

import java.util.UUID;

public final class LockedTowerBlock extends Block implements EntityBlock {
    private record Opening(Level level, BlockPos lock) {}

    private static final ThreadLocal<Opening> OPENING = new ThreadLocal<>();
    private static final VoxelShape VANISHED_SHAPE = box(6, 6, 6, 10, 10, 10);

    public LockedTowerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(VANISHED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, VANISHED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(VANISHED) ? VANISHED_SHAPE : super.getShape(state, level, pos, context);
    }

    @Override
    protected VoxelShape getCollisionShape(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(VANISHED) ? Shapes.empty() : super.getCollisionShape(state, level, pos, context);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(VANISHED) ? Shapes.empty() : super.getOcclusionShape(state, level, pos);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(VANISHED) && state.getValue(ACTIVE)) {
            level.setBlockAndUpdate(pos, state.setValue(ACTIVE, false).setValue(VANISHED, true));
            level.playSound(null, pos, TFSounds.REAPPEAR_POOF.get(), SoundSource.BLOCKS, 0.3F, 0.5F);
            level.scheduleTick(pos, this, 80);
        } else if (state.getValue(VANISHED) && !state.getValue(ACTIVE)) {
            level.setBlockAndUpdate(pos, state.setValue(ACTIVE, true));
            level.playSound(null, pos, TFSounds.REAPPEAR_POOF.get(), SoundSource.BLOCKS, 0.3F, 0.5F);
            level.scheduleTick(pos, this, 15);
        } else if (state.getValue(VANISHED)) {
            level.setBlockAndUpdate(pos, defaultBlockState());
            level.playSound(null, pos, TFSounds.REAPPEAR_BLOCK.get(), SoundSource.BLOCKS, 0.3F, 0.3F);
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LockedTowerBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(
            Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof LockedTowerBlockEntity lock) {
            UUID id = lockId(stack);
            if (id != null) {
                lock.bind(id);
            }
        }
    }

    @Nullable
    private static UUID lockId(ItemStack stack) {
        CompoundTag data =
                stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return data.hasUUID(LockedTowerBlockEntity.LOCK_ID) ? data.getUUID(LockedTowerBlockEntity.LOCK_ID) : null;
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
        UUID keyId = lockId(stack);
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
            player.displayClientMessage(Component.translatable("message.dawnduskterminal.tower_key_bound"), true);
            level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 1.0F, 1.0F);
            return ItemInteractionResult.CONSUME;
        }
        if (keyId == null || !keyId.equals(lock.lockId())) {
            level.playSound(null, pos, TFSounds.LOCKED_VANISHING_BLOCK.get(), SoundSource.BLOCKS, 1.0F, 0.3F);
            return ItemInteractionResult.CONSUME;
        }
        if (!state.getValue(ACTIVE) && !state.getValue(VANISHED)) {
            level.setBlockAndUpdate(pos, state.setValue(ACTIVE, true));
            level.scheduleTick(pos, this, 2 + level.getRandom().nextInt(5));
            openConnectedBlocks(level, pos);
        }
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
