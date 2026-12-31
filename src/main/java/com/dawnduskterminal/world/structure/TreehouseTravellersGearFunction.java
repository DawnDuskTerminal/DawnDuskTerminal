package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.registry.LootFunctionRegistry;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import twilightforest.TFRegistries;
import twilightforest.init.TFDataComponents;
import twilightforest.init.TFItems;
import twilightforest.item.travellers_gear.modifiers.InsertableTravellersModifier;
import twilightforest.item.travellers_gear.modifiers.TravellersModifiable;
import twilightforest.item.travellers_gear.modifiers.TravellersModifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class TreehouseTravellersGearFunction extends LootItemConditionalFunction {
    public static final MapCodec<TreehouseTravellersGearFunction> CODEC = RecordCodecBuilder.mapCodec(
            instance -> commonFields(instance).apply(instance, TreehouseTravellersGearFunction::new));

    private TreehouseTravellersGearFunction(List<LootItemCondition> conditions) {
        super(conditions);
    }

    @Override
    public LootItemFunctionType<TreehouseTravellersGearFunction> getType() {
        return LootFunctionRegistry.TREEHOUSE_TRAVELLERS_GEAR.get();
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        if (!(stack.getItem() instanceof ArmorItem armor) || !(armor instanceof TravellersModifiable gear)) {
            return stack;
        }
        RandomSource random = context.getRandom();
        RegistryAccess registries = context.getLevel().registryAccess();
        if (stack.is(TFItems.TRAVELLERS_VEST.get()) && random.nextBoolean()) {
            stack.set(TFDataComponents.TRAVELLERS_HAS_GLOVES, Unit.INSTANCE);
        }
        if (gear.getModifierSlots() > 0) {
            addModifiers(stack, armor, gear.getModifierSlots(), registries, random);
        }
        if (stack.isDamageableItem()) {
            stack.setDamageValue(random.nextInt(stack.getMaxDamage()));
        }
        enchant(stack, armor, registries, random);
        return stack;
    }

    private static void addModifiers(
            ItemStack stack, ArmorItem armor, int maxSlots, RegistryAccess registries, RandomSource random) {
        var modifiers = new ArrayList<>(registries
                .lookupOrThrow(TFRegistries.Keys.TRAVELLERS_MODIFIERS)
                .listElements()
                .filter(holder -> {
                    TravellersModifier modifier = holder.value();
                    return modifier instanceof InsertableTravellersModifier
                            && !modifier.isAbility()
                            && modifier.group().test(armor.getEquipmentSlot())
                            && !modifier.hasModifier(stack);
                })
                .sorted(Comparator.comparing(holder -> holder.key().location()))
                .toList());
        int rolls = random.nextInt(Math.min(maxSlots, modifiers.size()) + 1);
        for (int added = 0; added < rolls && !modifiers.isEmpty(); ) {
            var modifier = (InsertableTravellersModifier)
                    modifiers.remove(random.nextInt(modifiers.size())).value();
            if (!modifier.hasModifier(stack) && modifier.addModifier(stack)) {
                added++;
            }
        }
    }

    private static void enchant(ItemStack stack, ArmorItem armor, RegistryAccess registries, RandomSource random) {
        // 暮色森林关闭了旅行者装备的常规附魔。战利品按实际装备槽选取原版护甲附魔。
        var referenceItem = switch (armor.getType()) {
            case HELMET -> Items.LEATHER_HELMET;
            case CHESTPLATE -> Items.LEATHER_CHESTPLATE;
            case LEGGINGS -> Items.LEATHER_LEGGINGS;
            case BOOTS -> Items.LEATHER_BOOTS;
            case BODY -> Items.LEATHER_HORSE_ARMOR;
        };
        ItemStack reference = referenceItem.getDefaultInstance();
        var candidates = registries
                .registryOrThrow(Registries.ENCHANTMENT)
                .holders()
                .filter(holder -> holder.is(EnchantmentTags.NON_TREASURE))
                .filter(holder -> stack.isDamageableItem() || !holder.is(Enchantments.UNBREAKING))
                .filter(holder -> holder.value().matchingSlot(armor.getEquipmentSlot()))
                .filter(holder -> reference.is(holder.value().definition().supportedItems()))
                .sorted(Comparator.comparing(holder -> holder.key().location()))
                .toList();
        if (!candidates.isEmpty()) {
            var enchantment = candidates.get(random.nextInt(candidates.size()));
            int min = enchantment.value().getMinLevel();
            int max = enchantment.value().getMaxLevel();
            stack.enchant(enchantment, min + random.nextInt(max - min + 1));
        }
    }
}
