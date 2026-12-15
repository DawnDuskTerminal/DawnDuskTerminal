package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;
import twilightforest.components.item.PotionFlaskComponent;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFDataComponents;
import twilightforest.init.TFItems;

import java.util.ArrayList;
import java.util.List;

final class ForestRangerTrades {
    private ForestRangerTrades() {}

    private record Equipment(ItemLike item, int basePrice) {}

    private record Goods(ItemLike item, int quantity) {}

    private record Purchase(ItemLike item, int quantity, int min, int max, int stock) {}

    private static final List<Equipment> EQUIPMENT = List.of(
            new Equipment(TFItems.STEELEAF_HELMET.get(), 5),
            new Equipment(TFItems.STEELEAF_CHESTPLATE.get(), 8),
            new Equipment(TFItems.STEELEAF_LEGGINGS.get(), 7),
            new Equipment(TFItems.STEELEAF_BOOTS.get(), 4),
            new Equipment(TFItems.STEELEAF_SWORD.get(), 2),
            new Equipment(TFItems.STEELEAF_PICKAXE.get(), 3),
            new Equipment(TFItems.STEELEAF_AXE.get(), 3),
            new Equipment(TFItems.STEELEAF_SHOVEL.get(), 1),
            new Equipment(TFItems.STEELEAF_HOE.get(), 2),
            new Equipment(TFItems.SEEKER_BOW.get(), 12));

    private static final List<Goods> GOODS = List.of(
            new Goods(TFItems.BERRY_MEDLEY.get(), 1),
            new Goods(TFItems.MONSTER_JERKY.get(), 8),
            new Goods(TFItems.BEEF_JERKY.get(), 8),
            new Goods(TFItems.CHICKEN_JERKY.get(), 8),
            new Goods(TFItems.PORK_JERKY.get(), 8),
            new Goods(TFItems.MUTTON_JERKY.get(), 8),
            new Goods(TFItems.RABBIT_JERKY.get(), 8),
            new Goods(TFItems.COD_JERKY.get(), 8),
            new Goods(TFItems.SALMON_JERKY.get(), 8),
            new Goods(TFItems.TROPICAL_FISH_JERKY.get(), 8),
            new Goods(TFItems.FUGU_JERKY.get(), 8),
            new Goods(TFItems.VENISON_JERKY.get(), 8),
            new Goods(TFItems.MEEF_JERKY.get(), 8),
            new Goods(Items.MELON, 4),
            new Goods(Items.PUMPKIN, 4),
            new Goods(TFBlocks.HEDGE.get(), 16));

    private static final List<Purchase> PURCHASES = List.of(
            new Purchase(TFBlocks.TIME_SAPLING.get(), 1, 12, 18, 3),
            new Purchase(TFBlocks.TRANSFORMATION_SAPLING.get(), 1, 12, 18, 3),
            new Purchase(TFBlocks.MINING_SAPLING.get(), 1, 12, 18, 3),
            new Purchase(TFBlocks.SORTING_SAPLING.get(), 1, 12, 18, 3),
            new Purchase(TFBlocks.HOLLOW_OAK_SAPLING.get(), 1, 6, 10, 3),
            new Purchase(TFBlocks.RAINBOW_OAK_SAPLING.get(), 1, 4, 8, 3),
            new Purchase(TFItems.TRANSFORMATION_POWDER.get(), 4, 1, 2, 12),
            new Purchase(TFItems.NAGA_SCALE.get(), 1, 2, 4, 12),
            new Purchase(TFItems.CHARM_OF_KEEPING_1.get(), 1, 3, 5, 12),
            new Purchase(TFItems.CHARM_OF_KEEPING_2.get(), 1, 7, 10, 3),
            new Purchase(TFItems.CHARM_OF_KEEPING_3.get(), 1, 16, 24, 3),
            new Purchase(TFItems.CHARM_OF_LIFE_1.get(), 1, 6, 10, 12),
            new Purchase(TFItems.CHARM_OF_LIFE_2.get(), 1, 12, 18, 3),
            new Purchase(TFItems.EMPERORS_CLOTH.get(), 1, 8, 12, 3),
            new Purchase(TFItems.LAMP_OF_CINDERS.get(), 1, 24, 32, 3),
            new Purchase(TFItems.ICE_BOMB.get(), 4, 2, 4, 12),
            new Purchase(TFItems.ORE_MAGNET.get(), 1, 5, 8, 3),
            new Purchase(TFItems.ORE_METER.get(), 1, 6, 10, 3),
            new Purchase(TFItems.POCKET_WATCH.get(), 1, 8, 12, 3),
            new Purchase(TFItems.MOON_DIAL.get(), 1, 6, 10, 3));

    static MerchantOffers create(ForestRangerEntity ranger) {
        var random = ranger.getRandom();
        var offers = new MerchantOffers();
        var registries = ranger.registryAccess();
        var enchantments =
                registries.registryOrThrow(Registries.ENCHANTMENT).getTag(EnchantmentTags.ON_TRADED_EQUIPMENT);
        for (var gear : sample(EQUIPMENT, 2, random)) {
            int power = random.nextIntBetweenInclusive(5, 19);
            ItemStack result =
                    EnchantmentHelper.enchantItem(random, new ItemStack(gear.item()), power, registries, enchantments);
            offers.add(sale(result, gear.basePrice() + power, 3));
        }
        List<MerchantOffer> potions = new ArrayList<>();
        addPotions(potions, Potions.POISON, 1);
        addPotions(potions, Potions.LONG_POISON, 2);
        addPotions(potions, Potions.STRONG_POISON, 3);
        if (random.nextInt(4) == 0) {
            var poison = Util.getRandom(List.of(Potions.POISON, Potions.LONG_POISON, Potions.STRONG_POISON), random);
            potions.add(sale(flask(poison, false), random.nextIntBetweenInclusive(12, 16), 6));
        }
        offers.addAll(sample(potions, 2, random));
        for (var goods : sample(GOODS, 2, random)) {
            offers.add(sale(new ItemStack(goods.item(), goods.quantity()), 1, 16));
        }
        for (var purchase : sample(PURCHASES, 4, random)) {
            int price = random.nextIntBetweenInclusive(purchase.min(), purchase.max());
            offers.add(new MerchantOffer(
                    new ItemCost(purchase.item().asItem(), purchase.quantity()),
                    new ItemStack(TFItems.STEELEAF_INGOT.get(), price),
                    purchase.stock(),
                    0,
                    0.0F));
        }
        return offers;
    }

    private static void addPotions(List<MerchantOffer> pool, Holder<Potion> poison, int price) {
        ItemStack arrows = PotionContents.createItemStack(Items.TIPPED_ARROW, poison);
        arrows.setCount(16);
        pool.add(sale(arrows, price, 12));
        pool.add(sale(flask(poison, true), price + 2, 6));
        pool.add(sale(PotionContents.createItemStack(Items.SPLASH_POTION, poison), Math.min(price + 1, 3), 6));
        pool.add(sale(PotionContents.createItemStack(Items.LINGERING_POTION, poison), price + 2, 6));
    }

    private static ItemStack flask(Holder<Potion> poison, boolean brittle) {
        ItemStack stack =
                (brittle ? TFItems.BRITTLE_FLASK : TFItems.GREATER_FLASK).get().getDefaultInstance();
        stack.set(
                TFDataComponents.POTION_FLASK_CONTENTS,
                new PotionFlaskComponent(new PotionContents(poison), 3, 0, brittle));
        return stack;
    }

    private static MerchantOffer sale(ItemStack result, int price, int stock) {
        return new MerchantOffer(new ItemCost(TFItems.STEELEAF_INGOT.get(), price), result, stock, 0, 0.0F);
    }

    private static <T> List<T> sample(List<T> pool, int count, RandomSource random) {
        var shuffled = new ArrayList<>(pool);
        Util.shuffle(shuffled, random);
        return shuffled.subList(0, count);
    }
}
