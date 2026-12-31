package com.dawnduskterminal.modules.fluid.item;

import com.dawnduskterminal.modules.experiment.e028.content.Experiment028;
import com.dawnduskterminal.modules.fluid.content.PassionateTwilight;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import net.minecraft.core.BlockPos;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import twilightforest.block.TranslucentBuiltBlock;
import twilightforest.block.VanishingBlock;
import twilightforest.init.TFBlocks;

/**
 * 「苍穹罐」是唯一允许舀起晨昏线维度两种特殊流体的容器
 */
public class CanocanItem extends BlockItem {
    public CanocanItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public String getDescriptionId() {
        return getOrCreateDescriptionId();
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        // 方块交互先于物品使用，朝向液源时应保留后续的取液操作。
        Player player = context.getPlayer();
        if (player != null && !player.isSecondaryUseActive()) {
            Level level = context.getLevel();
            BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
            if (hit.getType() == HitResult.Type.BLOCK && canCollect(level, hit.getBlockPos())) {
                return InteractionResult.PASS;
            }
        }
        return super.useOn(context);
    }

    private static boolean canCollect(Level level, BlockPos pos) {
        var fluid = level.getFluidState(pos);
        return fluid.isSource() && (fluid.is(UnstableLiquid.SOURCE.get()) || fluid.is(PassionateTwilight.SOURCE.get()));
    }

    /**
     * 舀起晨昏线的两种液体
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResultHolder.pass(stack);
        }
        BlockPos pos = hit.getBlockPos();
        if (!level.mayInteract(player, pos)) {
            return InteractionResultHolder.fail(stack);
        }
        BlockState blockState = level.getBlockState(pos);
        if (!(blockState.getBlock() instanceof BucketPickup bucketPickup)) {
            return InteractionResultHolder.pass(stack);
        }
        if (!canCollect(level, pos)) {
            return InteractionResultHolder.pass(stack);
        }
        ItemStack filled = bucketPickup.pickupBlock(player, level, pos, blockState);
        if (filled.isEmpty()) {
            return InteractionResultHolder.fail(stack);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        bucketPickup.getPickupSound(blockState).ifPresent(sound -> player.playSound(sound, 1.0F, 1.0F));
        level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
        return InteractionResultHolder.sidedSuccess(
                ItemUtils.createFilledResult(stack, player, filled), level.isClientSide());
    }

    /**
     * 点暮色森林激活的重现方块 {@link TFBlocks#REAPPEARING_BLOCK} 和反建方块 {@link TFBlocks#BUILT_BLOCK}，
     * 可以把方块整个取走，换来一枚 {@link Experiment028}
     * <p>
     * 采集在方块放置流程之前完成，使方块移除与罐子转换处于同一次交互。
     */
    @Override
    public InteractionResult onItemUseFirst(ItemStack emptyCans, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        boolean greenReappearing = state.is(TFBlocks.REAPPEARING_BLOCK.get())
                && state.getValue(VanishingBlock.VANISHED)
                && state.getValue(VanishingBlock.ACTIVE);
        boolean greenBuilt = state.is(TFBlocks.BUILT_BLOCK.get()) && state.getValue(TranslucentBuiltBlock.ACTIVE);
        if (!greenReappearing && !greenBuilt) {
            return InteractionResult.PASS;
        }
        if (!player.getAbilities().mayBuild || !level.mayInteract(player, pos)) {
            return InteractionResult.FAIL;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        ItemStack filledCan = new ItemStack(Experiment028.ITEM.get());
        var inventory = player.getInventory();
        boolean replaceInHand = !player.hasInfiniteMaterials() && emptyCans.getCount() == 1;
        ItemEntity drop = null;
        if (!replaceInHand && inventory.getSlotWithRemainingSpace(filledCan) < 0 && inventory.getFreeSlot() < 0) {
            drop = player.drop(filledCan, false);
            if (drop == null || level.getEntity(drop.getId()) != drop || drop.isRemoved()) {
                return InteractionResult.FAIL;
            }
        }
        if (level.getBlockState(pos) != state || !level.removeBlock(pos, false)) {
            if (drop != null) {
                drop.discard();
            }
            return InteractionResult.FAIL;
        }
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
        emptyCans.consume(1, player);
        if (emptyCans.isEmpty()) {
            player.setItemInHand(context.getHand(), filledCan);
        } else if (drop == null) {
            inventory.placeItemBackInInventory(filledCan);
        }
        level.gameEvent(player, GameEvent.BLOCK_DESTROY, pos);
        return InteractionResult.CONSUME;
    }
}
