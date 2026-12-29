package com.dawnduskterminal.modules.trophy.block.entity;

import com.dawnduskterminal.modules.trophy.content.ArmorStatue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Function;

/** 底座保存全部装备。雕像不提供容器接口，漏斗无法存取陈列品。 */
public final class ArmorStatueBlockEntity extends BlockEntity {
    private final NonNullList<ItemStack> items = NonNullList.withSize(ArmorStatue.SLOTS.size(), ItemStack.EMPTY);
    private boolean falling;

    public ArmorStatueBlockEntity(BlockPos pos, BlockState state) {
        super(ArmorStatue.BLOCK_ENTITY.get(), pos, state);
    }

    public ItemStack getItem(EquipmentSlot slot) {
        return items.get(ArmorStatue.SLOTS.indexOf(slot));
    }

    /** 空槽接受一件物品的副本。替换已有装备时，原物品回到玩家手中。 */
    public boolean swap(Player player, InteractionHand hand, EquipmentSlot slot) {
        if (!player.isCreative() || level == null) {
            return false;
        }
        ItemStack held = player.getItemInHand(hand);
        ItemStack old = getItem(slot);
        if ((old.isEmpty() && held.isEmpty()) || (!old.isEmpty() && held.getCount() > 1)) {
            return false;
        }
        if (!level.isClientSide) {
            items.set(ArmorStatue.SLOTS.indexOf(slot), held.copyWithCount(1));
            if (!old.isEmpty()) {
                player.setItemInHand(hand, old);
            }
            sync();
            playSwapSound(hand, old, held);
        }
        return true;
    }

    private void playSwapSound(InteractionHand hand, ItemStack old, ItemStack held) {
        if (ItemStack.isSameItemSameComponents(old, held)) {
            return;
        }
        Equipable previous = Equipable.get(old);
        // 盾牌等物品归还到对应的手时，玩家自身已播放装备音效。
        if (previous != null && previous.getEquipmentSlot() == LivingEntity.getSlotForHand(hand)) {
            return;
        }
        boolean removing = held.isEmpty();
        Equipable equipment = removing ? previous : Equipable.get(held);
        SoundEvent sound = equipment != null
                ? equipment.getEquipSound().value()
                : removing ? SoundEvents.ITEM_FRAME_REMOVE_ITEM : SoundEvents.ITEM_FRAME_ADD_ITEM;
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 1.0F, removing ? 0.9F : 1.0F);
    }

    /** 创造模式直接挖掘时仍产生石屑，但不唤醒活盔甲。 */
    public void clearBeforeRemoval() {
        items.clear();
    }

    /** 仅在方块移交给落体期间跳过破碎处理，空雕像下落也适用。 */
    public boolean removeForFall() {
        falling = true;
        try {
            return level != null && level.removeBlock(worldPosition, false);
        } finally {
            falling = false;
        }
    }

    public boolean isFalling() {
        return falling;
    }

    public void restoreEquipment(Function<EquipmentSlot, ItemStack> equipment) {
        for (int i = 0; i < items.size(); ++i) {
            items.set(i, equipment.apply(ArmorStatue.SLOTS.get(i)));
        }
        sync();
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.clear();
        ContainerHelper.loadAllItems(tag, items, registries);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return ContainerHelper.saveAllItems(new CompoundTag(), items, registries);
    }

    @Override
    public boolean onlyOpCanSetNbt() {
        return true;
    }
}
