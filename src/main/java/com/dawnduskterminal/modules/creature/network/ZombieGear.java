package com.dawnduskterminal.modules.creature.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** 死亡事件之后原实体可能已经掉落装备，故在事件内复制六个槽位。 */
public record ZombieGear(boolean leftHanded, Map<EquipmentSlot, ItemStack> slots) {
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

    static final StreamCodec<RegistryFriendlyByteBuf, ZombieGear> CODEC = StreamCodec.of(
            (buf, gear) -> {
                buf.writeBoolean(gear.leftHanded);
                for (var slot : SLOTS) ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, gear.slots.get(slot));
            },
            buf -> {
                boolean left = buf.readBoolean();
                var slots = new EnumMap<EquipmentSlot, ItemStack>(EquipmentSlot.class);
                for (var slot : SLOTS) slots.put(slot, ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
                return new ZombieGear(left, slots);
            });
}
