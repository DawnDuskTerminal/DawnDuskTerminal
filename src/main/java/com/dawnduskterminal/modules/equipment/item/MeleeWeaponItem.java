package com.dawnduskterminal.modules.equipment.item;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;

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

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!level.isClientSide && entity instanceof Player player) {
            while (stack.getCount() > 1) {
                ItemStack extra = stack.split(1);
                int freeSlot = player.getInventory().getFreeSlot();
                if (freeSlot >= 0) {
                    player.getInventory().setItem(freeSlot, extra);
                } else {
                    player.drop(extra, false);
                }
            }
        }
    }
}
