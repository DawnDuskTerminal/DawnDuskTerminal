package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.content.Experiment107;
import com.dawnduskterminal.modules.food.block.SusCakeBlock;
import com.dawnduskterminal.modules.food.content.SusCakes;
import com.dawnduskterminal.modules.food.enums.SusCakeFlavor;
import com.dawnduskterminal.modules.food.item.SusCakeItem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFItems;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 七种可疑蛋糕（{@code sus_cake_<口味>}）的规格
 *
 * <p>它们逐条对标暮色森林的试验物品 115：物品是一片、摆下来是只剩 1 片的方块、拿物品点缺口一次补一片、
 * 潜行点缺口一次取回一片（最后一片整块取回）、空手点吃一片、状态 {@code slices} 1~8（剩余片数）、
 * 比较器直接读剩余片数；无序配方的原料里都有试验物品 115。与 115 的差别：一片默认 6 点饥饿 4 点饱和度
 * （血橙与红丝绒是 8 与 8，115 是 4 与 2.4）；方块不用撒红石粉，吃到一半的随机刻会自己补一片
 * （115 要先撒粉成 {@code regenerate} 那版才补）。红丝绒暂无配方，所以配方那条只覆盖其余六种。
 * 另有整块的那一件：试验物品 107（摆下来即满的 8 片，一个物品当 8 片吃），方块仍是 {@code sus_cake_red_velvet}
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class SusCakeTests {
    private static final int NUTRITION = 6;

    private static final int EIGHT_NUTRITION = 8;

    private static final int SUS_CAKE_COUNT = 7;

    /** 六条配方的第一条原料都是暮色森林的 115，注册名从注册项反查 */
    private static final String EXPERIMENT_115 =
            BuiltInRegistries.ITEM.getKey(TFItems.EXPERIMENT_115.get()).toString();

    /**
     * 有配方的那六种：无序配方的原料，第一条都是暮色森林的试验物品 115
     *
     * <p>顺序不参与匹配（无序配方本来就只看集合），这里只是把「一条配方吃什么」写死。
     * 红丝绒暂无配方，所以不在这张表里
     */
    private static final Map<SusCakeFlavor, List<String>> RECIPE_INGREDIENTS = Map.of(
            SusCakeFlavor.BLOOD_ORANGE,
            List.of(EXPERIMENT_115, "dawnduskterminal:experiment_008"),
            SusCakeFlavor.CHEESE,
            List.of(EXPERIMENT_115, "minecraft:milk_bucket"),
            SusCakeFlavor.CHERRY_CHEESE,
            List.of(EXPERIMENT_115, "minecraft:milk_bucket", "minecraft:sweet_berries"),
            SusCakeFlavor.LAMINGTON,
            List.of(EXPERIMENT_115, "minecraft:cocoa_beans", "minecraft:bone_meal"),
            SusCakeFlavor.PAVLOVA,
            List.of(EXPERIMENT_115, "minecraft:egg"),
            SusCakeFlavor.PINE_APPLE,
            List.of(EXPERIMENT_115, "minecraft:cactus"));

    @GameTest(template = "ddt_empty")
    public static void everyFlavourFeedsItsOwnFoodValue(GameTestHelper helper) {
        Map<SusCakeFlavor, Block> blocks = new LinkedHashMap<>();
        SusCakes.CAKES.forEach((flavor, holder) -> blocks.put(flavor, holder.get()));
        Map<SusCakeFlavor, Item> items = new LinkedHashMap<>();
        SusCakes.SLICES.forEach((flavor, holder) -> items.put(flavor, holder.get()));

        helper.assertTrue(
                blocks.size() == SUS_CAKE_COUNT,
                "there must be " + SUS_CAKE_COUNT + " sus cakes, got " + blocks.keySet());
        helper.assertTrue(
                blocks.keySet().equals(items.keySet()),
                "blocks and items must use the same ids, got " + blocks.keySet() + " vs " + items.keySet());

        items.forEach((flavor, item) -> {
            String id = flavor.cakeId();
            helper.assertTrue(item instanceof BlockItem, id + " must be placeable, but it is not a BlockItem");
            helper.assertTrue(
                    ((BlockItem) item).getBlock() == blocks.get(flavor),
                    id + " must place " + id + ", got " + ((BlockItem) item).getBlock());

            FoodProperties food = new ItemStack(item).get(DataComponents.FOOD);
            helper.assertTrue(food != null, id + " must be edible, but it carries no food component");
            boolean eight = flavor == SusCakeFlavor.BLOOD_ORANGE || flavor == SusCakeFlavor.RED_VELVET;
            int nutrition = eight ? EIGHT_NUTRITION : NUTRITION;
            float saturation = eight ? 8.0F : 4.0F;
            helper.assertTrue(
                    food.nutrition() == nutrition,
                    id + " must feed " + nutrition + " hunger per slice, got " + food.nutrition());
            helper.assertTrue(
                    Math.abs(food.saturation() - saturation) < 1.0E-4F,
                    id + " must feed " + saturation + " saturation per slice, got " + food.saturation());
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void eachItemPlacesASingleSliceLikeExperiment115(GameTestHelper helper) {
        SusCakes.CAKES.forEach((flavor, block) -> {
            String id = flavor.cakeId();
            BlockState placed = block.get().defaultBlockState();
            // 摆一次只放一片
            helper.assertTrue(
                    placed.getValue(SusCakeBlock.SLICES) == 1,
                    "a placed " + id + " must be the single last slice, got slices="
                            + placed.getValue(SusCakeBlock.SLICES));
            helper.assertTrue(
                    SusCakeBlock.SLICES.getName().equals("slices"),
                    "the slices property must be named slices, got " + SusCakeBlock.SLICES.getName());
            helper.assertTrue(
                    SusCakeBlock.SLICES.getPossibleValues().size() == 8,
                    "slices must run 1..8, got " + SusCakeBlock.SLICES.getPossibleValues());
            // 没有 regenerate 那种第二个状态：这一版不需要撒红石粉
            helper.assertTrue(
                    placed.getProperties().size() == 1,
                    id + " must carry slices and nothing else, got " + placed.getProperties());
            helper.assertTrue(placed.isRandomlyTicking(), id + " must tick randomly, that is how it regrows");
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void cakeItemAddsExactlyOneSlice(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Player player = mockPlayerAt(helper, pos);
        BlockHitResult hit = hitOn(pos);
        Block lamingtonCake = SusCakes.CAKES.get(SusCakeFlavor.LAMINGTON).get();

        level.setBlockAndUpdate(pos, lamingtonCake.defaultBlockState().setValue(SusCakeBlock.SLICES, 5));
        ItemStack lamington =
                new ItemStack(SusCakes.SLICES.get(SusCakeFlavor.LAMINGTON).get());
        ItemInteractionResult added =
                level.getBlockState(pos).useItemOn(lamington, level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(
                added.consumesAction(),
                "right clicking a bitten sus_cake_lamington with another one must add a slice, got " + added);
        helper.assertTrue(
                level.getBlockState(pos).getValue(SusCakeBlock.SLICES) == 6,
                "one cake must add exactly one slice, slices should be 6, got "
                        + level.getBlockState(pos).getValue(SusCakeBlock.SLICES));
        helper.assertTrue(lamington.isEmpty(), "adding a slice must consume the item");

        // 别的口味补不上
        level.setBlockAndUpdate(pos, lamingtonCake.defaultBlockState().setValue(SusCakeBlock.SLICES, 5));
        ItemStack cheese =
                new ItemStack(SusCakes.SLICES.get(SusCakeFlavor.CHEESE).get());
        ItemInteractionResult refused =
                level.getBlockState(pos).useItemOn(cheese, level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertFalse(refused.consumesAction(), "another flavour must not refill this cake, got " + refused);
        helper.assertTrue(
                level.getBlockState(pos).getValue(SusCakeBlock.SLICES) == 5,
                "the refused flavour must leave the slices alone, got "
                        + level.getBlockState(pos).getValue(SusCakeBlock.SLICES));
        helper.assertTrue(cheese.getCount() == 1, "the refused cake must stay in hand");

        // 满的那块再点不给补
        level.setBlockAndUpdate(
                pos, lamingtonCake.defaultBlockState().setValue(SusCakeBlock.SLICES, SusCakeBlock.FULL_SLICES));
        ItemInteractionResult full = level.getBlockState(pos)
                .useItemOn(
                        new ItemStack(
                                SusCakes.SLICES.get(SusCakeFlavor.LAMINGTON).get()),
                        level,
                        player,
                        InteractionHand.MAIN_HAND,
                        hit);
        helper.assertTrue(full == ItemInteractionResult.FAIL, "a full cake must refuse another slice, got " + full);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void sneakingTakesOneSliceBackLikeExperiment115(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Player player = mockPlayerAt(helper, pos);
        player.setShiftKeyDown(true);
        BlockHitResult hit = hitOn(pos);
        Block pineappleCake = SusCakes.CAKES.get(SusCakeFlavor.PINE_APPLE).get();
        Item pineapple = SusCakes.SLICES.get(SusCakeFlavor.PINE_APPLE).get();

        // 吃到一半也能取，一次取回一片：5 -> 4
        level.setBlockAndUpdate(pos, pineappleCake.defaultBlockState().setValue(SusCakeBlock.SLICES, 5));
        ItemInteractionResult taken = level.getBlockState(pos)
                .useItemOn(new ItemStack(Items.STICK), level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(taken.consumesAction(), "sneak right clicking must take a slice back, got " + taken);
        helper.assertTrue(
                level.getBlockState(pos).getValue(SusCakeBlock.SLICES) == 4,
                "taking a slice must move slices from 5 to 4, got "
                        + level.getBlockState(pos).getValue(SusCakeBlock.SLICES));
        helper.assertTrue(
                player.getInventory().contains(new ItemStack(pineapple)),
                "taking a slice must hand back one cake item");

        // 只剩 1 片时整块取走
        level.setBlockAndUpdate(pos, pineappleCake.defaultBlockState());
        ItemInteractionResult last = level.getBlockState(pos)
                .useItemOn(new ItemStack(Items.STICK), level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(last.consumesAction(), "taking the last slice must report success, got " + last);
        helper.assertTrue(
                level.getBlockState(pos).isAir(),
                "taking the last slice must clear the block, got " + level.getBlockState(pos));
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void eatingASliceFeedsItsFoodValue(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockState full = SusCakes.CAKES
                .get(SusCakeFlavor.CHEESE)
                .get()
                .defaultBlockState()
                .setValue(SusCakeBlock.SLICES, SusCakeBlock.FULL_SLICES);
        level.setBlockAndUpdate(pos, full);

        Player eater = mockPlayerAt(helper, pos);
        eater.getFoodData().setFoodLevel(10);
        eater.getFoodData().setSaturation(0.0F);

        InteractionResult eaten = level.getBlockState(pos).useWithoutItem(level, eater, hitOn(pos));
        helper.assertTrue(eaten.consumesAction(), "an empty hand right click must eat a slice, got " + eaten);
        helper.assertTrue(
                level.getBlockState(pos).getValue(SusCakeBlock.SLICES) == 7,
                "one bite must move slices from 8 to 7, got "
                        + level.getBlockState(pos).getValue(SusCakeBlock.SLICES));
        helper.assertTrue(
                eater.getFoodData().getFoodLevel() == 10 + NUTRITION,
                "one slice must be " + NUTRITION + " nutrition, food level is "
                        + eater.getFoodData().getFoodLevel());
        helper.assertTrue(
                Math.abs(eater.getFoodData().getSaturationLevel() - 4.0F) < 1.0E-4F,
                "one slice must add 4.0 saturation, got " + eater.getFoodData().getSaturationLevel());

        // 血橙那一块是配方单独指定的 8 点饥饿、8 点饱和度
        level.setBlockAndUpdate(
                pos,
                SusCakes.CAKES
                        .get(SusCakeFlavor.BLOOD_ORANGE)
                        .get()
                        .defaultBlockState()
                        .setValue(SusCakeBlock.SLICES, SusCakeBlock.FULL_SLICES));
        eater.getFoodData().setFoodLevel(10);
        eater.getFoodData().setSaturation(0.0F);
        InteractionResult blood_orange = level.getBlockState(pos).useWithoutItem(level, eater, hitOn(pos));
        helper.assertTrue(
                blood_orange.consumesAction(),
                "an empty hand right click must eat a blood orange slice, got " + blood_orange);
        helper.assertTrue(
                eater.getFoodData().getFoodLevel() == 10 + EIGHT_NUTRITION,
                "a blood orange slice must be " + EIGHT_NUTRITION + " nutrition, food level is "
                        + eater.getFoodData().getFoodLevel());
        helper.assertTrue(
                Math.abs(eater.getFoodData().getSaturationLevel() - 8.0F) < 1.0E-4F,
                "a blood orange slice must add 8.0 saturation, got "
                        + eater.getFoodData().getSaturationLevel());

        // 最后一片吃完方块消失
        level.setBlockAndUpdate(pos, full.setValue(SusCakeBlock.SLICES, 1));
        eater.getFoodData().setFoodLevel(10);
        InteractionResult last = level.getBlockState(pos).useWithoutItem(level, eater, hitOn(pos));
        helper.assertTrue(last.consumesAction(), "eating the last slice must report success, got " + last);
        helper.assertTrue(
                level.getBlockState(pos).isAir(),
                "eating the last slice must clear the block, got " + level.getBlockState(pos));
        helper.succeed();
    }

    /**
     * 有配方那六种的无序配方都在：原料里都有暮色森林的试验物品 115，产出各自那一种蛋糕，一次一件
     *
     * <p>问的是 {@code RecipeManager}（数据包覆盖之后真正生效的那一版），不是「我们写了什么文件」
     */
    @GameTest(template = "ddt_empty")
    public static void everyCakeHasItsShapelessRecipe(GameTestHelper helper) {
        RecipeManager manager = helper.getLevel().getRecipeManager();
        RECIPE_INGREDIENTS.forEach((flavor, expected) -> {
            String id = flavor.cakeId();
            ResourceLocation recipeId = DawnDuskTerminal.id(id);
            RecipeHolder<?> holder = manager.byKey(recipeId).orElse(null);
            helper.assertTrue(
                    holder != null, "recipe " + recipeId + " must be loaded, it is the shapeless one of " + id);
            helper.assertTrue(
                    holder.value() instanceof ShapelessRecipe,
                    "recipe " + recipeId + " must be shapeless, got "
                            + holder.value().getType());

            ItemStack result = holder.value().getResultItem(helper.getLevel().registryAccess());
            helper.assertTrue(
                    result.is(SusCakes.SLICES.get(flavor).get()),
                    "recipe " + recipeId + " must produce " + id + ", got " + result);
            helper.assertTrue(
                    result.getCount() == 1, "recipe " + recipeId + " must produce one cake, got " + result.getCount());

            List<Ingredient> ingredients = holder.value().getIngredients();
            helper.assertTrue(
                    ingredients.size() == expected.size(),
                    "recipe " + recipeId + " must take " + expected.size() + " ingredients, got " + ingredients.size());
            for (String ingredientId : expected) {
                ItemStack stack = foreignItem(ingredientId);
                helper.assertTrue(!stack.isEmpty(), "ingredient id " + ingredientId + " must resolve to an item");
                helper.assertTrue(
                        ingredients.stream().anyMatch(ingredient -> ingredient.test(stack)),
                        "recipe " + recipeId + " must accept " + ingredientId);
            }
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void randomTicksRegrowWithoutRedstone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Block block = SusCakes.CAKES.get(SusCakeFlavor.PAVLOVA).get();

        level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(SusCakeBlock.SLICES, 3));
        level.getBlockState(pos).randomTick(level, pos, level.getRandom());
        helper.assertTrue(
                level.getBlockState(pos).getValue(SusCakeBlock.SLICES) == 4,
                "one random tick must put one slice back, slices should be 4, got "
                        + level.getBlockState(pos).getValue(SusCakeBlock.SLICES));

        // 满片时随机刻什么都不做
        level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(SusCakeBlock.SLICES, SusCakeBlock.FULL_SLICES));
        level.getBlockState(pos).randomTick(level, pos, level.getRandom());
        helper.assertTrue(
                level.getBlockState(pos).getValue(SusCakeBlock.SLICES) == SusCakeBlock.FULL_SLICES,
                "a full cake must stay full, got " + level.getBlockState(pos).getValue(SusCakeBlock.SLICES));
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void comparatorReadsRemainingSlicesAndNeverEmitsRedstone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockState full = SusCakes.CAKES
                .get(SusCakeFlavor.PINE_APPLE)
                .get()
                .defaultBlockState()
                .setValue(SusCakeBlock.SLICES, SusCakeBlock.FULL_SLICES);
        helper.assertTrue(full.hasAnalogOutputSignal(), "a sus cake must drive a comparator");
        helper.assertTrue(
                full.getAnalogOutputSignal(level, pos) == 8,
                "a full sus cake must read 8 on a comparator, got " + full.getAnalogOutputSignal(level, pos));
        helper.assertTrue(
                full.setValue(SusCakeBlock.SLICES, 1).getAnalogOutputSignal(level, pos) == 1,
                "the last slice must read 1 on a comparator, got "
                        + full.setValue(SusCakeBlock.SLICES, 1).getAnalogOutputSignal(level, pos));
        helper.assertFalse(full.isSignalSource(), "a sus cake must not emit redstone, there is no regenerate state");
        helper.succeed();
    }

    /**
     * 试验物品 107：整块的可疑的红丝绒蛋糕
     *
     * <p>方块与那件一片的 {@code sus_cake_red_velvet} 是同一块，差别只有两处：摆下来就是满的 8 片
     * （{@code slices=8}），且**不带食物组件**——方块物品只负责摆放。名字是「试验物品107」，
     * 不走方块那一条键：{@code BlockItem} 的默认名字取自方块，不换描述 ID 就会和那件一片的重名
     */
    @GameTest(template = "ddt_empty")
    public static void experiment107IsAWholeRedVelvetCake(GameTestHelper helper) {
        Item item = Experiment107.ITEM.get();
        Block redVelvet = SusCakes.CAKES.get(SusCakeFlavor.RED_VELVET).get();
        helper.assertTrue(
                item instanceof SusCakeItem,
                "dawnduskterminal:experiment_107 must be a " + SusCakeItem.class.getSimpleName() + ", got "
                        + item.getClass().getSimpleName());
        helper.assertTrue(
                ((BlockItem) item).getBlock() == redVelvet,
                "dawnduskterminal:experiment_107 must place " + SusCakeFlavor.RED_VELVET.cakeId() + ", got "
                        + ((BlockItem) item).getBlock());

        ItemStack stack = new ItemStack(item);
        helper.assertTrue(
                stack.getMaxStackSize() == 64,
                "dawnduskterminal:experiment_107 must stack to 64, got " + stack.getMaxStackSize());
        helper.assertTrue(
                stack.get(DataComponents.FOOD) == null,
                "a block item must not be edible in hand, got " + stack.get(DataComponents.FOOD));
        helper.assertTrue(
                item.getDescriptionId().equals("item.dawnduskterminal.experiment_107"),
                "the whole cake must be named through its own key, got " + item.getDescriptionId());
        helper.assertFalse(
                item.getDescriptionId().equals(redVelvet.getDescriptionId()),
                "the whole cake must not share the slice item's name, both resolve to " + redVelvet.getDescriptionId());
        // 一块方块两件物品：方块对外的物品必须仍是那件一片的，否则补片与取片都会换成整块那件
        helper.assertTrue(
                redVelvet.asItem()
                        == SusCakes.SLICES.get(SusCakeFlavor.RED_VELVET).get(),
                "the block's own item must stay the slice item, got "
                        + redVelvet.asItem().getDescriptionId()
                        + " (Item.BY_BLOCK is a put, a second BlockItem for the same block would win it)");

        for (String lang : new String[] {"en_us", "zh_cn"}) {
            JsonObject words = readJson(helper, "/assets/dawnduskterminal/lang/" + lang + ".json");
            helper.assertTrue(
                    words.has("item.dawnduskterminal.experiment_107"),
                    lang + " must name the whole cake, otherwise the tab shows a raw key");
        }
        helper.succeed();
    }

    /** 摆下来就是满的 8 片：不是一片那件的 {@code slices=1} */
    @GameTest(template = "ddt_empty")
    public static void experiment107PlacesAFullCake(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos ground = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos target = ground.above();
        level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(target, Blocks.AIR.defaultBlockState());

        Block redVelvet = SusCakes.CAKES.get(SusCakeFlavor.RED_VELVET).get();
        BlockState full = redVelvet.defaultBlockState().setValue(SusCakeBlock.SLICES, SusCakeBlock.FULL_SLICES);
        helper.assertTrue(
                level.getBlockState(ground).is(Blocks.STONE),
                "sanity: the ground " + ground + " must be stone, got " + level.getBlockState(ground));
        helper.assertTrue(
                level.getBlockState(target).canBeReplaced(),
                "sanity: " + target + " must be replaceable, got " + level.getBlockState(target));
        helper.assertTrue(
                full.canSurvive(level, target),
                "sanity: a full cake must be able to sit above " + level.getBlockState(ground) + ", not above "
                        + level.getBlockState(target.below()));

        Player placer = mockPlayerAt(helper, target);
        ItemStack stack = new ItemStack(Experiment107.ITEM.get());
        placer.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPlaceContext context = new BlockPlaceContext(
                placer,
                InteractionHand.MAIN_HAND,
                stack,
                new BlockHitResult(Vec3.atCenterOf(ground), Direction.UP, ground, false));
        InteractionResult placed = Experiment107.ITEM.get().place(context);

        helper.assertTrue(
                placed.consumesAction(),
                "placing the whole cake must succeed, got " + placed
                        + " (clicked " + ground + " = " + level.getBlockState(ground)
                        + ", target " + target + " = " + level.getBlockState(target) + ")");
        helper.assertTrue(
                level.getBlockState(target).is(redVelvet),
                "the whole cake must place " + SusCakeFlavor.RED_VELVET.cakeId() + ", got "
                        + level.getBlockState(target));
        helper.assertTrue(
                level.getBlockState(target).getValue(SusCakeBlock.SLICES) == SusCakeBlock.FULL_SLICES,
                "the whole cake must land as the full 8 slices, slices should be 8, got "
                        + level.getBlockState(target).getValue(SusCakeBlock.SLICES));
        helper.succeed();
    }

    private static Player mockPlayerAt(GameTestHelper helper, BlockPos pos) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        return player;
    }

    /** 按 ID 取一件物品，取不到给空栈（原料表里有别的模组的物品，代码里只用字符串引用） */
    private static ItemStack foreignItem(String id) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static BlockHitResult hitOn(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    }

    /** 从 mod 资源里读一份 JSON：路径以 {@code /} 开头，相对于 jar 根 */
    private static JsonObject readJson(GameTestHelper helper, String resource) {
        try (InputStream stream = SusCakeTests.class.getResourceAsStream(resource)) {
            helper.assertTrue(stream != null, resource + " must ship inside the mod resources");
            return JsonParser.parseString(new String(stream.readAllBytes(), StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (IOException problem) {
            throw new AssertionError("reading " + resource + " failed", problem);
        }
    }

    private SusCakeTests() {}
}
