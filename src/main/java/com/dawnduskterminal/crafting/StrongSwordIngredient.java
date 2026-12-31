package com.dawnduskterminal.crafting;

import com.dawnduskterminal.registry.IngredientRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;

import java.util.stream.Stream;

/** 以玩家的基础攻击伤害计算主手面板值，不计入针对特定目标的额外伤害。 */
public enum StrongSwordIngredient implements ICustomIngredient {
    INSTANCE;

    @Override
    public boolean test(ItemStack stack) {
        if (!stack.is(ItemTags.SWORDS) && !(stack.getItem() instanceof SwordItem)) return false;
        var damage = new AttributeInstance(Attributes.ATTACK_DAMAGE, ignored -> {});
        damage.setBaseValue(1.0);
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.equals(Attributes.ATTACK_DAMAGE)) damage.addOrUpdateTransientModifier(modifier);
        });
        return damage.getValue() >= 7.0;
    }

    @Override
    public Stream<ItemStack> getItems() {
        return BuiltInRegistries.ITEM
                .holders()
                .filter(holder -> holder.value() instanceof SwordItem || holder.is(ItemTags.SWORDS))
                .map(ItemStack::new)
                .filter(this::test);
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    public IngredientType<?> getType() {
        return IngredientRegistry.STRONG_SWORD.get();
    }
}
