package com.dawnduskterminal.modules.portal.block.entity;

import com.dawnduskterminal.modules.portal.block.CanocanBlock;
import com.dawnduskterminal.modules.portal.content.Canocan;
import com.dawnduskterminal.modules.portal.item.CanocanFluidHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public final class CanocanBlockEntity extends BlockEntity {
    private final FluidTank tank = new FluidTank(FluidType.BUCKET_VOLUME) {
        @Override
        protected void onContentsChanged() {
            contentsChanged();
        }
    };

    public CanocanBlockEntity(BlockPos pos, BlockState state) {
        super(Canocan.BLOCK_ENTITY.get(), pos, state);
    }

    public IFluidHandler tank() {
        return tank;
    }

    public ItemStack asStack() {
        return CanocanFluidHandler.toItem(tank.getFluid());
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        var content = input.get(Canocan.FLUID.get());
        if (content != null) tank.fill(content.copy(), FluidAction.EXECUTE);
    }

    private void contentsChanged() {
        if (level == null || level.isClientSide || isRemoved()) return;
        setChanged();
        var fluid = tank.getFluid();
        int light = fluid.isEmpty() ? 0 : Mth.clamp(fluid.getFluidType().getLightLevel(fluid), 0, 15);
        BlockState state = getBlockState();
        if (state.getValue(CanocanBlock.LIGHT) != light) {
            level.setBlockAndUpdate(worldPosition, state.setValue(CanocanBlock.LIGHT, light));
        } else {
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Tank", tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag.getCompound("Tank"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
