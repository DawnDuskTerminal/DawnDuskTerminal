package com.dawnduskterminal.modules.fluid.block;

import com.dawnduskterminal.modules.fluid.block.entity.CanocanBlockEntity;
import com.dawnduskterminal.modules.fluid.content.Canocan;
import com.dawnduskterminal.modules.fluid.content.PassionateTwilight;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import com.dawnduskterminal.modules.fluid.item.CanocanBucketItem;
import com.dawnduskterminal.modules.fluid.item.CanocanFluidHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class CanocanBlock extends CanocanGlassBlock {
    public static final IntegerProperty LIGHT = BlockStateProperties.LEVEL;

    public CanocanBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIGHT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIGHT);
    }

    @Override
    public CanocanBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CanocanBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(
            Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (stack.getItem() instanceof CanocanBucketItem
                && level.getBlockEntity(pos) instanceof CanocanBlockEntity can) {
            can.tank().fill(CanocanFluidHandler.contents(stack), FluidAction.EXECUTE);
        }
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
        if (player.isSecondaryUseActive()
                || !(level.getBlockEntity(pos) instanceof CanocanBlockEntity can)
                || FluidUtil.getFluidHandler(stack).isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        var stored = can.tank().getFluidInTank(0);
        if (stack.is(Canocan.ITEM.get()) && stored.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        // 铁桶的默认适配器会将特殊流体转换成满罐，须阻止以铁桶换取苍穹罐。
        if (!player.getAbilities().mayBuild
                || !level.mayInteract(player, pos)
                || (stack.is(Items.BUCKET)
                        && (stored.is(UnstableLiquid.SOURCE.get()) || stored.is(PassionateTwilight.SOURCE.get())))) {
            return ItemInteractionResult.CONSUME_PARTIAL;
        }
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        return FluidUtil.interactWithFluidHandler(player, hand, can.tank())
                ? ItemInteractionResult.CONSUME
                : ItemInteractionResult.CONSUME_PARTIAL;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        var entity = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        params.withDynamicDrop(
                Canocan.BLOCK.getId(),
                out -> out.accept(entity instanceof CanocanBlockEntity can ? can.asStack() : new ItemStack(this)));
        return super.getDrops(state, params);
    }

    @Override
    public ItemStack getCloneItemStack(
            BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return level.getBlockEntity(pos) instanceof CanocanBlockEntity can ? can.asStack() : new ItemStack(this);
    }
}
