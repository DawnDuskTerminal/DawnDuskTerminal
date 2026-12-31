package com.dawnduskterminal.modules.creature.ranger;

import com.dawnduskterminal.modules.creature.ranger.content.ForestRanger;
import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.items.wrapper.EntityArmorInvWrapper;
import net.neoforged.neoforge.items.wrapper.EntityHandsInvWrapper;
import org.jetbrains.annotations.Nullable;

public final class RangerInventoryMenu extends AbstractContainerMenu {
    private static final int PLAYER_START = 41;

    @Nullable
    private final ForestRangerEntity ranger;

    public RangerInventoryMenu(int id, Inventory inventory) {
        this(id, inventory, null);
    }

    RangerInventoryMenu(int id, Inventory inventory, @Nullable ForestRangerEntity ranger) {
        super(ForestRanger.MENU.get(), id);
        this.ranger = ranger;
        var bag = ranger == null ? new SimpleContainer(35) : ranger.backpack;
        IItemHandler armor = ranger == null ? new ItemStackHandler(4) : new EntityArmorInvWrapper(ranger);
        IItemHandler hands = ranger == null ? new ItemStackHandler(2) : new EntityHandsInvWrapper(ranger);
        addGear(inventory, armor, EquipmentSlot.HEAD, 8, InventoryMenu.EMPTY_ARMOR_SLOT_HELMET);
        addGear(inventory, armor, EquipmentSlot.CHEST, 26, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE);
        addGear(inventory, armor, EquipmentSlot.LEGS, 44, InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS);
        addGear(inventory, armor, EquipmentSlot.FEET, 62, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS);
        addGear(inventory, hands, EquipmentSlot.OFFHAND, 80, InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD);
        // 主手占用快捷栏首格，直接读写实体装备，避免重复保存。
        addSlot(new SlotItemHandler(hands, 0, 8, 90));
        for (int i = 0; i < 35; i++) {
            int cell = i < 27 ? i : i + 1;
            addSlot(new Slot(bag, i, 8 + cell % 9 * 18, 36 + cell / 9 * 18));
        }
        for (int i = 0; i < 36; i++) {
            addSlot(new Slot(inventory, (i + 9) % 36, 8 + i % 9 * 18, i < 27 ? 121 + i / 9 * 18 : 179));
        }
    }

    private void addGear(Inventory inventory, IItemHandler handler, EquipmentSlot gear, int x, ResourceLocation icon) {
        addSlot(new SlotItemHandler(handler, gear.getIndex(), x, 18) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return gear == EquipmentSlot.OFFHAND
                        || stack.canEquip(gear, ranger == null ? inventory.player : ranger);
            }

            @Override
            public boolean mayPickup(Player player) {
                return gear == EquipmentSlot.OFFHAND
                        || player.isCreative()
                        || !EnchantmentHelper.has(getItem(), EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
            }

            @Override
            public int getMaxStackSize() {
                return gear == EquipmentSlot.OFFHAND ? super.getMaxStackSize() : 1;
            }

            @Override
            public int getMaxStackSize(ItemStack stack) {
                return gear == EquipmentSlot.OFFHAND ? super.getMaxStackSize(stack) : 1;
            }

            @Override
            public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                return Pair.of(InventoryMenu.BLOCK_ATLAS, icon);
            }
        });
    }

    @Override
    public boolean stillValid(Player player) {
        return ranger == null || ranger.canOpenPack(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = getSlot(index);
        if (!stillValid(player) || !slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var before = stack.copy();
        if (index < PLAYER_START) {
            if (!moveItemStackTo(stack, PLAYER_START, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 0, 4, false)
                && !moveItemStackTo(stack, 6, PLAYER_START, false)
                && !moveItemStackTo(stack, 5, 6, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return before;
    }
}
