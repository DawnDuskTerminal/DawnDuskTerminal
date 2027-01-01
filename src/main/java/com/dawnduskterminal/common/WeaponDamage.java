package com.dawnduskterminal.common;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

import java.math.BigDecimal;

/** 武器伤害说明的统一格式与附魔伤害换算。 */
public final class WeaponDamage {
    public static final String TOOLTIP_KEY = "tooltip.dawnduskterminal.damage";

    private WeaponDamage() {}

    public static Component line(double damage) {
        return Component.translatable(TOOLTIP_KEY, format(damage)).withStyle(ChatFormatting.GRAY);
    }

    public static String format(double damage) {
        double rounded = Math.round(damage * 100.0D) / 100.0D;
        if (rounded == Math.rint(rounded)) {
            return Long.toString((long) rounded);
        }
        return BigDecimal.valueOf(rounded).stripTrailingZeros().toPlainString();
    }

    public static int enchantmentLevel(ItemStack stack, ResourceKey<Enchantment> enchantment) {
        for (var entry : stack.getTagEnchantments().entrySet()) {
            if (entry.getKey().is(enchantment)) {
                return entry.getIntValue();
            }
        }
        return 0;
    }

    /** 1.21.1 的锋利：一级加 1 点，此后每级再加 0.5 点。 */
    public static double sharpnessBonus(ItemStack stack) {
        int level = enchantmentLevel(stack, Enchantments.SHARPNESS);
        return level <= 0 ? 0.0D : 1.0D + 0.5D * (level - 1);
    }

    /** 亡灵杀手与节肢杀手同档：每级加 2.5 点。 */
    public static double targetDamageBonus(ItemStack stack) {
        return Math.max(
                sharpnessBonus(stack),
                Math.max(
                        2.5D * enchantmentLevel(stack, Enchantments.SMITE),
                        2.5D * enchantmentLevel(stack, Enchantments.BANE_OF_ARTHROPODS)));
    }
}
