package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.experiment.e114.Experiment114Block;
import com.dawnduskterminal.modules.experiment.e114.content.Experiment114;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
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
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * 试验物品 114 的规格
 *
 * <p>方块这一半要钉住的是「照抄 115」：补满与撒粉的交互、红石与比较器输出，都按 115 的数值断言；
 * 状态按剩余片数记（{@code slices} 1 到 8），与 115 的 {@code omnomnom} 相反。
 *
 * <p>与 115 的差别也各有断言：摆下来就是满的 8 片（115 默认剩 1 片）、补片一次补满、只有全满的收得走、
 * 吃一片给 4 点饥饿、2.4 点饱和度、没有随机刻（115 的随机刻用来给 {@code regenerate} 版补片，我们那版改成响一声）
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class Experiment114Tests {
    private static final int SLICE_NUTRITION = 4;
    private static final float SLICE_SATURATION = 0.3F;

    @GameTest(template = "ddt_empty")
    public static void itemEqualsEightExperiment115(GameTestHelper helper) {
        ItemStack stack = new ItemStack(Experiment114.ITEM.get());
        FoodProperties food = stack.get(DataComponents.FOOD);
        helper.assertTrue(food != null, "experiment_114 must be edible, but it carries no food component");
        helper.assertTrue(
                food.nutrition() == 8 * SLICE_NUTRITION,
                "experiment_114 must be worth 8 experiment_115, nutrition should be " + 8 * SLICE_NUTRITION + ", got "
                        + food.nutrition());
        helper.assertTrue(
                Math.abs(food.saturation() - 8 * SLICE_NUTRITION * SLICE_SATURATION * 2.0F) < 1.0E-4F,
                "experiment_114 saturation should be 8 slices worth " + (8 * SLICE_NUTRITION * SLICE_SATURATION * 2.0F)
                        + ", got " + food.saturation());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void itemPlacesTheCakeBlock(GameTestHelper helper) {
        Item item = Experiment114.ITEM.get();
        helper.assertTrue(item instanceof BlockItem, "experiment_114 must be placeable, but it is not a BlockItem");
        helper.assertTrue(
                ((BlockItem) item).getBlock() == Experiment114.BLOCK.get(),
                "experiment_114 must place dawnduskterminal:experiment_114, got " + ((BlockItem) item).getBlock());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void statesCopyExperiment115(GameTestHelper helper) {
        Block block = Experiment114.BLOCK.get();
        BlockState placed = block.defaultBlockState();
        helper.assertTrue(
                placed.getValue(Experiment114Block.SLICES) == 8,
                "a placed experiment_114 must be the full 8 slices, got slices="
                        + placed.getValue(Experiment114Block.SLICES));
        helper.assertFalse(
                placed.getValue(Experiment114Block.WAILING),
                "a placed experiment_114 must not be the regenerating variant");
        helper.assertTrue(
                Experiment114Block.SLICES.getPossibleValues().size() == 8,
                "slices must run 1..8, got " + Experiment114Block.SLICES.getPossibleValues());
        helper.assertTrue(
                Experiment114Block.SLICES.getName().equals("slices"),
                "the slices property must be named slices, got " + Experiment114Block.SLICES.getName());

        // 状态集只有 slices 与 wailing 两个：114 照 115 写，只是片数按剩余片数记
        {
            Set<String> ours = propertyNames(placed);
            Set<String> expected = Set.of("slices", "wailing");
            helper.assertTrue(
                    ours.equals(expected),
                    "experiment_114 must carry slices and wailing only, " + ours + " vs " + expected);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void redstoneTurnsTheFullBlockIntoTheSignalVariant(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Player player = mockPlayerAt(helper, pos);
        BlockHitResult hit = hitOn(pos);

        level.setBlockAndUpdate(pos, Experiment114.BLOCK.get().defaultBlockState());
        ItemStack dust = new ItemStack(Items.REDSTONE);
        ItemInteractionResult applied =
                level.getBlockState(pos).useItemOn(dust, level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(
                applied.consumesAction(),
                "sprinkling redstone on a full experiment_114 must be consumed, got " + applied);
        helper.assertTrue(
                level.getBlockState(pos).is(Experiment114.BLOCK.get()),
                "sprinkling redstone must stay on the same block, only the wailing state flips");
        helper.assertTrue(
                level.getBlockState(pos).getValue(Experiment114Block.WAILING),
                "sprinkling redstone must set wailing=true");
        helper.assertTrue(dust.isEmpty(), "sprinkling redstone must consume one dust, " + dust.getCount() + " left");

        // 已经撒过的那版再撒不重复生效
        ItemStack again = new ItemStack(Items.REDSTONE);
        ItemInteractionResult repeated =
                level.getBlockState(pos).useItemOn(again, level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertFalse(repeated.consumesAction(), "a regenerating experiment_114 must not take a second dust");

        // 吃到一半的撒不上粉
        level.setBlockAndUpdate(
                pos, Experiment114.BLOCK.get().defaultBlockState().setValue(Experiment114Block.SLICES, 5));
        ItemStack refused = new ItemStack(Items.REDSTONE);
        ItemInteractionResult notApplied =
                level.getBlockState(pos).useItemOn(refused, level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertFalse(notApplied.consumesAction(), "a bitten experiment_114 must not take redstone");
        helper.assertTrue(refused.getCount() == 1, "the refused dust must stay in hand");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void bittenBlockRefillsToFullInOneGo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Player player = mockPlayerAt(helper, pos);
        BlockHitResult hit = hitOn(pos);

        level.setBlockAndUpdate(
                pos, Experiment114.BLOCK.get().defaultBlockState().setValue(Experiment114Block.SLICES, 5));
        ItemStack cake = new ItemStack(Experiment114.ITEM.get());
        ItemInteractionResult refilled =
                level.getBlockState(pos).useItemOn(cake, level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(
                refilled.consumesAction(),
                "right clicking a bitten experiment_114 with another experiment_114 must refill it, got " + refilled);
        helper.assertTrue(
                level.getBlockState(pos).getValue(Experiment114Block.SLICES) == 8,
                "one experiment_114 must refill the whole block, slices should be 8, got "
                        + level.getBlockState(pos).getValue(Experiment114Block.SLICES));
        helper.assertTrue(cake.isEmpty(), "refilling must consume the item");

        // 满的那块补不了
        ItemStack full = new ItemStack(Experiment114.ITEM.get());
        ItemInteractionResult refused =
                level.getBlockState(pos).useItemOn(full, level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(
                refused == ItemInteractionResult.FAIL,
                "a full experiment_114 must refuse another slice, got " + refused);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void onlyAFullBlockCanBePickedUp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Player player = mockPlayerAt(helper, pos);
        player.setShiftKeyDown(true);
        BlockHitResult hit = hitOn(pos);

        // 吃到一半的收不走
        level.setBlockAndUpdate(
                pos, Experiment114.BLOCK.get().defaultBlockState().setValue(Experiment114Block.SLICES, 6));
        ItemInteractionResult bitten = level.getBlockState(pos)
                .useItemOn(new ItemStack(Items.STICK), level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertFalse(bitten.consumesAction(), "a bitten experiment_114 must not be picked up, got " + bitten);
        helper.assertTrue(
                level.getBlockState(pos).is(Experiment114.BLOCK.get()),
                "a bitten experiment_114 must stay in the world");

        // 全满的收得走，方块消失，物品进背包
        level.setBlockAndUpdate(pos, Experiment114.BLOCK.get().defaultBlockState());
        ItemInteractionResult picked = level.getBlockState(pos)
                .useItemOn(new ItemStack(Items.STICK), level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(picked.consumesAction(), "a full experiment_114 must be picked up, got " + picked);
        helper.assertTrue(
                level.getBlockState(pos).isAir(),
                "picking up a full experiment_114 must leave air behind, got " + level.getBlockState(pos));
        helper.assertTrue(
                player.getInventory().contains(new ItemStack(Experiment114.ITEM.get())),
                "picking up a full experiment_114 must hand back the item");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void onlyFullWailingBlockReturnsOneOrdinaryItemWithoutRedstone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Player player = mockPlayerAt(helper, pos);
        player.setShiftKeyDown(true);
        BlockHitResult hit = hitOn(pos);
        BlockState full = Experiment114.BLOCK.get().defaultBlockState().setValue(Experiment114Block.WAILING, true);
        BlockState bitten = full.setValue(Experiment114Block.SLICES, 7);
        level.setBlockAndUpdate(pos, bitten);
        ItemInteractionResult refused =
                bitten.useItemOn(ItemStack.EMPTY, level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertFalse(refused.consumesAction(), "a bitten wailing block must refuse pickup");
        helper.assertTrue(level.getBlockState(pos) == bitten, "a bitten wailing block must remain unchanged");
        helper.assertTrue(player.getInventory().isEmpty(), "a refused pickup must give nothing");

        level.setBlockAndUpdate(pos, full);
        ItemInteractionResult picked = full.useItemOn(ItemStack.EMPTY, level, player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(picked.consumesAction(), "a full wailing block must allow pickup");
        helper.assertTrue(level.getBlockState(pos).isAir(), "pickup must remove the wailing block");
        helper.assertTrue(player.getInventory().countItem(Experiment114.ITEM.get()) == 1, "pickup must return one 114");
        helper.assertTrue(player.getInventory().countItem(Items.REDSTONE) == 0, "pickup must not return redstone");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void eatingASliceFeedsOneExperiment115Slice(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(
                pos, Experiment114.BLOCK.get().defaultBlockState().setValue(Experiment114Block.SLICES, 5));
        Player eater = mockPlayerAt(helper, pos);
        eater.getFoodData().setFoodLevel(10);
        eater.getFoodData().setSaturation(0.0F);

        InteractionResult eaten = level.getBlockState(pos).useWithoutItem(level, eater, hitOn(pos));
        helper.assertTrue(eaten.consumesAction(), "an empty hand right click must eat a slice, got " + eaten);
        helper.assertTrue(
                level.getBlockState(pos).getValue(Experiment114Block.SLICES) == 4,
                "one bite must move slices from 5 to 4, got "
                        + level.getBlockState(pos).getValue(Experiment114Block.SLICES));
        helper.assertTrue(
                eater.getFoodData().getFoodLevel() == 10 + SLICE_NUTRITION,
                "one slice must be " + SLICE_NUTRITION + " nutrition, food level is "
                        + eater.getFoodData().getFoodLevel());
        helper.assertTrue(
                Math.abs(eater.getFoodData().getSaturationLevel() - SLICE_NUTRITION * SLICE_SATURATION * 2.0F)
                        < 1.0E-4F,
                "one slice must add " + (SLICE_NUTRITION * SLICE_SATURATION * 2.0F) + " saturation, got "
                        + eater.getFoodData().getSaturationLevel());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void regeneratingVariantKeepsTheRedstoneOutput(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockState plain = Experiment114.BLOCK.get().defaultBlockState();
        BlockState signal = plain.setValue(Experiment114Block.WAILING, true);

        // 115 的公式换算成剩余片数：比较器 slices + (wailing ? 7 : 0)，直连信号 15 - (8 - slices) * 2
        helper.assertTrue(plain.hasAnalogOutputSignal(), "experiment_114 must drive a comparator");
        helper.assertTrue(
                plain.getAnalogOutputSignal(level, pos) == 8,
                "a full plain experiment_114 must read 8 on a comparator, got "
                        + plain.getAnalogOutputSignal(level, pos));
        helper.assertTrue(
                signal.getAnalogOutputSignal(level, pos) == 15,
                "a full regenerating experiment_114 must read 15 on a comparator, got "
                        + signal.getAnalogOutputSignal(level, pos));
        helper.assertFalse(plain.isSignalSource(), "the plain variant must not emit redstone");
        helper.assertTrue(signal.isSignalSource(), "the regenerating variant must emit redstone");
        helper.assertTrue(
                signal.getSignal(level, pos, Direction.UP) == 15,
                "a full regenerating experiment_114 must emit 15, got " + signal.getSignal(level, pos, Direction.UP));
        BlockState lastSlice = signal.setValue(Experiment114Block.SLICES, 1);
        helper.assertTrue(
                lastSlice.getSignal(level, pos, Direction.UP) == 1,
                "the last slice must emit 1, got " + lastSlice.getSignal(level, pos, Direction.UP));

        // 再生换成响声：两版都不开随机刻
        helper.assertFalse(
                plain.isRandomlyTicking(),
                "experiment_114 must not tick randomly, 115's random tick only fed regeneration");
        helper.succeed();
    }

    private static Set<String> propertyNames(BlockState state) {
        return state.getProperties().stream().map(Property::getName).collect(Collectors.toSet());
    }

    private static Player mockPlayerAt(GameTestHelper helper, BlockPos pos) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        return player;
    }

    private static BlockHitResult hitOn(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    }

    private Experiment114Tests() {}
}
