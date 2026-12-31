package com.dawnduskterminal.gametest;

import com.dawnduskterminal.crafting.PoisonPotionIngredient;
import com.dawnduskterminal.modules.terrain.content.TerrainStoneVariants;
import com.dawnduskterminal.modules.terrain.content.TerrainStones;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * 苍穹石与紫苏岩在合成中替代石头与圆石。
 *
 * <p>原版配方把「石头」「圆石」当<b>物品</b>写死在 {@code key}/{@code ingredient} 里，而不是引用标签：
 * 1.21.1 的物品标签里根本没有 {@code minecraft:stone} 与 {@code minecraft:cobblestone}，只有
 * {@code stone_crafting_materials}（熔炉、酿造台）和 {@code stone_tool_materials}（石制工具）两条。
 * 所以只往自造标签里塞一个方块不会有任何效果——标签必须先被配方引用。这里钉住的是最终行为：
 *
 * <ol>
 *   <li>四条 {@code minecraft:} 标签均包含两种石材：两条自定义标签（{@code minecraft:stone}、
 *       {@code minecraft:cobblestone}，供 {@code data/minecraft/recipe} 下那些改写过的原版配方引用），
 *       两条原版就有的材料标签
 *   <li>NeoForge 的两条通用标签也认得它：NeoForge 自己会覆盖一部分原版配方并把原料换成
 *       {@code c:cobblestones/normal}、{@code c:stones}，而<b>它的数据包压得住模组的数据包</b>，
 *       因此本模组扩展这些配方引用的标签
 *   <li>{@code data/minecraft/recipe} 里改写过的每一条配方，至少有一个原料位接受两种石材
 *   <li>石切机自己那条原版配方被 NeoForge 覆盖成写死 {@code minecraft:stone} 的版本，压不过，
 *       所以由 {@code dawnduskterminal:canopy_stone_stonecutter} 补一条
 * </ol>
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class RecipeTagTests {
    /** 改写过的原版配方，以石头为原料的那些（不含石切机，那条单独验） */
    private static final List<String> STONE_RECIPES = List.of(
            "stone_bricks",
            "stone_bricks_from_stone_stonecutting",
            "stone_brick_slab_from_stone_stonecutting",
            "stone_brick_stairs_from_stone_stonecutting",
            "stone_brick_walls_from_stone_stonecutting",
            "chiseled_stone_bricks_stone_from_stonecutting",
            "stone_slab_from_stone_stonecutting",
            "stone_stairs_from_stone_stonecutting",
            "stone_button",
            "stone_pressure_plate",
            "comparator",
            "repeater");

    /** 前四条圆石配方由本模组改写，其余配方通过标签接受替代材料。 */
    private static final List<String> COBBLESTONE_RECIPES = List.of(
            "cobblestone_slab_from_cobblestone_stonecutting",
            "cobblestone_stairs_from_cobblestone_stonecutting",
            "cobblestone_wall_from_cobblestone_stonecutting",
            "stone",
            "mossy_cobblestone_from_vine",
            "mossy_cobblestone_from_moss_block",
            "andesite",
            "diorite",
            "dispenser",
            "dropper",
            "lever",
            "observer",
            "piston",
            "coast_armor_trim_smithing_template",
            "sentry_armor_trim_smithing_template",
            "vex_armor_trim_smithing_template",
            "furnace",
            "brewing_stand",
            "stone_axe",
            "stone_hoe",
            "stone_pickaxe",
            "stone_shovel",
            "stone_sword");

    private static List<Item> testStones() {
        return List.of(TerrainStones.CANOPY_STONE_ITEM.get(), TerrainStones.CHARNOCKITE_ITEM.get());
    }

    @GameTest(template = "ddt_empty")
    public static void modStonesSitInStoneTags(GameTestHelper helper) {
        for (Item stone : testStones()) {
            assertTagged(helper, stone, "minecraft", "stone");
            assertTagged(helper, stone, "minecraft", "cobblestone");
            assertTagged(helper, stone, "minecraft", "stone_crafting_materials");
            assertTagged(helper, stone, "minecraft", "stone_tool_materials");
            assertTagged(helper, stone, "c", "stones");
            assertTagged(helper, stone, "c", "cobblestones/normal");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void vanillaStoneRecipesAcceptModStones(GameTestHelper helper) {
        assertIngredientsAccept(helper, STONE_RECIPES, "stone");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void vanillaCobblestoneRecipesAcceptModStones(GameTestHelper helper) {
        assertIngredientsAccept(helper, COBBLESTONE_RECIPES, "cobblestone");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void stoneBuildingRecipesHaveUniqueResults(GameTestHelper helper) {
        for (Item stone : testStones()) {
            var family =
                    TerrainStoneVariants.of(BuiltInRegistries.ITEM.getKey(stone).getPath());
            assertBuildingRecipes(
                    helper, stone, family.slab().get(), family.stairs().get());
            assertWallRecipe(helper, stone, family.wall().get());
        }
        assertBuildingRecipes(helper, Items.STONE, Items.STONE_SLAB, Items.STONE_STAIRS);
        assertBuildingRecipes(helper, Items.COBBLESTONE, Items.COBBLESTONE_SLAB, Items.COBBLESTONE_STAIRS);
        assertWallRecipe(helper, Items.COBBLESTONE, Items.COBBLESTONE_WALL);
        helper.succeed();
    }

    private static void assertBuildingRecipes(GameTestHelper helper, Item stone, Item slab, Item stairs) {
        var s = new ItemStack(stone);
        var empty = ItemStack.EMPTY;
        assertOnlyResult(helper, RecipeType.CRAFTING, CraftingInput.of(3, 1, List.of(s, s, s)), slab, 6);
        var steps = CraftingInput.of(3, 3, List.of(s, empty, empty, s, s, empty, s, s, s));
        assertOnlyResult(helper, RecipeType.CRAFTING, steps, stairs, 4);
    }

    private static void assertWallRecipe(GameTestHelper helper, Item stone, Item wall) {
        var s = new ItemStack(stone);
        assertOnlyResult(helper, RecipeType.CRAFTING, CraftingInput.of(3, 2, List.of(s, s, s, s, s, s)), wall, 6);
    }

    @GameTest(template = "ddt_empty")
    public static void stoneSmeltingHasUniqueResults(GameTestHelper helper) {
        for (Item stone : testStones()) {
            assertOnlyResult(helper, RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(stone)), Items.STONE, 1);
        }
        var cobblestone = new SingleRecipeInput(new ItemStack(Items.COBBLESTONE));
        assertOnlyResult(helper, RecipeType.SMELTING, cobblestone, Items.STONE, 1);
        var stone = new SingleRecipeInput(new ItemStack(Items.STONE));
        assertOnlyResult(helper, RecipeType.SMELTING, stone, Items.SMOOTH_STONE, 1);
        helper.succeed();
    }

    private static <I extends RecipeInput, R extends Recipe<I>> void assertOnlyResult(
            GameTestHelper helper, RecipeType<R> type, I input, Item expected, int count) {
        var level = helper.getLevel();
        var matches = level.getRecipeManager().getRecipesFor(type, input, level);
        helper.assertTrue(matches.size() == 1, "expected one recipe for " + expected + ", got " + matches);
        var result = matches.getFirst().value().assemble(input, level.registryAccess());
        helper.assertTrue(
                result.is(expected) && result.getCount() == count,
                "expected " + count + " " + expected + ", got " + result);
    }

    @GameTest(template = "ddt_empty")
    public static void poisonPotionIngredientRejectsTippedArrow(GameTestHelper helper) {
        helper.assertTrue(
                PoisonPotionIngredient.INSTANCE.test(PotionContents.createItemStack(Items.POTION, Potions.POISON)),
                "a poison potion must be accepted");
        helper.assertTrue(
                PoisonPotionIngredient.INSTANCE.test(
                        PotionContents.createItemStack(Items.SPLASH_POTION, Potions.POISON)),
                "a splash poison potion must be accepted");
        helper.assertTrue(
                PoisonPotionIngredient.INSTANCE.test(
                        PotionContents.createItemStack(Items.LINGERING_POTION, Potions.POISON)),
                "a lingering poison potion must be accepted");
        helper.assertFalse(
                PoisonPotionIngredient.INSTANCE.test(
                        PotionContents.createItemStack(Items.TIPPED_ARROW, Potions.POISON)),
                "a tipped arrow must not stand in for a poison potion");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void modStonesCraftAStonecutter(GameTestHelper helper) {
        var level = helper.getLevel();
        for (Item stone : testStones()) {
            var input = CraftingInput.of(
                    3,
                    2,
                    List.of(
                            ItemStack.EMPTY,
                            new ItemStack(Items.IRON_INGOT),
                            ItemStack.EMPTY,
                            new ItemStack(stone),
                            new ItemStack(stone),
                            new ItemStack(stone)));
            boolean matches = level.getRecipeManager().getRecipes().stream()
                    .anyMatch(holder -> holder.value() instanceof CraftingRecipe recipe
                            && recipe.getResultItem(level.registryAccess()).is(Items.STONECUTTER)
                            && recipe.matches(input, level));
            helper.assertTrue(matches, "a stonecutter recipe must accept " + stone);
        }
        helper.succeed();
    }

    private static void assertTagged(GameTestHelper helper, Item item, String namespace, String path) {
        TagKey<Item> tag = ItemTags.create(ResourceLocation.fromNamespaceAndPath(namespace, path));
        helper.assertTrue(new ItemStack(item).is(tag), item + " must be in #" + namespace + ":" + path);
    }

    /**
     * 每条配方均须存在，且允许两种模组石材替代对应原料。
     *
     * <p>{@code RecipeManager#getRecipes} 给的是全量配方（含数据包覆盖后的那版），所以这是在验最终生效的那一版，
     * 而不是「我们写了什么文件」
     */
    private static void assertIngredientsAccept(GameTestHelper helper, List<String> recipePaths, String group) {
        RecipeManager manager = helper.getLevel().getRecipeManager();
        for (String path : recipePaths) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("minecraft", path);
            RecipeHolder<?> holder = manager.getRecipes().stream()
                    .filter(candidate -> candidate.id().equals(id))
                    .findFirst()
                    .orElse(null);
            helper.assertTrue(holder != null, "recipe " + id + " (" + group + ") is missing from the recipe manager");
            for (Item stone : testStones()) {
                helper.assertTrue(
                        accepts(holder, new ItemStack(stone)),
                        "recipe " + id + " (" + group + ") must accept " + stone);
            }
        }
    }

    private static boolean accepts(RecipeHolder<?> holder, ItemStack stack) {
        return holder.value().getIngredients().stream().anyMatch(ingredient -> ingredient.test(stack));
    }

    private RecipeTagTests() {}
}
