package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.equipment.content.PhantomShield;
import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.content.Experiment037;
import com.dawnduskterminal.modules.experiment.content.Experiment038;
import com.dawnduskterminal.modules.experiment.content.Experiment040;
import com.dawnduskterminal.modules.experiment.content.Experiment041;
import com.dawnduskterminal.modules.experiment.content.Experiment043;
import com.dawnduskterminal.modules.experiment.content.Experiment046;
import com.dawnduskterminal.modules.experiment.content.Experiment047;
import com.dawnduskterminal.modules.experiment.content.Experiment048;
import com.dawnduskterminal.modules.experiment.content.Experiment049;
import com.dawnduskterminal.modules.experiment.content.Experiment050;
import com.dawnduskterminal.modules.experiment.content.Experiment060;
import com.dawnduskterminal.modules.experiment.content.Experiment066;
import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;
import com.dawnduskterminal.modules.experiment.e045.content.Experiment045;
import com.dawnduskterminal.modules.experiment.e057.content.Experiment057;
import com.dawnduskterminal.modules.experiment.item.ExperimentRepair;
import com.dawnduskterminal.modules.material.content.LeatherBlocks;
import com.dawnduskterminal.modules.material.content.Materials;
import com.dawnduskterminal.modules.terrain.content.SkygatePine;
import com.dawnduskterminal.modules.terrain.content.TowerWood;
import com.dawnduskterminal.server.DdtServerEvents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFItems;

import java.util.List;
import java.util.Map;

/** 维修材料、维修量与耐久修改的规格。 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class RepairRulesTests {
    private static final List<Item> TOWER_GEAR = List.of(
            Experiment036.ITEM.get(),
            Experiment037.ITEM.get(),
            Experiment038.ITEM.get(),
            Experiment040.ITEM.get(),
            Experiment041.ITEM.get(),
            Experiment046.ITEM.get(),
            Experiment047.ITEM.get(),
            Experiment048.ITEM.get(),
            Experiment049.ITEM.get(),
            Experiment050.ITEM.get());

    @GameTest(template = "ddt_empty")
    public static void towerGearUsesThreeIngotsWithGradedRestoration(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (Item item : TOWER_GEAR) {
            ItemStack gear = new ItemStack(item);
            for (Item ingot : List.of(
                    Materials.CARMINITE_INGOT.get(),
                    Materials.SCARLET_MOLYBDENUM_INGOT.get(),
                    Materials.HUI_INGOT.get())) {
                helper.assertTrue(item.isValidRepairItem(gear, new ItemStack(ingot)), item + " 应当可用 " + ingot + " 修复");
                ItemStack damaged = gear.copy();
                damaged.setDamageValue(damaged.getMaxDamage() - 1);
                AnvilUpdateEvent event = new AnvilUpdateEvent(damaged, new ItemStack(ingot), "", 0, player);
                DdtServerEvents.onAnvilUpdate(event);
                int expected = Math.max(
                        0,
                        damaged.getDamageValue()
                                - ExperimentRepair.restoreAmount(damaged.getMaxDamage(), new ItemStack(ingot)));
                helper.assertTrue(
                        event.getOutput().is(item) && event.getOutput().getDamageValue() == expected,
                        item + " 用 " + ingot + " 修复后的耐久损耗应为 " + expected + "，实际为 "
                                + event.getOutput().getDamageValue());
                helper.assertTrue(event.getMaterialCost() == 1, "每次维修消耗一枚锭");
            }
            helper.assertFalse(item.isValidRepairItem(gear, new ItemStack(Items.DIAMOND)), item + " 不应再用钻石修复");
            helper.assertFalse(item.isValidRepairItem(gear, new ItemStack(Items.IRON_INGOT)), item + " 不应使用铁锭修复");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void otherItemsUseTheirSpecifiedRepairMaterials(GameTestHelper helper) {
        Map<Item, Item> repairs = Map.ofEntries(
                Map.entry(PhantomShield.ITEM.get(), TFItems.KNIGHTMETAL_INGOT.get()),
                Map.entry(Experiment045.ITEM.get(), TowerWood.MOUNTED_TOWERWOOD_ITEM.get()),
                Map.entry(Weapons.PRISM_STAFF.get(), Materials.SKY_SLICES.get()),
                Map.entry(Weapons.FIREWORK_MACHINEBOW.get(), SkygatePine.SKYGATE_PINE_LOG_ITEM.get()),
                Map.entry(Weapons.TEARS_OF_BLOOD.get(), LeatherBlocks.CARMINITED_LEATHER_ITEM.get()),
                Map.entry(Weapons.DEAD_MANS_FEATHER_FAN.get(), TFItems.EXANIMATE_ESSENCE.get()),
                Map.entry(Weapons.GREAT_HORN.get(), TFItems.KNIGHTMETAL_INGOT.get()),
                Map.entry(Weapons.MELONGUN.get(), TFItems.LIVEROOT.get()),
                Map.entry(Weapons.PUMPKINGUN.get(), TFItems.LIVEROOT.get()),
                Map.entry(
                        com.dawnduskterminal.modules.equipment.content.StringFishingRod.ITEM.get(),
                        Materials.STRING.get()));
        for (var entry : repairs.entrySet()) {
            Item item = entry.getKey();
            ItemStack stack = new ItemStack(item);
            helper.assertTrue(
                    item.isValidRepairItem(stack, new ItemStack(entry.getValue())),
                    item + " 应当可用 " + entry.getValue() + " 修复");
            helper.assertFalse(item.isValidRepairItem(stack, new ItemStack(Items.OAK_PLANKS)), item + " 不应可用木板修复");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void deadMansFanFillsWithExanimateEssence(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack fan = new ItemStack(Weapons.DEAD_MANS_FEATHER_FAN.get());
        fan.setDamageValue(fan.getMaxDamage() - 7);
        AnvilUpdateEvent event =
                new AnvilUpdateEvent(fan, new ItemStack(TFItems.EXANIMATE_ESSENCE.get()), "", 0, player);
        DdtServerEvents.onAnvilUpdate(event);
        helper.assertTrue(event.getOutput().is(fan.getItem()), "死人羽扇应当输出修复结果");
        helper.assertTrue(event.getOutput().getDamageValue() == 0, "尸化精华应当直接补满死人羽扇");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void nightMothRecipeAcceptsAnyTfBerryAndStingberryFills(GameTestHelper helper) {
        List<Item> berries = List.of(
                TFItems.TORCHBERRIES.get(),
                TFItems.RASPBERRY.get(),
                TFItems.BLUEBERRY.get(),
                TFItems.BLACKBERRY.get(),
                TFItems.MALOBERRY.get(),
                TFItems.BLIGHTBERRY.get(),
                TFItems.DUSKBERRY.get(),
                TFItems.SKYBERRY.get(),
                TFItems.STINGBERRY.get());
        for (Item berry : berries) {
            ItemStack queen = new ItemStack(TFItems.MOONWORM_QUEEN.get());
            queen.setDamageValue(100);
            ItemStack result = craftNightMoth(helper, queen, berry);
            helper.assertTrue(result.is(Weapons.NIGHT_MOTH.get()), "夜蛾合成产物错误 " + result);
            int expected = berry == TFItems.STINGBERRY.get() ? 0 : 100;
            helper.assertTrue(
                    result.getDamageValue() == expected,
                    "用 " + berry + " 合成的夜蛾耐久损耗应为 " + expected + "，实际为 " + result.getDamageValue());
        }
        helper.succeed();
    }

    private static ItemStack craftNightMoth(GameTestHelper helper, ItemStack queen, Item berry) {
        CraftingInput input = CraftingInput.of(
                3,
                3,
                List.of(
                        new ItemStack(Materials.CARID.get()),
                        new ItemStack(Materials.ILLUSTRIOUS_POWDER.get()),
                        new ItemStack(Materials.CARID.get()),
                        new ItemStack(TFItems.GELATINOUS_SLIME_DROP.get()),
                        queen,
                        new ItemStack(TFItems.GELATINOUS_SLIME_DROP.get()),
                        new ItemStack(TFItems.RAVEN_FEATHER.get()),
                        new ItemStack(berry),
                        new ItemStack(TFItems.RAVEN_FEATHER.get())));
        for (var holder :
                helper.getLevel().getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, helper.getLevel())) {
            ItemStack result = holder.value().assemble(input, helper.getLevel().registryAccess());
            if (result.is(Weapons.NIGHT_MOTH.get())) {
                return result;
            }
        }
        return ItemStack.EMPTY;
    }

    @GameTest(template = "ddt_empty")
    public static void updatedDurabilitiesMatchTheSpecifiedValues(GameTestHelper helper) {
        Map<Item, Integer> expected = Map.ofEntries(
                Map.entry(Experiment043.ITEM.get(), 256),
                Map.entry(Experiment046.ITEM.get(), 256),
                Map.entry(Experiment057.ITEM.get(), 256),
                Map.entry(Experiment060.ITEM.get(), 1024),
                Map.entry(Experiment066.ITEM.get(), 256),
                Map.entry(Weapons.TEARS_OF_BLOOD.get(), 512),
                Map.entry(Weapons.NIGHT_MOTH.get(), 512),
                Map.entry(com.dawnduskterminal.modules.equipment.content.StringFishingRod.ITEM.get(), 256),
                Map.entry(ExpowheelFleshbook.ITEM.get(), 512));
        for (var entry : expected.entrySet()) {
            int actual = new ItemStack(entry.getKey()).getMaxDamage();
            helper.assertTrue(
                    actual == entry.getValue(), entry.getKey() + " 的耐久应为 " + entry.getValue() + "，实际为 " + actual);
        }
        helper.succeed();
    }

    private RepairRulesTests() {}
}
