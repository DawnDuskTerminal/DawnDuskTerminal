package com.dawnduskterminal.modules.equipment.item;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

public class MeleeWeaponItem extends EnchantableWeaponItem {
    @SafeVarargs
    public MeleeWeaponItem(Properties properties, int enchantmentValue, ResourceKey<Enchantment>... enchantments) {
        super(properties, enchantmentValue, enchantments);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return true;
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
    }
}
