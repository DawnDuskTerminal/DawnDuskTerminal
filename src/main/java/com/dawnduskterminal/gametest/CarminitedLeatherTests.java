package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.material.content.CarminitedLeather;
import com.dawnduskterminal.modules.material.content.LeatherBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class CarminitedLeatherTests {
    private static final BlockPos CENTER = new BlockPos(5, 2, 5);

    @GameTest(template = "ddt_empty")
    public static void furnitureRecipesAcceptMixedPlanks(GameTestHelper helper) {
        var leather = LeatherBlocks.CARMINITED_LEATHER_ITEM.get();
        var oak = Items.OAK_PLANKS;
        var birch = Items.BIRCH_PLANKS;
        var empty = Items.AIR;
        checkRecipe(
                helper, CarminitedLeather.BED.get(), 1, 3, leather, leather, leather, oak, birch, Items.WARPED_PLANKS);
        checkRecipe(
                helper,
                CarminitedLeather.TABLE.get(),
                1,
                3,
                leather,
                leather,
                leather,
                empty,
                oak,
                empty,
                empty,
                birch,
                empty);
        checkRecipe(helper, CarminitedLeather.DOOR.get(), 3, 2, leather, leather, leather, leather, leather, leather);
        checkRecipe(helper, CarminitedLeather.WALL.get(), 6, 3, leather, leather, leather, leather, leather, leather);
        checkRecipe(helper, CarminitedLeather.TRAPDOOR.get(), 2, 2, leather, leather, leather, leather);
        helper.succeed();
    }

    private static void checkRecipe(
            GameTestHelper helper, Block output, int count, int width, ItemLike... ingredients) {
        ServerLevel level = helper.getLevel();
        CraftingInput input = CraftingInput.of(
                width,
                ingredients.length / width,
                Arrays.stream(ingredients).map(ItemStack::new).toList());
        var matches = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
        helper.assertTrue(matches.size() == 1, "配方应当唯一匹配 " + output + "，实际命中 " + matches);
        ItemStack result = matches.getFirst().value().assemble(input, level.registryAccess());
        helper.assertTrue(result.is(output.asItem()) && result.getCount() == count, "合成产物或数量错误，实际为 " + result);
    }

    @GameTest(template = "ddt_empty")
    public static void bedHasOneHomeAndOneDrop(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = helper.absolutePos(CENTER);
        place(helper, foot, CarminitedLeather.BED.get());
        BlockState footState = level.getBlockState(foot);
        BlockPos head = foot.relative(footState.getValue(BedBlock.FACING));
        BlockState headState = level.getBlockState(head);
        helper.assertTrue(
                footState.is(BlockTags.BEDS) && footState.getValue(BedBlock.PART) == BedPart.FOOT, "落点必须是床尾。");
        helper.assertTrue(
                headState.is(CarminitedLeather.BED.get()) && headState.getValue(BedBlock.PART) == BedPart.HEAD,
                "床头必须随床尾放置。");
        helper.assertTrue(
                PoiTypes.forState(headState)
                                .filter(type -> type.is(PoiTypes.HOME))
                                .isPresent()
                        && !PoiTypes.hasPoi(footState),
                "每张床只能由床头提供一个住所。");
        helper.assertTrue(
                headState.getRenderShape() == RenderShape.MODEL && level.getBlockEntity(head) == null, "床头应使用静态模型。");
        checkDoubleDrop(helper, head, foot, CarminitedLeather.BED.get());
        level.destroyBlock(foot, false);
        helper.assertTrue(level.isEmptyBlock(head), "拆除床尾时必须一并移除床头。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void leatherDoorsOpenByHandAndRedstone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos lower = helper.absolutePos(CENTER);
        place(helper, lower, CarminitedLeather.DOOR.get());
        checkDoubleDrop(helper, lower, lower.above(), CarminitedLeather.DOOR.get());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        level.getBlockState(lower).useWithoutItem(level, player, hit(lower));
        helper.assertTrue(
                level.getBlockState(lower).getValue(DoorBlock.OPEN)
                        && level.getBlockState(lower.above()).getValue(DoorBlock.OPEN),
                "用手打开门时上下两段必须同步。");
        BlockPos trap = lower.east(2);
        place(helper, trap, CarminitedLeather.TRAPDOOR.get());
        level.setBlockAndUpdate(lower.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        helper.assertTrue(level.getBlockState(trap).getValue(TrapDoorBlock.OPEN), "活板门通电后应当竖起。");
        level.removeBlock(lower.east(), false);
        helper.assertFalse(
                level.getBlockState(trap).getValue(TrapDoorBlock.OPEN)
                        || level.getBlockState(lower).getValue(DoorBlock.OPEN),
                "断电后门和活板门均应关闭。");
        level.getBlockState(trap).useWithoutItem(level, player, hit(trap));
        helper.assertTrue(level.getBlockState(trap).getValue(TrapDoorBlock.OPEN), "活板门应当允许手动打开。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void tableAndWallHaveMatchingShapes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(CENTER);
        BlockState table = CarminitedLeather.TABLE.get().defaultBlockState();
        level.setBlockAndUpdate(pos, table);
        var shape = table.getCollisionShape(level, pos).toAabbs();
        helper.assertTrue(table.isFaceSturdy(level, pos, Direction.UP), "台面应当支撑上方的方块。");
        helper.assertTrue(
                shape.stream().anyMatch(box -> box.contains(0.5, 0.5, 0.5))
                        && shape.stream().noneMatch(box -> box.contains(0.1, 0.5, 0.1)),
                "台面下应当只有中央支柱。");
        level.setBlockAndUpdate(pos, CarminitedLeather.WALL.get().defaultBlockState());
        level.setBlockAndUpdate(pos.east(), Blocks.COBBLESTONE_WALL.defaultBlockState());
        helper.assertTrue(
                level.getBlockState(pos).is(BlockTags.WALLS)
                        && level.getBlockState(pos).getValue(WallBlock.EAST_WALL) == WallSide.LOW,
                "活性恶魂皮墙应当连接相邻的原版墙。");
        helper.succeed();
    }

    private static void place(GameTestHelper helper, BlockPos pos, Block block) {
        ServerLevel level = helper.getLevel();
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        ItemStack stack = new ItemStack(block);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        var context = new UseOnContext(level, player, InteractionHand.MAIN_HAND, stack, hit(pos.below()));
        helper.assertTrue(
                stack.getItem().useOn(context).consumesAction()
                        && level.getBlockState(pos).is(block),
                "无法放置 " + block);
    }

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
    }

    private static void checkDoubleDrop(GameTestHelper helper, BlockPos source, BlockPos other, Block block) {
        ServerLevel level = helper.getLevel();
        var drops = Block.getDrops(level.getBlockState(source), level, source, null);
        helper.assertTrue(
                drops.size() == 1
                        && drops.getFirst().is(block.asItem())
                        && drops.getFirst().getCount() == 1
                        && level.getBlockState(other).is(block)
                        && Block.getDrops(level.getBlockState(other), level, other, null)
                                .isEmpty(),
                "双格家具只能掉落一件对应的物品。");
    }

    private CarminitedLeatherTests() {}
}
