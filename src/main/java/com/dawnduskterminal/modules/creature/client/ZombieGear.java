package com.dawnduskterminal.modules.creature.client;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

record ZombieGear(boolean leftHanded, Map<EquipmentSlot, ItemStack> slots) {
    private static final List<EquipmentSlot> SLOTS = List.of(
            EquipmentSlot.MAINHAND,
            EquipmentSlot.OFFHAND,
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET);

    static ZombieGear capture(Mob source) {
        var slots = new EnumMap<EquipmentSlot, ItemStack>(EquipmentSlot.class);
        for (var slot : SLOTS) slots.put(slot, source.getItemBySlot(slot).copy());
        return new ZombieGear(source.isLeftHanded(), slots);
    }
}
