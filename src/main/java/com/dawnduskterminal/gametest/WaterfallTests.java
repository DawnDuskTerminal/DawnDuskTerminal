package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.fluid.block.WaterfallBlock;
import com.dawnduskterminal.modules.fluid.content.PassionateTwilight;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import com.dawnduskterminal.modules.fluid.content.Waterfall;
import com.dawnduskterminal.modules.fluid.enums.WaterfallFluid;
import com.dawnduskterminal.modules.fluid.logic.WaterfallSupply;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class WaterfallTests {
    @GameTest(template = "ddt_empty")
    public static void portalWaterfallHidesOnlyItsUpstreamSeam(GameTestHelper helper) {
        BlockState anchor = Waterfall.BLOCK.get().defaultBlockState();
        var flow = UnstableLiquid.FLOWING.get().getFlowing(8, true);
        var source = UnstableLiquid.SOURCE.get().defaultFluidState();
        helper.assertTrue(anchor.shouldHideAdjacentFluidFace(Direction.UP, flow), "瀑布入口应隐藏上游的底面。");
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.assertFalse(anchor.shouldHideAdjacentFluidFace(side, source), "贴着瀑布的水体应保留侧面。");
        }
        helper.assertFalse(anchor.shouldHideAdjacentFluidFace(Direction.DOWN, source), "瀑布下方的水池应保留液面。");
        helper.assertFalse(
                anchor.shouldHideAdjacentFluidFace(Direction.UP, Fluids.WATER.defaultFluidState()), "异种流体应保留交界面。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void waterfallTrimsThenResumesRealFlowWhenObstructed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(8, 90, 8));
        prepareColumn(level, anchor);
        helper.assertTrue(!placeAnchor(level, anchor), "a waterfall needs four falling blocks");

        BlockPos obstruction = anchor.below(WaterfallBlock.MIN_LENGTH - 1);
        level.setBlock(obstruction, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        fillUpstream(level, anchor);
        helper.assertTrue(!placeAnchor(level, anchor), "a short air column must keep the real fluid");
        level.removeBlock(obstruction, false);

        helper.assertTrue(placeAnchor(level, anchor), "a long falling column must create an anchor");
        int length = level.getBlockState(anchor).getValue(WaterfallBlock.LENGTH);
        helper.assertTrue(
                length >= WaterfallBlock.MIN_LENGTH && length <= WaterfallBlock.MAX_LENGTH,
                "anchor length must remain in its coordinate-dependent range");
        helper.assertTrue(level.getFluidState(anchor).isEmpty(), "the anchor itself must have no fluid state");
        level.removeBlock(anchor, false);
        helper.assertTrue(placeAnchor(level, anchor), "the same position must accept a replacement anchor");
        helper.assertTrue(
                level.getBlockState(anchor).getValue(WaterfallBlock.LENGTH) == length,
                "the same coordinate must retain its length");

        BlockPos edge = anchor.below(WaterfallBlock.MIN_LENGTH);
        level.setBlock(edge, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(
                    level.getBlockState(anchor).getValue(WaterfallBlock.LENGTH) == WaterfallBlock.MIN_LENGTH,
                    "the obstructed segment must stop above the block");
            level.setBlock(obstruction, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        });
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(level.getBlockState(anchor).isAir(), "the too-short anchor must be removed");
            helper.assertTrue(level.getBlockState(obstruction).is(Blocks.STONE), "the waterfall must preserve terrain");
        });
        helper.succeedWhen(() -> helper.assertTrue(
                level.getFluidState(anchor).is(UnstableLiquid.FLOWING.get()),
                "real flow must resume below the obstruction threshold"));
    }

    @GameTest(template = "ddt_empty")
    public static void waterfallDisappearsAfterUpstreamIsRemoved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(7, 90, 7));
        prepareColumn(level, anchor);
        fillUpstream(level, anchor);
        helper.assertTrue(placeAnchor(level, anchor), "the waterfall must start");
        BlockPos source = anchor.above(WaterfallBlock.FALLING_RUN + 1);
        level.setBlock(source, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(
                !WaterfallSupply.isSupplied(level, anchor.above(), UnstableLiquid.FLOWING.get()),
                "the four residual falling blocks must not count as supply");
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(level.getBlockState(anchor).isAir(), "removing the source must remove the old anchor");
            helper.assertTrue(!placeAnchor(level, anchor), "the residual flow must not recreate the anchor");
        });
        helper.runAfterDelay(30, () -> {
            for (int dy = 0; dy <= WaterfallBlock.FALLING_RUN; dy++) {
                helper.assertTrue(
                        level.getFluidState(anchor.above(dy)).isEmpty(), "the disconnected column must drain");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty")
    public static void waterfallAcceptsASideInletAndHasNoOutline(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(6, 90, 6));
        prepareColumn(level, anchor);
        fillUpstream(level, anchor);
        BlockPos inlet = anchor.above(WaterfallBlock.FALLING_RUN + 1);
        level.setBlock(inlet, UnstableLiquid.FLOWING.get().getFlowing(7, false).createLegacyBlock(), Block.UPDATE_ALL);
        level.setBlock(inlet.east(), UnstableLiquid.BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(placeAnchor(level, anchor), "a stronger horizontal inlet must support the falling column");
        var state = level.getBlockState(anchor);
        helper.assertTrue(state.getShape(level, anchor).isEmpty(), "the waterfall must not intercept selection");
        helper.assertTrue(state.getCollisionShape(level, anchor).isEmpty(), "the waterfall must remain passable");
        level.setBlock(inlet.east(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(
                !WaterfallSupply.isSupplied(level, anchor.above(), UnstableLiquid.FLOWING.get()),
                "a residual horizontal inlet must not count as a source");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void scorchingWaterfallRequiresItsOwnSupply(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(6, 90, 6));
        prepareColumn(level, anchor);
        BlockPos source = anchor.above(WaterfallBlock.FALLING_RUN + 1);
        var falling = PassionateTwilight.FLOWING.get().getFlowing(8, true).createLegacyBlock();
        for (int dy = 1; dy <= WaterfallBlock.FALLING_RUN; dy++) {
            level.setBlock(anchor.above(dy), falling, Block.UPDATE_ALL);
        }
        level.setBlock(source, UnstableLiquid.BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(
                !WaterfallBlock.tryPlace(
                        level, anchor, level.getBlockState(anchor), WaterfallFluid.PASSIONATE_TWILIGHT),
                "a portal source must not supply a scorching waterfall");

        level.setBlock(source, PassionateTwilight.BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(
                WaterfallBlock.tryPlace(level, anchor, level.getBlockState(anchor), WaterfallFluid.PASSIONATE_TWILIGHT),
                "a scorching source must support the falling column");
        BlockState state = level.getBlockState(anchor);
        helper.assertTrue(
                state.getValue(WaterfallBlock.FLUID) == WaterfallFluid.PASSIONATE_TWILIGHT,
                "the anchor must retain the fluid variant");
        helper.assertTrue(
                !WaterfallBlock.tryPlace(level, anchor, state, WaterfallFluid.UNSTABLE_LIQUID),
                "the portal variant must not reuse a scorching anchor");
        helper.assertTrue(state.getFluidState().isEmpty(), "the decorative segment must not add ticking fluid");
        helper.assertTrue(
                PassionateTwilight.FLOWING.get().getTickDelay(level)
                        > UnstableLiquid.FLOWING.get().getTickDelay(level),
                "scorching twilight must retain its longer flow delay");

        level.setBlock(source, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.succeedWhen(() -> helper.assertTrue(
                level.getBlockState(anchor).isAir(), "the scorching anchor must be removed when its source is cut"));
    }

    @GameTest(template = "ddt_empty")
    public static void vanillaWaterAndLavaFormTheirOwnWaterfalls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(WaterfallFluid.of(Fluids.FLOWING_WATER) == WaterfallFluid.WATER, "water must map to water");
        helper.assertTrue(WaterfallFluid.of(Fluids.WATER) == WaterfallFluid.WATER, "water source must map to water");
        helper.assertTrue(WaterfallFluid.of(Fluids.FLOWING_LAVA) == WaterfallFluid.LAVA, "lava must map to lava");
        helper.assertTrue(
                WaterfallFluid.of(UnstableLiquid.FLOWING.get()) == WaterfallFluid.UNSTABLE_LIQUID,
                "the portal fluid must keep its own variant");
        helper.assertTrue(WaterfallFluid.of(Fluids.EMPTY) == null, "unknown fluids must not form waterfalls");

        BlockPos water = helper.absolutePos(new BlockPos(3, 90, 11));
        BlockPos lava = helper.absolutePos(new BlockPos(11, 90, 11));
        BlockPos cross = helper.absolutePos(new BlockPos(7, 90, 14));
        prepareColumn(level, water);
        prepareColumn(level, lava);
        prepareColumn(level, cross);

        fillUpstream(level, water, Blocks.WATER.defaultBlockState(), Fluids.FLOWING_WATER);
        helper.assertTrue(
                WaterfallBlock.tryPlace(level, water, level.getBlockState(water), WaterfallFluid.WATER),
                "a water source must support a water waterfall");
        helper.assertTrue(
                level.getBlockState(water).getValue(WaterfallBlock.FLUID) == WaterfallFluid.WATER,
                "the water anchor must keep its own variant");
        helper.assertTrue(
                !WaterfallBlock.tryPlace(level, water, level.getBlockState(water), WaterfallFluid.LAVA),
                "a lava waterfall must not reuse a water anchor");

        fillUpstream(level, lava, Blocks.LAVA.defaultBlockState(), Fluids.FLOWING_LAVA);
        helper.assertTrue(
                WaterfallBlock.tryPlace(level, lava, level.getBlockState(lava), WaterfallFluid.LAVA),
                "a lava source must support a lava waterfall");
        helper.assertTrue(
                level.getBlockState(lava).getValue(WaterfallBlock.FLUID) == WaterfallFluid.LAVA,
                "the lava anchor must keep its own variant");

        fillUpstream(level, cross, Blocks.WATER.defaultBlockState(), Fluids.FLOWING_WATER);
        level.setBlock(
                cross.above(WaterfallBlock.FALLING_RUN + 1),
                UnstableLiquid.BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        helper.assertTrue(
                !WaterfallBlock.tryPlace(level, cross, level.getBlockState(cross), WaterfallFluid.WATER),
                "a portal source must not supply a water waterfall");

        level.setBlock(water.above(WaterfallBlock.FALLING_RUN + 1), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.succeedWhen(() -> helper.assertTrue(
                level.getBlockState(water).isAir(), "cutting the source must remove the water anchor"));
    }

    private static boolean placeAnchor(ServerLevel level, BlockPos anchor) {
        return WaterfallBlock.tryPlace(level, anchor, level.getBlockState(anchor), WaterfallFluid.UNSTABLE_LIQUID);
    }

    @GameTest(template = "ddt_empty")
    public static void shortWaterfallsReachTheBuildFloor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos portal = helper.absolutePos(new BlockPos(4, 0, 4)).atY(level.getMinBuildHeight());
        BlockPos scorching = portal.east(4).above(14);
        level.removeBlock(portal, false);
        fillUpstream(level, portal);
        helper.assertTrue(placeAnchor(level, portal), "the lowest cell must accept a one-block waterfall");
        for (int i = 0; i < 15; i++) {
            level.removeBlock(scorching.below(i), false);
        }
        var falling = PassionateTwilight.FLOWING.get().getFlowing(8, true).createLegacyBlock();
        for (int i = 1; i <= WaterfallBlock.FALLING_RUN; i++) {
            level.setBlock(scorching.above(i), falling, Block.UPDATE_ALL);
        }
        level.setBlock(
                scorching.above(WaterfallBlock.FALLING_RUN + 1),
                PassionateTwilight.BLOCK.get().defaultBlockState(),
                Block.UPDATE_ALL);
        helper.assertTrue(
                WaterfallBlock.tryPlace(
                        level, scorching, level.getBlockState(scorching), WaterfallFluid.PASSIONATE_TWILIGHT),
                "a scorching waterfall must use the remaining fifteen cells");
        helper.assertTrue(level.getBlockState(scorching).getValue(WaterfallBlock.LENGTH) == 15, "wrong length");
        level.scheduleTick(portal, Waterfall.BLOCK.get(), 1);
        level.setBlock(scorching.below(14), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(level.getBlockState(portal).getValue(WaterfallBlock.LENGTH) == 1, "lost floor anchor");
            helper.assertTrue(
                    !level.getBlockState(scorching).is(Waterfall.BLOCK.get()),
                    "an obstruction at the floor must invalidate a short waterfall");
            helper.succeed();
        });
    }

    private static void prepareColumn(ServerLevel level, BlockPos anchor) {
        for (int dy = 0; dy < WaterfallBlock.MAX_LENGTH; dy++) {
            level.setBlock(anchor.below(dy), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static void fillUpstream(ServerLevel level, BlockPos anchor) {
        fillUpstream(level, anchor, UnstableLiquid.BLOCK.get().defaultBlockState(), UnstableLiquid.FLOWING.get());
    }

    private static void fillUpstream(ServerLevel level, BlockPos anchor, BlockState source, FlowingFluid flowing) {
        var falling = flowing.getFlowing(8, true).createLegacyBlock();
        level.setBlock(anchor.above(WaterfallBlock.FALLING_RUN + 1), source, Block.UPDATE_ALL);
        for (int dy = WaterfallBlock.FALLING_RUN; dy > 0; dy--) {
            level.setBlock(anchor.above(dy), falling, Block.UPDATE_ALL);
        }
    }
}
