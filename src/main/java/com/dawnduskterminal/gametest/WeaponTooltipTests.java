package com.dawnduskterminal.gametest;

import com.dawnduskterminal.common.WeaponDamage;
import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.experiment.content.Experiment032;
import com.dawnduskterminal.modules.experiment.content.Experiment033;
import com.dawnduskterminal.modules.experiment.content.Experiment043;
import com.dawnduskterminal.modules.experiment.content.Experiment066;
import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;
import com.dawnduskterminal.modules.experiment.e055.content.Experiment055;
import com.dawnduskterminal.modules.experiment.e095.content.Experiment095;
import com.dawnduskterminal.modules.terrain.content.Sunflowers;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** 不靠属性面板显示伤害的武器各自带一条简洁的伤害数值。 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class WeaponTooltipTests {
    private WeaponTooltipTests() {}

    @GameTest(template = "ddt_empty")
    public static void weaponsShowDamageLineAndGhostFlowersUseScalingText(GameTestHelper helper) {
        JsonObject zh = readJson(helper, "/assets/dawnduskterminal/lang/zh_cn.json");
        JsonObject en = readJson(helper, "/assets/dawnduskterminal/lang/en_us.json");
        helper.assertTrue(zh.has(WeaponDamage.TOOLTIP_KEY) && en.has(WeaponDamage.TOOLTIP_KEY), "伤害格式键缺失");
        for (Item item : List.of(
                Weapons.PRISM_STAFF.get(),
                Weapons.FIREWORK_MACHINEBOW.get(),
                Weapons.TEARS_OF_BLOOD.get(),
                Weapons.NIGHT_MOTH.get(),
                Weapons.DEAD_MANS_FEATHER_FAN.get(),
                Weapons.GREAT_HORN.get(),
                Weapons.MELONGUN.get(),
                Weapons.PUMPKINGUN.get(),
                ExpowheelFleshbook.RING.get(),
                ExpowheelFleshbook.ITEM.get(),
                Experiment032.ITEM.get(),
                Experiment033.ITEM.get(),
                Experiment043.ITEM.get(),
                Experiment055.ITEM.get(),
                Experiment066.ITEM.get(),
                Experiment095.ITEM.get())) {
            helper.assertFalse(tooltipKeys(item).stream().noneMatch(WeaponDamage.TOOLTIP_KEY::equals), "缺少伤害行 " + item);
        }
        for (Item item : List.of(Sunflowers.GHOFLOWER_ITEM.get(), Sunflowers.LUNAR_GHOFLOWER_ITEM.get())) {
            String key = item.getDescriptionId() + ".damage";
            helper.assertTrue(zh.has(key) && en.has(key), "鬼花缺少伤害说明 " + key);
            helper.assertFalse(tooltipKeys(item).stream().noneMatch(key::equals), "鬼花缺少伤害说明 " + key);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void damageValuesFollowStackEnchantments(GameTestHelper helper) {
        var enchants = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        assertDamage(helper, new ItemStack(Experiment032.ITEM.get()), "1");
        assertDamage(helper, new ItemStack(Experiment033.ITEM.get()), "1");
        assertDamage(helper, new ItemStack(Weapons.NIGHT_MOTH.get()), "2");
        assertDamage(helper, new ItemStack(Weapons.DEAD_MANS_FEATHER_FAN.get()), "8");
        assertDamage(helper, new ItemStack(Weapons.GREAT_HORN.get()), "3");
        assertDamage(helper, new ItemStack(Experiment055.ITEM.get()), "7.2");
        assertDamage(helper, new ItemStack(Experiment066.ITEM.get()), "7");
        assertDamage(helper, new ItemStack(Experiment095.ITEM.get()), "16");

        ItemStack prism = new ItemStack(Weapons.PRISM_STAFF.get());
        prism.enchant(enchants.getHolderOrThrow(Enchantments.POWER), 2);
        assertDamage(helper, prism, "10");

        ItemStack tears = new ItemStack(Weapons.TEARS_OF_BLOOD.get());
        tears.enchant(enchants.getHolderOrThrow(Enchantments.POWER), 5);
        assertDamage(helper, tears, "8");

        ItemStack firework = new ItemStack(Weapons.FIREWORK_MACHINEBOW.get());
        firework.enchant(enchants.getHolderOrThrow(Enchantments.POWER), 2);
        assertDamage(helper, firework, "28.5");

        ItemStack melon = new ItemStack(Weapons.MELONGUN.get());
        melon.enchant(enchants.getHolderOrThrow(Enchantments.POWER), 5);
        assertDamage(helper, melon, "10");

        ItemStack pumpkin = new ItemStack(Weapons.PUMPKINGUN.get());
        pumpkin.enchant(enchants.getHolderOrThrow(Enchantments.POWER), 5);
        assertDamage(helper, pumpkin, "26");

        ItemStack ring = new ItemStack(ExpowheelFleshbook.RING.get());
        ring.enchant(enchants.getHolderOrThrow(Enchantments.SHARPNESS), 5);
        assertDamage(helper, ring, "7");

        ItemStack book = new ItemStack(ExpowheelFleshbook.ITEM.get());
        book.enchant(enchants.getHolderOrThrow(Enchantments.SHARPNESS), 5);
        assertDamage(helper, book, "15");

        ItemStack jet = new ItemStack(Experiment043.ITEM.get());
        jet.enchant(enchants.getHolderOrThrow(Enchantments.FLAME), 2);
        jet.enchant(enchants.getHolderOrThrow(Enchantments.FIRE_ASPECT), 1);
        assertDamage(helper, jet, "7");
        helper.succeed();
    }

    private static void assertDamage(GameTestHelper helper, ItemStack stack, String expected) {
        helper.assertTrue(
                tooltipDamage(stack).equals(expected),
                stack + " should show damage " + expected + ", got " + tooltipDamage(stack));
    }

    private static List<String> tooltipKeys(Item item) {
        List<String> keys = new ArrayList<>();
        for (Component line : tooltip(item)) {
            if (line.getContents() instanceof TranslatableContents contents) {
                keys.add(contents.getKey());
            }
        }
        return keys;
    }

    private static String tooltipDamage(ItemStack stack) {
        for (Component line : tooltip(stack.getItem(), stack)) {
            if (line.getContents() instanceof TranslatableContents contents
                    && contents.getKey().equals(WeaponDamage.TOOLTIP_KEY)
                    && contents.getArgs().length > 0) {
                return String.valueOf(contents.getArgs()[0]);
            }
        }
        return "";
    }

    private static List<Component> tooltip(Item item) {
        return tooltip(item, new ItemStack(item));
    }

    private static List<Component> tooltip(Item item, ItemStack stack) {
        List<Component> tooltip = new ArrayList<>();
        item.appendHoverText(stack, Item.TooltipContext.EMPTY, tooltip, TooltipFlag.NORMAL);
        return tooltip;
    }

    private static JsonObject readJson(GameTestHelper helper, String resource) {
        try (InputStream stream = WeaponTooltipTests.class.getResourceAsStream(resource)) {
            helper.assertTrue(stream != null, resource + " must ship inside the mod resources");
            return JsonParser.parseString(new String(stream.readAllBytes(), StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (IOException problem) {
            throw new AssertionError("reading " + resource + " failed", problem);
        }
    }
}
