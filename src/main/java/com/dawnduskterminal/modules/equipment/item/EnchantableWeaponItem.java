package com.dawnduskterminal.modules.equipment.item;

import com.dawnduskterminal.modules.experiment.entity.CarminiteBallEntity;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.List;

public class EnchantableWeaponItem extends Item {
    public static final ResourceKey<Enchantment> FIRE_REACT = ResourceKey.create(
            Registries.ENCHANTMENT, ResourceLocation.fromNamespaceAndPath("twilightforest", "fire_react"));
    private final int enchantmentValue;
    private final List<ResourceKey<Enchantment>> weaponEnchantments;

    @SafeVarargs
    public EnchantableWeaponItem(
            Properties properties, int enchantmentValue, ResourceKey<Enchantment>... weaponEnchantments) {
        super(properties);
        this.enchantmentValue = enchantmentValue;
        this.weaponEnchantments = List.of(weaponEnchantments);
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return this.enchantmentValue;
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return this.weaponEnchantments.stream().anyMatch(enchantment::is)
                || super.supportsEnchantment(stack, enchantment);
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
        return this.weaponEnchantments.stream().anyMatch(enchantment::is) || super.isPrimaryItemFor(stack, enchantment);
    }

    public static int quickCharge(ItemStack stack) {
        return Math.min(3, CarminiteBallEntity.enchantmentLevel(stack, Enchantments.QUICK_CHARGE));
    }

    public static int cooldown(ItemStack stack, int base) {
        return base - Math.round((base - 20) * quickCharge(stack) / 3.0F);
    }
}
