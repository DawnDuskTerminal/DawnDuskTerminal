package com.dawnduskterminal.gametest;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;

import com.dawnduskterminal.modules.experiment.e028.content.Experiment028;
import com.dawnduskterminal.modules.fluid.block.entity.CanocanBlockEntity;
import com.dawnduskterminal.modules.fluid.content.Canocan;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class CanocanStorageTests {
    private static final BlockPos TARGET = new BlockPos(4, 3, 4);

    @GameTest(template = "ddt_empty")
    public static void cansRetainContentsWhenMinedByHand(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(TARGET);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (var item : List.of(
                Canocan.ITEM.get(),
                Canocan.PORTAL_BUCKET.get(),
                Canocan.SCORCHING_BUCKET.get(),
                Experiment028.ITEM.get())) {
            place(helper, player, new ItemStack(item));
            var state = level.getBlockState(pos);
            int expected = item == Canocan.ITEM.get() ? 0 : item == Experiment028.ITEM.get() ? Experiment028.LIGHT : 15;
            helper.assertTrue(
                    state.getLightEmission(level, pos) == expected, "Incorrect light after placement: " + item);
            helper.assertTrue(
                    (handler(helper, Direction.UP) == null) == (item == Experiment028.ITEM.get()),
                    "028 must be sealed");
            helper.assertTrue(mine(helper).is(item), "Unexpected empty-hand drop: " + item);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void partialFluidSurvivesSaveAndPlacement(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(TARGET);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        place(helper, player, new ItemStack(Canocan.ITEM.get()));
        var tank = handler(helper, Direction.UP);
        for (Direction face : Direction.values()) {
            helper.assertTrue(
                    handler(helper, face) == tank && tank.getTankCapacity(0) == 1000, "Disconnected side " + face);
        }
        var source = new FluidStack(Fluids.LAVA, 1500);
        source.set(DataComponents.CUSTOM_NAME, Component.literal("sample"));
        helper.assertTrue(
                tank.fill(source, SIMULATE) == 1000 && tank.getFluidInTank(0).isEmpty(), "Simulation mutated storage");
        helper.assertTrue(tank.fill(source, EXECUTE) == 1000, "Capacity exceeded");
        tank.drain(625, EXECUTE);
        helper.assertTrue(tank.fill(new FluidStack(Fluids.WATER, 500), EXECUTE) == 0, "Mixed fluids");
        helper.assertTrue(tank.fill(new FluidStack(Fluids.LAVA, 500), EXECUTE) == 0, "Lost components");
        var can = (CanocanBlockEntity) level.getBlockEntity(pos);
        var copy = new CanocanBlockEntity(pos, can.getBlockState());
        copy.loadWithComponents(can.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        FluidStack expected = source.copyWithAmount(375);
        helper.assertTrue(FluidStack.matches(copy.tank().getFluidInTank(0), expected), "Save lost contents");
        var drop = mine(helper);
        helper.assertTrue(drop.is(Canocan.FILLED.get()), "Partial tank must not be a recipe ingredient");
        var registries = level.registryAccess();
        var loaded = ItemStack.parse(registries, drop.save(registries)).orElseThrow();
        helper.assertTrue(
                loaded.is(Canocan.FILLED.get()) && loaded.getCount() == 1, "Expected one filled can after reload");
        place(helper, player, loaded);
        helper.assertTrue(
                FluidStack.matches(handler(helper, Direction.DOWN).drain(1000, EXECUTE), expected),
                "Drop lost contents");
        var state = level.getBlockState(pos);
        helper.assertTrue(state.getLightEmission(level, pos) == 0, "Drained can still emits light");
        copy.handleUpdateTag(
                ((CanocanBlockEntity) level.getBlockEntity(pos)).getUpdateTag(level.registryAccess()),
                level.registryAccess());
        helper.assertTrue(copy.tank().getFluidInTank(0).isEmpty(), "Empty sync retained fluid");
        helper.assertTrue(mine(helper).is(Canocan.ITEM.get()), "Drained can must be empty");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void bucketsAndCansTransferFluid(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        place(helper, player, new ItemStack(Canocan.ITEM.get()));
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        interact(helper, player);
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "Water bucket was not emptied");
        interact(helper, player);
        helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "Water was not retrieved");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Canocan.PORTAL_BUCKET.get()));
        interact(helper, player);
        helper.assertTrue(player.getMainHandItem().is(Canocan.ITEM.get()), "Special fluid must return a can");
        helper.assertTrue(
                handler(helper, Direction.NORTH).getFluidInTank(0).is(UnstableLiquid.SOURCE.get()), "Wrong fluid");
        interact(helper, player);
        helper.assertTrue(
                player.getMainHandItem().is(Canocan.PORTAL_BUCKET.get()), "Full can must retain its original item ID");
        helper.succeed();
    }

    private static IFluidHandler handler(GameTestHelper helper, Direction side) {
        return helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(TARGET), side);
    }

    private static void interact(GameTestHelper helper, Player player) {
        var pos = helper.absolutePos(TARGET);
        var level = helper.getLevel();
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        helper.assertTrue(
                level.getBlockState(pos)
                        .useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit)
                        .consumesAction(),
                "Container interaction failed");
    }

    private static void place(GameTestHelper helper, Player player, ItemStack stack) {
        var support = helper.absolutePos(TARGET).below();
        helper.getLevel().setBlockAndUpdate(support, Blocks.STONE.defaultBlockState());
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(Vec3.atCenterOf(support), Direction.UP, support, false);
        helper.assertTrue(
                stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit))
                                .consumesAction()
                        && player.getMainHandItem().isEmpty(),
                "Placement should consume one can");
    }

    private static ItemStack mine(GameTestHelper helper) {
        var pos = helper.absolutePos(TARGET);
        var level = helper.getLevel();
        var state = level.getBlockState(pos);
        helper.assertTrue(!state.requiresCorrectToolForDrops(), "Can requires a tool");
        var drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos));
        helper.assertTrue(drops.size() == 1, "Expected a single can");
        level.removeBlock(pos, false);
        return drops.getFirst();
    }

    private CanocanStorageTests() {}
}
