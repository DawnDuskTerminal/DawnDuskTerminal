package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.experiment.content.Experiment017;
import com.dawnduskterminal.modules.experiment.e051.Experiment051Block;
import com.dawnduskterminal.modules.experiment.e051.Experiment051BlockEntity;
import com.dawnduskterminal.modules.experiment.e051.UncraftingPlan;
import com.dawnduskterminal.modules.experiment.e051.UncraftingResolver;
import com.dawnduskterminal.modules.experiment.e051.content.Experiment051;
import com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry;
import com.dawnduskterminal.modules.material.content.LeatherBlocks;
import com.dawnduskterminal.modules.material.content.Materials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFItems;

import java.util.List;

/**
 * 试验物品 051 的规格
 *
 * <p>钉住的是「与拆解台同一份产物」和那五条差别：
 *
 * <ol>
 *   <li>方块属性照抄 {@code twilightforest:uncrafting_table}（2.5 硬度、木头声音、FIRE 地图色、进斧头标签）
 *   <li>产物与拆解台同源：反查合成配方取第一条，3x3 的位置也照铺；没有反查配方就退成熔炼
 *   <li>不收经验：本方块压根没有扣等级的代码，这里只钉进度与产量
 *   <li>时间是熔炉配方的常规时间：拆解与反查 200 tick（原版烧一个东西的时间），熔炼回退取熔炼配方自己写的时间
 *   <li>产物堵了就停：出料格满 64 或者装不下同一种物品时不再推进度。不可堆叠的产物走的是同一条判定
 *       （堆叠上限 1），所以这条判死就等于「不可堆叠产物堵塞」也判死
 * </ol>
 *
 * <p>漏斗那三条（顶进原料、侧进燃料、底抽产物）直接问 {@code WorldlyContainer} 的接口，
 * 不用真摆三个漏斗
 *
 * <p>机器刻不靠等方块实体自然刻，直接调 {@link Experiment051BlockEntity#serverTick}，一百来 tick 的进度在
 * 一次测试里跑完，不依赖 GameTest 的等待时机
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class Experiment051Tests {
    @GameTest(template = "ddt_empty")
    public static void activeLeatherUncraftsIntoLeatherAndNugget(GameTestHelper helper) {
        var plan = UncraftingResolver.resolve(
                helper.getLevel(), new ItemStack(LeatherBlocks.CARMINITED_LEATHER_ITEM.get()));
        helper.assertTrue(
                plan.inputCount() == 1
                        && plan.products().get(0).is(LeatherBlocks.CARMINITE_GHAST_LEATHER_ITEM.get())
                        && plan.products().get(1).is(Materials.SCARLET_MOLYBDENUM_NUGGET.get()),
                "活性恶魂皮应当拆解为高塔恶魂皮与绯色钼粒。");
        helper.succeed();
    }

    private static final String SUBJECT = "dawnduskterminal:experiment_051";

    @GameTest(template = "ddt_empty")
    @SuppressWarnings("deprecation") // 爆炸抗性只有这个没带 Explosion 的取值入口，NeoForge 把它标了废弃
    public static void propertiesCopyUncraftingTable(GameTestHelper helper) {
        Block ours = Experiment051.BLOCK.get();
        helper.assertTrue(
                ours.defaultDestroyTime() == 2.5F,
                SUBJECT + " destroy time must be the uncrafting table's 2.5, got " + ours.defaultDestroyTime());
        helper.assertTrue(
                ours.getExplosionResistance() == 2.5F,
                SUBJECT + " explosion resistance must be 2.5, got " + ours.getExplosionResistance());
        helper.assertTrue(
                ours.defaultMapColor() == MapColor.FIRE,
                SUBJECT + " map color must be FIRE, got " + ours.defaultMapColor());
        helper.assertTrue(
                ours.defaultBlockState().getSoundType() == SoundType.WOOD,
                SUBJECT + " must sound like wood, got "
                        + ours.defaultBlockState().getSoundType());
        helper.assertTrue(
                ours.defaultBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE),
                SUBJECT + " must stay in #minecraft:mineable/axe, exactly like the uncrafting table");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void onlyActiveIsAState(GameTestHelper helper) {
        BlockState state = Experiment051.BLOCK.get().defaultBlockState();
        helper.assertFalse(state.getValue(Experiment051Block.ACTIVE), "a placed " + SUBJECT + " must start inactive");
        helper.assertTrue(
                Experiment051Block.ACTIVE.getName().equals("active"),
                "the lit property must be named active to match the _active textures, got "
                        + Experiment051Block.ACTIVE.getName());
        helper.assertTrue(
                state.getProperties().size() == 1,
                SUBJECT + " must carry exactly one state, got " + state.getProperties());
        // 光只跟着 active 走，13 级与原版熔炉一致
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        ServerLevel level = helper.getLevel();
        BlockState lit = state.setValue(Experiment051Block.ACTIVE, true);
        helper.assertTrue(
                state.getLightEmission(level, pos) == 0,
                "an inactive " + SUBJECT + " must not emit light, got " + state.getLightEmission(level, pos));
        helper.assertTrue(
                lit.getLightEmission(level, pos) == 13,
                "a burning " + SUBJECT + " must emit the furnace's 13 light levels, got "
                        + lit.getLightEmission(level, pos));
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void reversesShapedRecipesInPlace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UncraftingPlan plan = UncraftingResolver.resolve(level, new ItemStack(Items.CRAFTING_TABLE));
        helper.assertFalse(plan.isNone(), "a crafting table must have something to uncraft");
        helper.assertTrue(
                plan.inputCount() == 1, "one crafting table must be eaten per craft, got " + plan.inputCount());
        helper.assertTrue(
                plan.cookTime() == UncraftingPlan.DEFAULT_COOK_TIME,
                "uncrafting must take the usual furnace time (" + UncraftingPlan.DEFAULT_COOK_TIME + " ticks), got "
                        + plan.cookTime());
        // 工作台是 2x2 的四个木板，位置照拆解台铺在左上 2x2
        for (int slot : new int[] {0, 1, 3, 4}) {
            helper.assertTrue(
                    plan.products().get(slot).is(ItemTags.PLANKS),
                    "crafting table ingredient #" + slot + " must land on output slot " + slot + ", got "
                            + plan.products().get(slot));
        }
        for (int slot : new int[] {2, 5, 6, 7, 8}) {
            helper.assertTrue(
                    plan.products().get(slot).isEmpty(),
                    "output slot " + slot + " must stay empty for a 2x2 recipe, got "
                            + plan.products().get(slot));
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void fallsBackToSmelting(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UncraftingPlan plan = UncraftingResolver.resolve(level, new ItemStack(Items.RAW_IRON));
        helper.assertFalse(plan.isNone(), "raw iron has no crafting recipe, so it must fall back to smelting");
        helper.assertTrue(
                plan.products().get(0).is(Items.IRON_INGOT),
                "smelting raw iron must yield an iron ingot in the first output slot, got "
                        + plan.products().get(0));
        helper.assertTrue(
                plan.cookTime() == 200,
                "smelting must take that recipe's own 200 tick cooking time, got " + plan.cookTime());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void onlyEmptyShulkerBoxesCanBeUncrafted(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Experiment051BlockEntity machine = placeMachine(level, pos);
        ItemStack empty = new ItemStack(Items.SHULKER_BOX);
        machine.setItem(Experiment051BlockEntity.INPUT_SLOT, empty);
        runTicks(level, pos, machine, 1);

        ItemStack filled = empty.copy();
        filled.set(
                DataComponents.CONTAINER,
                ItemContainerContents.fromItems(List.of(ItemStack.EMPTY, new ItemStack(Items.DIAMOND, 2))));
        machine.setItem(Experiment051BlockEntity.INPUT_SLOT, filled.copy());
        machine.setItem(Experiment051BlockEntity.FUEL_SLOT, new ItemStack(Items.COAL));
        runTicks(level, pos, machine, UncraftingPlan.DEFAULT_COOK_TIME);
        helper.assertTrue(
                ItemStack.matches(machine.getItem(Experiment051BlockEntity.INPUT_SLOT), filled), "潜影盒及其内容物须保持不变");
        helper.assertFalse(machine.isLit(), "潜影盒内有物品时不得点燃燃料");
        helper.assertTrue(machine.getItem(Experiment051BlockEntity.FUEL_SLOT).is(Items.COAL), "燃料槽中的煤须保留");

        machine.setItem(Experiment051BlockEntity.INPUT_SLOT, empty);
        runTicks(level, pos, machine, UncraftingPlan.DEFAULT_COOK_TIME);
        helper.assertTrue(machine.getItem(Experiment051BlockEntity.INPUT_SLOT).isEmpty(), "空潜影盒应可拆解");
        helper.assertTrue(machine.countItem(Items.SHULKER_SHELL) == 2, "拆解空潜影盒应产出两个潜影壳");
        // 配方接受多种木箱，拆解台应选用其中的第一项。
        var recipe = level.getRecipeManager()
                .byKey(ResourceLocation.withDefaultNamespace("shulker_box"))
                .orElseThrow()
                .value();
        ItemStack chest = machine.getItem(Experiment051BlockEntity.OUTPUT_FIRST + 3);
        helper.assertTrue(
                ItemStack.matches(chest, recipe.getIngredients().get(1).getItems()[0]), "空潜影盒应拆出配方首选的木箱。");
        helper.assertTrue(machine.countItem(chest.getItem()) == 1, "拆解一个空潜影盒应仅产出一个木箱。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void onlyUnloadedCrossbowsCanBeUncrafted(GameTestHelper helper) {
        ItemStack loaded = new ItemStack(Items.CROSSBOW);
        loaded.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(new ItemStack(Items.FIREWORK_ROCKET)));
        assertOnlyEmptyCanBeUncrafted(helper, loaded);
    }

    @GameTest(template = "ddt_empty")
    public static void onlyUnoccupiedBeehivesCanBeUncrafted(GameTestHelper helper) {
        ItemStack hive = new ItemStack(Items.BEEHIVE);
        CompoundTag bee = new CompoundTag();
        bee.putString("id", "minecraft:bee");
        hive.set(DataComponents.BEES, List.of(new BeehiveBlockEntity.Occupant(CustomData.of(bee), 1, 600)));
        assertOnlyEmptyCanBeUncrafted(helper, hive);
    }

    @GameTest(template = "ddt_empty")
    public static void onlyEmptyBundlesCanBeUncrafted(GameTestHelper helper) {
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(new ItemStack(Items.DIAMOND))));
        assertOnlyEmptyCanBeUncrafted(helper, bundle);
    }

    private static void assertOnlyEmptyCanBeUncrafted(GameTestHelper helper, ItemStack filled) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Experiment051BlockEntity machine = placeMachine(level, pos);
        ItemStack empty = new ItemStack(filled.getItem());
        machine.setItem(Experiment051BlockEntity.INPUT_SLOT, empty);
        runTicks(level, pos, machine, 1);
        machine.removeItemNoUpdate(Experiment051BlockEntity.INPUT_SLOT);

        ItemStack remainder = HopperBlockEntity.addItem(null, machine, filled.copy(), Direction.UP);
        helper.assertTrue(remainder.isEmpty(), "顶部漏斗应能投入含有内容物的原料。");
        machine.setItem(Experiment051BlockEntity.FUEL_SLOT, new ItemStack(Items.COAL));
        runTicks(level, pos, machine, UncraftingPlan.DEFAULT_COOK_TIME);
        helper.assertTrue(
                ItemStack.matches(machine.getItem(Experiment051BlockEntity.INPUT_SLOT), filled), "原料及其内容物须保持不变。");
        helper.assertFalse(machine.isLit(), "原料含有内容物时不得点燃燃料。");
        helper.assertTrue(machine.getItem(Experiment051BlockEntity.FUEL_SLOT).is(Items.COAL), "燃料槽中的煤须保留。");
        for (int i = 0; i < Experiment051BlockEntity.OUTPUT_COUNT; i++) {
            helper.assertTrue(
                    machine.getItem(Experiment051BlockEntity.OUTPUT_FIRST + i).isEmpty(), "所有产物槽均须为空。");
        }

        machine.setItem(Experiment051BlockEntity.INPUT_SLOT, empty);
        runTicks(level, pos, machine, UncraftingPlan.DEFAULT_COOK_TIME);
        helper.assertTrue(machine.getItem(Experiment051BlockEntity.INPUT_SLOT).isEmpty(), "不含内容物的原料应可拆解。");
        helper.assertTrue(machine.getItem(Experiment051BlockEntity.FUEL_SLOT).isEmpty(), "拆解时应消耗煤。");
        helper.assertFalse(machine.isEmpty(), "拆解后应有产物。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void refillingPreservesProgressUntilInputChanges(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Experiment051BlockEntity machine = placeMachine(level, pos);
        machine.setItem(Experiment051BlockEntity.INPUT_SLOT, new ItemStack(Items.CRAFTING_TABLE));
        machine.setItem(Experiment051BlockEntity.FUEL_SLOT, new ItemStack(Items.COAL));
        runTicks(level, pos, machine, 10);
        machine.getItem(Experiment051BlockEntity.INPUT_SLOT).grow(1);
        runTicks(level, pos, machine, 1);
        helper.assertTrue(machine.dataAccess().get(Experiment051BlockEntity.DATA_COOK_PROGRESS) == 11, "补料须保留进度");
        machine.setItem(Experiment051BlockEntity.INPUT_SLOT, new ItemStack(Items.RAW_IRON));
        runTicks(level, pos, machine, 1);
        helper.assertTrue(machine.dataAccess().get(Experiment051BlockEntity.DATA_COOK_PROGRESS) == 1, "更换原料须重置进度");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void timerChangesMarkChunkUnsaved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Experiment051BlockEntity machine = placeMachine(level, pos);
        var chunk = level.getChunkAt(pos);
        var data = machine.dataAccess();
        try {
            runTicks(level, pos, machine, 1);
            chunk.setUnsaved(false);
            runTicks(level, pos, machine, 1);
            helper.assertTrue(!chunk.isUnsaved(), "空闲时不应将区块标记为待保存");

            machine.setItem(Experiment051BlockEntity.INPUT_SLOT, new ItemStack(Items.CRAFTING_TABLE));
            machine.setItem(Experiment051BlockEntity.FUEL_SLOT, new ItemStack(Items.COAL));
            runTicks(level, pos, machine, 10);
            chunk.setUnsaved(false);
            runTicks(level, pos, machine, 1);
            helper.assertTrue(data.get(Experiment051BlockEntity.DATA_COOK_PROGRESS) == 11, "加工进度应增加一刻");
            helper.assertTrue(chunk.isUnsaved(), "持续加工时应将区块标记为待保存");

            data.set(Experiment051BlockEntity.DATA_LIT_TIME, 1);
            runTicks(level, pos, machine, 1);
            chunk.setUnsaved(false);
            runTicks(level, pos, machine, 1);
            helper.assertTrue(data.get(Experiment051BlockEntity.DATA_COOK_PROGRESS) == 7, "冷却两刻后进度应减少四刻");
            helper.assertTrue(chunk.isUnsaved(), "持续冷却时应将区块标记为待保存");

            machine.setItem(Experiment051BlockEntity.FUEL_SLOT, new ItemStack(Items.COAL));
            runTicks(level, pos, machine, 1);
            machine.setItem(Experiment051BlockEntity.INPUT_SLOT, ItemStack.EMPTY);
            runTicks(level, pos, machine, 1);
            int remaining = data.get(Experiment051BlockEntity.DATA_LIT_TIME);
            chunk.setUnsaved(false);
            runTicks(level, pos, machine, 1);
            helper.assertTrue(data.get(Experiment051BlockEntity.DATA_LIT_TIME) == remaining - 1, "余火时间应减少一刻");
            helper.assertTrue(chunk.isUnsaved(), "仅有余火时应将区块标记为待保存");
        } finally {
            chunk.setUnsaved(true);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void reloadResumesOnlyMatchingPlans(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Experiment051BlockEntity machine = placeMachine(level, pos);
        machine.setItem(Experiment051BlockEntity.INPUT_SLOT, new ItemStack(Items.CRAFTING_TABLE));
        machine.setItem(Experiment051BlockEntity.FUEL_SLOT, new ItemStack(Items.COAL));
        runTicks(level, pos, machine, 10);
        CompoundTag saved = machine.saveWithoutMetadata(level.registryAccess());
        machine.loadWithComponents(saved, level.registryAccess());
        runTicks(level, pos, machine, 1);
        helper.assertTrue(machine.dataAccess().get(Experiment051BlockEntity.DATA_COOK_PROGRESS) == 11, "配方一致时须恢复进度");

        saved.getCompound("CookPlan").putInt("InputCount", 2);
        machine.loadWithComponents(saved, level.registryAccess());
        runTicks(level, pos, machine, 1);
        helper.assertTrue(machine.dataAccess().get(Experiment051BlockEntity.DATA_COOK_PROGRESS) == 1, "用量变化时须重置进度");

        saved.remove("CookPlan");
        machine.loadWithComponents(saved, level.registryAccess());
        runTicks(level, pos, machine, 1);
        helper.assertTrue(machine.dataAccess().get(Experiment051BlockEntity.DATA_COOK_PROGRESS) == 1, "旧档缺少配方时须重置进度");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void fuelDrivesTheCraftAndFillsTheGrid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Experiment051BlockEntity machine = placeMachine(level, pos);
        machine.setItem(Experiment051BlockEntity.INPUT_SLOT, new ItemStack(Items.CRAFTING_TABLE, 2));
        machine.setItem(Experiment051BlockEntity.FUEL_SLOT, new ItemStack(Items.COAL));

        runTicks(level, pos, machine, UncraftingPlan.DEFAULT_COOK_TIME + 5);

        helper.assertTrue(
                machine.getItem(Experiment051BlockEntity.INPUT_SLOT).getCount() == 1,
                "one craft must eat one crafting table, 2 -> 1, got "
                        + machine.getItem(Experiment051BlockEntity.INPUT_SLOT).getCount());
        helper.assertTrue(
                machine.getItem(Experiment051BlockEntity.OUTPUT_FIRST).is(ItemTags.PLANKS),
                "the four planks must land in the output grid, got "
                        + machine.getItem(Experiment051BlockEntity.OUTPUT_FIRST));
        helper.assertTrue(
                machine.isLit(),
                "coal burns for 1600 ticks, the machine must still be lit after " + UncraftingPlan.DEFAULT_COOK_TIME);
        helper.assertTrue(
                level.getBlockState(pos).getValue(Experiment051Block.ACTIVE),
                "a burning " + SUBJECT + " must switch to the active model");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void containerFuelKeepsRemainingFuel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Experiment051BlockEntity machine = placeMachine(level, pos);
        machine.setItem(Experiment051BlockEntity.INPUT_SLOT, new ItemStack(Items.CRAFTING_TABLE));
        machine.setItem(Experiment051BlockEntity.FUEL_SLOT, new ItemStack(Items.LAVA_BUCKET));
        // setItem 会按最大堆叠数裁切 测试需要直接构造堆叠超过上限的容器燃料
        machine.getItem(Experiment051BlockEntity.FUEL_SLOT).setCount(2);

        runTicks(level, pos, machine, 1);

        helper.assertTrue(
                machine.getItem(Experiment051BlockEntity.FUEL_SLOT).is(Items.LAVA_BUCKET)
                        && machine.getItem(Experiment051BlockEntity.FUEL_SLOT).getCount() == 1,
                "stacked container fuel must only consume one bucket and keep the rest, got "
                        + machine.getItem(Experiment051BlockEntity.FUEL_SLOT));
        helper.assertTrue(machine.isLit(), "the consumed bucket must still light the machine");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void fullOutputSlotStopsTheMachine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Experiment051BlockEntity machine = placeMachine(level, pos);
        machine.setItem(Experiment051BlockEntity.INPUT_SLOT, new ItemStack(Items.CRAFTING_TABLE));
        machine.setItem(Experiment051BlockEntity.FUEL_SLOT, new ItemStack(Items.COAL));
        // 第一格已经堆满木板，再一次拆就超 64
        ItemStack full = new ItemStack(Items.OAK_PLANKS, 64);
        machine.setItem(Experiment051BlockEntity.OUTPUT_FIRST, full);

        runTicks(level, pos, machine, UncraftingPlan.DEFAULT_COOK_TIME * 2);

        helper.assertTrue(
                machine.getItem(Experiment051BlockEntity.INPUT_SLOT).getCount() == 1,
                "a blocked machine must not eat the input, got "
                        + machine.getItem(Experiment051BlockEntity.INPUT_SLOT).getCount());
        helper.assertFalse(machine.isLit(), "a blocked machine must not spend fuel either");
        helper.assertFalse(
                level.getBlockState(pos).getValue(Experiment051Block.ACTIVE), "a blocked machine must stay inactive");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void comparatorReadsTheContainerFill(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Experiment051BlockEntity machine = placeMachine(level, pos);
        BlockState state = level.getBlockState(pos);

        helper.assertTrue(
                state.getAnalogOutputSignal(level, pos) == 0,
                "an empty " + SUBJECT + " must read 0 on a comparator, got " + state.getAnalogOutputSignal(level, pos));
        machine.setItem(Experiment051BlockEntity.INPUT_SLOT, new ItemStack(Items.CRAFTING_TABLE, 64));
        helper.assertTrue(
                state.getAnalogOutputSignal(level, pos) > 0,
                "a full input slot must drive the comparator, got " + state.getAnalogOutputSignal(level, pos));
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void hopperFacesSplitInputFuelAndOutput(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Experiment051BlockEntity machine = placeMachine(level, pos);

        helper.assertTrue(
                machine.getSlotsForFace(Direction.UP).length == 1
                        && machine.getSlotsForFace(Direction.UP)[0] == Experiment051BlockEntity.INPUT_SLOT,
                "the top face must only feed the input slot");
        helper.assertTrue(
                machine.getSlotsForFace(Direction.NORTH).length == 1
                        && machine.getSlotsForFace(Direction.NORTH)[0] == Experiment051BlockEntity.FUEL_SLOT,
                "the side faces must only feed the fuel slot");
        helper.assertTrue(
                machine.getSlotsForFace(Direction.DOWN).length == Experiment051BlockEntity.OUTPUT_COUNT,
                "the bottom face must expose all nine output slots");

        helper.assertTrue(
                machine.canPlaceItemThroughFace(
                        Experiment051BlockEntity.INPUT_SLOT, new ItemStack(Items.CRAFTING_TABLE), Direction.UP),
                "crafting tables must go in through the top");
        helper.assertFalse(
                machine.canPlaceItemThroughFace(
                        Experiment051BlockEntity.INPUT_SLOT, new ItemStack(Items.CRAFTING_TABLE), Direction.NORTH),
                "crafting tables must not go in through the side");
        helper.assertTrue(
                machine.canPlaceItemThroughFace(
                        Experiment051BlockEntity.FUEL_SLOT, new ItemStack(Items.COAL), Direction.NORTH),
                "coal must go in through the side");
        helper.assertFalse(
                machine.canPlaceItemThroughFace(
                        Experiment051BlockEntity.FUEL_SLOT, new ItemStack(Items.STONE), Direction.NORTH),
                "stone is not fuel, the fuel slot must refuse it");
        helper.assertFalse(
                machine.canPlaceItemThroughFace(
                        Experiment051BlockEntity.OUTPUT_FIRST, new ItemStack(Items.STONE), Direction.DOWN),
                "output slots must never take items in");
        helper.assertTrue(
                machine.canTakeItemThroughFace(
                        Experiment051BlockEntity.OUTPUT_FIRST, new ItemStack(Items.OAK_PLANKS), Direction.DOWN),
                "output slots must be pullable from the bottom");
        helper.succeed();
    }

    /**
     * 试验物品 017 只能拆、不能合：拆一次吃 1 个，吐四个钢叶加一片黑树树叶
     *
     * <p>产物位置照拆解台的 3x3：右上、中左、中中、下中四个钢叶（{@code twilightforest:steeleaf_ingot}），
     * 左下那片是黑树树叶（{@code twilightforest:dark_leaves}），其余四格空着
     *
     * <p>数据在 {@code data/dawnduskterminal/recipe/experiment_017_uncrafting.json}，类型是暮色森林的
     * {@code twilightforest:uncrafting}（本模组的拆解台与它共用同一份配方表）。同时钉住「不可合成」：
     * 哪天有人给它补了合成配方，反查那段就会抢在拆解配方前面，这条断言先红
     */
    @GameTest(template = "ddt_empty")
    public static void experiment017UncraftsIntoTwilightMaterials(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean craftable = level.getRecipeManager().getRecipes().stream()
                .anyMatch(holder ->
                        holder.value().getResultItem(level.registryAccess()).is(Experiment017.ITEM.get()));
        helper.assertFalse(craftable, "experiment_017 must stay uncraftable, but some crafting recipe now yields it");

        UncraftingPlan plan = UncraftingResolver.resolve(level, new ItemStack(Experiment017.ITEM.get()));
        helper.assertFalse(plan.isNone(), "experiment_017 must uncraft into its twilight materials");
        helper.assertTrue(
                plan.inputCount() == 1, "one experiment_017 must be eaten per uncraft, got " + plan.inputCount());

        ItemStack steelLeaf = new ItemStack(TFItems.STEELEAF_INGOT.get());
        ItemStack darkLeaves = new ItemStack(TFBlocks.DARK_LEAVES.get().asItem());
        for (int slot : new int[] {2, 3, 4, 7}) {
            helper.assertTrue(
                    plan.products().get(slot).is(steelLeaf.getItem()),
                    "output slot " + slot + " must be a steeleaf ingot, got "
                            + plan.products().get(slot));
        }
        helper.assertTrue(
                plan.products().get(6).is(darkLeaves.getItem()),
                "output slot 6 must be dark leaves, got " + plan.products().get(6));
        for (int slot : new int[] {0, 1, 5, 8}) {
            helper.assertTrue(
                    plan.products().get(slot).isEmpty(),
                    "output slot " + slot + " must stay empty, got "
                            + plan.products().get(slot));
        }
        helper.succeed();
    }

    /**
     * 试验物品 018 只能拆、不能合：拆一次吃 1 个，吐一颗砷铅铁锭加一块黏土块
     *
     * <p>数据在 {@code data/dawnduskterminal/recipe/experiment_018_uncrafting.json}，
     * 是有形的两格排布（{@code "AB"}），所以产物落在 3x3 第一行的前两格。
     * 与 017 那条一样顺带钉住「不可合成」：哪天给它补了合成配方，反查那段会抢在拆解配方前面
     */
    @GameTest(template = "ddt_empty")
    public static void experiment018UncraftsIntoIngotAndClay(GameTestHelper helper) {
        assertUncraftsIntoIngotAndClay(
                helper, ExperimentRegistry.textured().get(18).get(), Materials.CARMINITE_INGOT.get());
    }

    /**
     * 试验物品 035 同样只能拆、不能合：拆一次吃 1 个，吐一颗绯色钼锭加一块黏土块
     *
     * <p>数据在 {@code data/dawnduskterminal/recipe/experiment_035_uncrafting.json}，
     * 排布与 018 那条一样是两格
     */
    @GameTest(template = "ddt_empty")
    public static void experiment035UncraftsIntoIngotAndClay(GameTestHelper helper) {
        assertUncraftsIntoIngotAndClay(
                helper, ExperimentRegistry.textured().get(35).get(), Materials.SCARLET_MOLYBDENUM_INGOT.get());
    }

    /** 拆一次：第一格那颗锭、第二格黏土块，其余七格空着 */
    private static void assertUncraftsIntoIngotAndClay(GameTestHelper helper, Item input, Item ingot) {
        ServerLevel level = helper.getLevel();
        boolean craftable = level.getRecipeManager().getRecipes().stream()
                .anyMatch(holder ->
                        holder.value().getResultItem(level.registryAccess()).is(input));
        helper.assertFalse(
                craftable, input.getDescriptionId() + " must stay uncraftable, but some crafting recipe now yields it");

        UncraftingPlan plan = UncraftingResolver.resolve(level, new ItemStack(input));
        helper.assertFalse(plan.isNone(), input.getDescriptionId() + " must uncraft into an ingot plus clay");
        helper.assertTrue(
                plan.inputCount() == 1,
                "one " + input.getDescriptionId() + " must be eaten per uncraft, got " + plan.inputCount());
        helper.assertTrue(
                plan.products().get(0).is(ingot),
                "output slot 0 must be " + ingot.getDescriptionId() + ", got "
                        + plan.products().get(0));
        helper.assertTrue(
                plan.products().get(1).is(Items.CLAY),
                "output slot 1 must be minecraft:clay, got " + plan.products().get(1));
        for (int slot : new int[] {2, 3, 4, 5, 6, 7, 8}) {
            helper.assertTrue(
                    plan.products().get(slot).isEmpty(),
                    "output slot " + slot + " must stay empty, got "
                            + plan.products().get(slot));
        }
        helper.succeed();
    }

    /** 别的模组的物品，只用字符串 ID 取；取不到就是空栈，让断言自己把这件事报出来 */
    private static ItemStack foreign(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    private static Experiment051BlockEntity placeMachine(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, Experiment051.BLOCK.get().defaultBlockState());
        Experiment051BlockEntity machine = (Experiment051BlockEntity) level.getBlockEntity(pos);
        // 假玩家与结构里的方块实体不一定已经挂上 level，这里显式补一次，机器刻才有配方表可读
        machine.setLevel(level);
        return machine;
    }

    private static void runTicks(ServerLevel level, BlockPos pos, Experiment051BlockEntity machine, int ticks) {
        for (int i = 0; i < ticks; i++) {
            Experiment051BlockEntity.serverTick(level, pos, level.getBlockState(pos), machine);
        }
    }

    private Experiment051Tests() {}
}
