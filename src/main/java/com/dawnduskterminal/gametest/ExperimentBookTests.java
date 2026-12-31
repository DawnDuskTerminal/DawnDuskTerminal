package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.content.Experiment042;
import com.dawnduskterminal.modules.experiment.content.Experiment043;
import com.dawnduskterminal.modules.experiment.content.Experiment066;
import com.dawnduskterminal.modules.experiment.content.Experiment074;
import com.dawnduskterminal.modules.experiment.content.Experiment079;
import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;
import com.dawnduskterminal.modules.experiment.e052.content.Experiment052;
import com.dawnduskterminal.modules.experiment.e055.content.Experiment055;
import com.dawnduskterminal.modules.experiment.e057.content.Experiment057;
import com.dawnduskterminal.modules.experiment.e065.content.Experiment065;
import com.dawnduskterminal.modules.experiment.e069.content.Experiment069;
import com.dawnduskterminal.modules.experiment.e095.content.Experiment095;
import com.dawnduskterminal.modules.experiment.item.ExperimentBookItem.Origin;
import com.dawnduskterminal.modules.experiment.registry.DataComponentRegistry;
import com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry;
import com.dawnduskterminal.modules.machine.content.AntibuildBlockType2;
import com.dawnduskterminal.modules.machine.content.AntibuilderType2;
import com.dawnduskterminal.modules.machine.content.AntibuiltBlock;
import com.dawnduskterminal.modules.machine.content.E115Regenerator;
import com.dawnduskterminal.modules.machine.content.LockedTower;
import com.dawnduskterminal.modules.machine.content.TowerdevBuilderType2;
import com.dawnduskterminal.modules.material.content.LeatherBlocks;
import com.dawnduskterminal.modules.material.content.Materials;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.modules.terrain.content.TowerRunes;
import com.dawnduskterminal.modules.terrain.content.TowerWood;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFItems;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;

@GameTestHolder(ExpowheelTests.TEMPLATE_NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ExperimentBookTests {
    @GameTest(template = "ddt_empty")
    public static void repairWithMatchingBook(GameTestHelper helper) {
        for (var item : List.of(
                Experiment043.ITEM.get(),
                Experiment057.ITEM.get(),
                Experiment066.ITEM.get(),
                Experiment095.ITEM.get(),
                ExpowheelFleshbook.ITEM.get())) {
            var weapon = new ItemStack(item);
            boolean flesh = weapon.is(Experiment095.ITEM.get()) || weapon.is(ExpowheelFleshbook.ITEM.get());
            var book = new ItemStack(flesh ? Experiment079.ITEM.get() : Experiment042.ITEM.get());
            var wrong = new ItemStack(flesh ? Experiment042.ITEM.get() : Experiment079.ITEM.get());
            wrong.set(DataComponentRegistry.BOOK_ORIGIN, Origin.CHEST);
            weapon.setDamageValue(5);
            helper.assertTrue(craft(helper, weapon, wrong).isEmpty(), "异种书籍不应修复武器。");
            for (var origin : Origin.values()) {
                book.set(DataComponentRegistry.BOOK_ORIGIN, origin);
                var result = craft(helper, book, weapon);
                if (origin == Origin.BLANK) {
                    helper.assertTrue(result.isEmpty(), "空白书不应修复武器。");
                } else {
                    helper.assertTrue(result.is(item) && !result.isDamaged(), "对应书籍应当修复武器。");
                    helper.assertTrue(craft(helper, result, book).isEmpty(), "耐久度已满时不应消耗书籍。");
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void onlyChestOriginalsCanBeCopied(GameTestHelper helper) {
        var level = helper.getLevel();
        var table = level.getServer()
                .reloadableRegistries()
                .getLootTable(ResourceKey.create(
                        Registries.LOOT_TABLE, DawnDuskTerminal.id("chests/towerwood_warehouse_books")));
        var params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .create(LootContextParamSets.CHEST);
        ItemStack original = ItemStack.EMPTY;
        for (int seed = 1; seed <= 64 && original.isEmpty(); seed++) {
            for (var stack : table.getRandomItems(params, seed)) {
                if (stack.is(Experiment042.ITEM.get())) original = stack;
            }
        }
        var paper = new ItemStack(Items.PAPER);
        var tower = craft(helper, paper, paper, new ItemStack(TowerWood.MOUNTED_TOWERWOOD.get()), paper);
        checkCopies(helper, tower, original, Experiment042.ITEM.get());

        var meat = new ItemStack(Experiment074.ITEM.get());
        var extra = craft(helper, new ItemStack(Items.BEEF), meat);
        helper.assertTrue(extra.is(meat.getItem()) && extra.getCount() == 2, "生肉应当增殖活的肉块。");
        helper.assertTrue(craft(helper, meat, new ItemStack(Items.COOKED_BEEF)).isEmpty(), "熟肉不应参与增殖。");
        var page = craft(helper, meat, paper);
        helper.assertTrue(
                page.is(ExperimentRegistry.simpleItems().get(77).get()) && page.getCount() == 2, "应当产出两张 077。");
        var flesh = craft(helper, page, page, page, new ItemStack(LeatherBlocks.CARMINITED_LEATHER.get()));
        var chest = new ItemStack(Experiment079.ITEM.get());
        chest.set(DataComponentRegistry.BOOK_ORIGIN, Origin.CHEST);
        checkCopies(helper, flesh, chest, Experiment079.ITEM.get());
        helper.succeed();
    }

    private static void checkCopies(GameTestHelper helper, ItemStack blank, ItemStack chest, ItemLike book) {
        var origin = DataComponentRegistry.BOOK_ORIGIN;
        helper.assertTrue(blank.is(book.asItem()) && blank.get(origin) == Origin.BLANK, "空白书的来源有误。");
        helper.assertTrue(chest.is(book.asItem()) && chest.get(origin) == Origin.CHEST, "宝箱原本的来源有误。");
        var feather = new ItemStack(TFItems.RAVEN_FEATHER.get());
        var tears = new ItemStack(TFItems.FIERY_TEARS.get());
        var copies = craft(helper, chest, tears, feather, blank);
        helper.assertTrue(
                copies.is(book.asItem()) && copies.getCount() == 2 && copies.get(origin) == Origin.COPY, "应当产出两本抄本。");
        for (var invalid : List.of(blank, copies, new ItemStack(book))) {
            helper.assertTrue(craft(helper, blank, invalid, feather, tears).isEmpty(), "只有原本可供抄写。");
        }
        helper.assertTrue(craft(helper, chest, chest, tears, feather).isEmpty(), "抄写必须消耗空白书。");
    }

    @GameTest(template = "ddt_empty")
    public static void booksRequireTheCorrectMaterials(GameTestHelper helper) {
        var tower = new ItemStack(Experiment042.ITEM.get());
        var flesh = new ItemStack(Experiment079.ITEM.get());
        var core = new ItemStack(ExperimentRegistry.simpleItems().get(58).get());
        var music = new ItemStack(Experiment055.ITEM.get());
        var other = new ItemStack(ExperimentRegistry.simpleItems().get(72).get());
        var charm = new ItemStack(TFItems.CHARM_OF_LIFE_1.get());
        for (Origin origin : Origin.values()) {
            tower.set(DataComponentRegistry.BOOK_ORIGIN, origin);
            flesh.set(DataComponentRegistry.BOOK_ORIGIN, origin);
            boolean written = origin != Origin.BLANK;
            helper.assertTrue(
                    craft(helper, tower, core, rune(TowerRune.ENCASED_FIRE_JET)).is(Experiment043.ITEM.get())
                            == written,
                    "043 的原料有误。");
            helper.assertTrue(
                    craft(helper, core, rune(TowerRune.GHAST_TRAP), tower).is(Experiment066.ITEM.get()) == written,
                    "066 的原料有误。");
            var blade =
                    craft(helper, new ItemStack(Items.DIAMOND_SWORD), tower, core, rune(TowerRune.REAPPEARING_BLOCK));
            helper.assertTrue(blade.is(Experiment057.ITEM.get()) == written, "057 应当接受攻击伤害为 7 的剑。");
            for (var disc : List.of(
                    TFItems.MUSIC_DISC_MOTION,
                    TFItems.MUSIC_DISC_HOME,
                    TFItems.MUSIC_DISC_FINDINGS,
                    TFItems.MUSIC_DISC_WAYFARER,
                    TFItems.MUSIC_DISC_MAKER,
                    TFItems.MUSIC_DISC_STEPS,
                    TFItems.MUSIC_DISC_THREAD,
                    TFItems.MUSIC_DISC_SUPERSTITIOUS,
                    TFItems.MUSIC_DISC_RADIANCE)) {
                helper.assertTrue(
                        craft(helper, flesh, music, other, new ItemStack(disc.get()), charm)
                                        .is(Experiment095.ITEM.get())
                                == written,
                        "095 的唱片匹配有误。" + disc.getId());
            }
            var dance = craft(
                    helper,
                    flesh,
                    new ItemStack(Experiment057.ITEM.get()),
                    new ItemStack(ExpowheelFleshbook.RING.get()),
                    charm);
            helper.assertTrue(dance.is(ExpowheelFleshbook.ITEM.get()) == written, "博览轮舞的原料有误。");
        }
        for (var rejected : List.of(Items.IRON_SWORD, Items.DIAMOND_AXE)) {
            helper.assertTrue(
                    craft(helper, tower, core, rune(TowerRune.REAPPEARING_BLOCK), new ItemStack(rejected))
                            .isEmpty(),
                    "攻击不足的剑和斧均应被拒绝。");
        }
        helper.assertTrue(
                craft(helper, flesh, music, other, new ItemStack(Items.MUSIC_DISC_CAT), charm)
                        .isEmpty(),
                "原版唱片不能替代暮色森林唱片。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void allRunesSmeltAndOnlyHighTiersCompleteTheRing(GameTestHelper helper) {
        var level = helper.getLevel();
        var high = EnumSet.of(
                TowerRune.ANTIBUILDER,
                TowerRune.TOWERDEV_BUILDER_TYPE2,
                TowerRune.ANTIBUILDER_TYPE2,
                TowerRune.EXPERIMENT_052,
                TowerRune.EXPERIMENT_065,
                TowerRune.EXPERIMENT_069);
        var grid = new ItemStack[9];
        Arrays.fill(grid, rune(TowerRune.VANISHING_BLOCK));
        grid[4] = new ItemStack(Materials.HUI_INGOT.get());
        for (var rune : TowerRune.VALUES) {
            var input = new SingleRecipeInput(new ItemStack(source(rune)));
            var result = level.getRecipeManager()
                    .getRecipeFor(RecipeType.SMELTING, input, level)
                    .map(recipe -> recipe.value().assemble(input, level.registryAccess()))
                    .orElse(ItemStack.EMPTY);
            helper.assertTrue(ItemStack.matches(result, rune(rune)), "符文烧炼结果有误。" + rune);
            grid[0] = result;
            helper.assertTrue(
                    craft(helper, grid).is(ExpowheelFleshbook.RING.get()) == high.contains(rune), "符文等级判定有误。" + rune);
        }
        for (int i = 0; i < 9; i++) {
            if (i == 4) continue;
            grid[i] = rune(TowerRune.ANTIBUILDER);
            helper.assertTrue(craft(helper, grid).is(ExpowheelFleshbook.RING.get()), "外圈任意位置均可放置高阶符文。");
            grid[i] = rune(TowerRune.GHAST_TRAP);
        }
        grid[4] = rune(TowerRune.ANTIBUILDER);
        grid[0] = new ItemStack(Materials.HUI_INGOT.get());
        helper.assertTrue(craft(helper, grid).isEmpty(), "金属锭必须位于中心。");
        helper.succeed();
    }

    private static ItemLike source(TowerRune rune) {
        return switch (rune) {
            case NONE -> throw new IllegalArgumentException();
            case VANISHING_BLOCK -> TFBlocks.VANISHING_BLOCK.get();
            case UNBREAKABLE_VANISHING_BLOCK -> TowerRunes.block(TowerRune.VANISHING_BLOCK);
            case REAPPEARING_BLOCK -> TFBlocks.REAPPEARING_BLOCK.get();
            case LOCKED_VANISHING_BLOCK -> TFBlocks.LOCKED_VANISHING_BLOCK.get();
            case CARMINITE_BUILDER -> TFBlocks.CARMINITE_BUILDER.get();
            case ANTIBUILDER -> TFBlocks.ANTIBUILDER.get();
            case CARMINITE_REACTOR -> TFBlocks.CARMINITE_REACTOR.get();
            case GHAST_TRAP -> TFBlocks.GHAST_TRAP.get();
            case ENCASED_FIRE_JET -> TFBlocks.ENCASED_FIRE_JET.get();
            case ENCASED_SMOKER -> TFBlocks.ENCASED_SMOKER.get();
            case LOCKED_TOWER -> LockedTower.BLOCK.get();
            case TOWERDEV_BUILDER_TYPE2 -> TowerdevBuilderType2.BLOCK.get();
            case ANTIBUILDER_TYPE2 -> AntibuilderType2.BLOCK.get();
            case E_115_REGENERATOR -> E115Regenerator.BLOCK.get();
            case EXPERIMENT_052 -> Experiment052.BLOCK.get();
            case EXPERIMENT_065 -> Experiment065.BLOCK.get();
            case EXPERIMENT_069 -> Experiment069.BLOCK.get();
        };
    }

    @GameTest(template = "ddt_empty")
    public static void antibuilderUpgradesUseTheSpecifiedLayout(GameTestHelper helper) {
        var block =
                craft(helper, new ItemStack(Materials.BLOOD_RUPERT.get()), new ItemStack(AntibuiltBlock.ITEM.get()));
        helper.assertTrue(block.is(AntibuildBlockType2.ITEM.get()), "反建方块二型的原料有误。");
        var wood = new ItemStack(TFBlocks.ENCASED_TOWERWOOD.get());
        var builder = new ItemStack(TFBlocks.CARMINITE_BUILDER.get());
        var ingot = new ItemStack(Materials.HUI_INGOT.get());
        var observer = new ItemStack(Items.OBSERVER);
        helper.assertTrue(
                craft(helper, wood, builder, wood, ingot, block, ingot, wood, observer, wood)
                        .is(AntibuilderType2.ITEM.get()),
                "反建器二型的配方有误。");
        helper.assertTrue(
                craft(helper, wood, observer, wood, ingot, block, ingot, wood, builder, wood)
                        .isEmpty(),
                "建造器与侦测器不可互换。");
        helper.assertTrue(
                craft(helper, wood, builder, wood, ingot, block, wood, wood, observer, wood)
                        .isEmpty(),
                "反建器二型必须使用两枚金属锭。");
        helper.succeed();
    }

    private static ItemStack rune(TowerRune rune) {
        return new ItemStack(TowerRunes.block(rune));
    }

    private static ItemStack craft(GameTestHelper helper, ItemStack... items) {
        int width = items.length == 4 ? 2 : Math.min(3, items.length);
        int height = Math.ceilDiv(items.length, width);
        var grid = Arrays.copyOf(items, width * height);
        Arrays.fill(grid, items.length, grid.length, ItemStack.EMPTY);
        var input = CraftingInput.of(width, height, List.of(grid));
        var level = helper.getLevel();
        return level.getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(recipe -> recipe.value().assemble(input, level.registryAccess()))
                .orElse(ItemStack.EMPTY);
    }
}
