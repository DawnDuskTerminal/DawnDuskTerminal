package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.portal.content.PortalFluidBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.lighting.BlockLightEngine;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class PortalFluidLightTests {
    private static final BlockPos CENTRE = new BlockPos(5, 5, 5);

    @GameTest(template = "ddt_empty")
    public static void sourceAndFlowingFluidEmitOnlyAtExposedFaces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(CENTRE);
        BlockState source = PortalFluidBlock.BLOCK.get().defaultBlockState();
        BlockState flow = source.setValue(LiquidBlock.LEVEL, 4);
        BlockState water = Blocks.WATER.defaultBlockState();
        for (BlockState fluid : new BlockState[] {source, flow}) {
            level.setBlockAndUpdate(pos, fluid);
            for (Direction direction : Direction.values()) {
                level.setBlockAndUpdate(pos.relative(direction), fluid == source ? flow : source);
            }
            assertEmission(helper, pos, 0, "同种流体完全包围的流体格应当停止发光。");
            helper.assertTrue(
                    fluid.getLightBlock(level, pos) == water.getLightBlock(level, pos)
                            && fluid.propagatesSkylightDown(level, pos) == water.propagatesSkylightDown(level, pos),
                    "传送门流体应当与原版水具有相同的光照衰减和天光传播行为。");
            for (Direction direction : Direction.values()) {
                BlockPos neighbor = pos.relative(direction);
                BlockState previous = level.getBlockState(neighbor);
                level.setBlockAndUpdate(neighbor, Blocks.AIR.defaultBlockState());
                assertEmission(helper, pos, 15, "流体格朝 " + direction + " 露出时应当发出 15 级光。");
                level.setBlockAndUpdate(neighbor, previous);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void slabOcclusionDependsOnFluidHeight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(CENTRE);
        for (Direction direction : Direction.values()) {
            level.setBlockAndUpdate(pos.relative(direction), Blocks.STONE.defaultBlockState());
        }
        BlockState slab = Blocks.STONE_SLAB.defaultBlockState();
        BlockState source = PortalFluidBlock.BLOCK.get().defaultBlockState();
        BlockState shallow = source.setValue(LiquidBlock.LEVEL, 6);
        level.setBlockAndUpdate(pos.east(), slab.setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        level.setBlockAndUpdate(pos, shallow);
        assertEmission(helper, pos, 0, "下半砖应当完全遮住低于半格的流体侧面。");
        level.setBlockAndUpdate(pos, source);
        assertEmission(helper, pos, 15, "高于下半砖的流体侧面露出时应当发光。");
        level.setBlockAndUpdate(pos, shallow);
        level.setBlockAndUpdate(pos.east(), slab.setValue(SlabBlock.TYPE, SlabType.TOP));
        assertEmission(helper, pos, 15, "上半砖下方露出的浅层流体应当发光。");
        helper.succeed();
    }

    private static void assertEmission(GameTestHelper helper, BlockPos pos, int expected, String message) {
        ServerLevel level = helper.getLevel();
        var fluid = level.getFluidState(pos);
        int blockLight = level.getLightEmission(pos);
        int fluidLight = fluid.getFluidType().getLightLevel(fluid, level, pos);
        helper.assertTrue(
                blockLight == expected && fluidLight == expected,
                message + "方块发光量为 " + blockLight + "，流体发光量为 " + fluidLight + "。");
    }

    @GameTest(template = "ddt_empty")
    public static void blockLightFadesWithDepthAndFollowsWindowChanges(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = helper.absolutePos(CENTRE);
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState glass = Blocks.GLASS.defaultBlockState();
        BlockState fluid = PortalFluidBlock.BLOCK.get().defaultBlockState();
        level.setBlockAndUpdate(middle.below(2), stone);
        level.setBlockAndUpdate(middle.above(2), glass);
        for (int y = -1; y <= 1; y++) {
            BlockPos pos = middle.above(y);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                level.setBlockAndUpdate(pos.relative(side), stone);
            }
            level.setBlockAndUpdate(pos, fluid);
        }
        BlockPos window = middle.east();
        helper.startSequence()
                .thenWaitUntil(() -> assertColumnLight(helper, middle, 14, 13))
                .thenExecute(() -> level.setBlockAndUpdate(window, glass))
                .thenWaitUntil(() -> assertColumnLight(helper, middle, 15, 14))
                .thenExecute(() -> level.setBlockAndUpdate(window, stone))
                .thenWaitUntil(() -> assertColumnLight(helper, middle, 14, 13))
                .thenSucceed();
    }

    private static void assertColumnLight(GameTestHelper helper, BlockPos middle, int middleLight, int bottomLight) {
        ServerLevel level = helper.getLevel();
        int top = level.getBrightness(LightLayer.BLOCK, middle.above());
        int centre = level.getBrightness(LightLayer.BLOCK, middle);
        int bottom = level.getBrightness(LightLayer.BLOCK, middle.below());
        helper.assertTrue(
                top == 15 && centre == middleLight && bottom == bottomLight,
                "流体柱从顶到底的方块光应为 15、" + middleLight + "、" + bottomLight + "，实测为 " + top + "、" + centre + "、" + bottom
                        + "。");
    }

    @GameTest(template = "ddt_large")
    public static void initialLightingUsesTheActualNeighborAcrossTheChunkEdge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var bounds = helper.getBounds();
        BlockPos corner = BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ);
        ChunkPos chunkPos = new ChunkPos(corner.offset(15, 0, 8));
        BlockPos exposed = new BlockPos(chunkPos.getMaxBlockX(), corner.getY() + 5, chunkPos.getMinBlockZ() + 8);
        BlockPos enclosed = exposed.south(3);
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState fluid = PortalFluidBlock.BLOCK.get().defaultBlockState();
        for (BlockPos pos : new BlockPos[] {exposed, enclosed}) {
            for (Direction direction : Direction.values()) {
                level.setBlockAndUpdate(pos.relative(direction), direction == Direction.UP ? fluid : stone);
            }
            level.setBlockAndUpdate(pos, fluid);
        }
        // 两个测试位置的东邻格位于另一区块。本区块西缘同一局部坐标处的遮挡条件恰好相反。
        level.setBlockAndUpdate(exposed.east(), Blocks.GLASS.defaultBlockState());
        level.setBlockAndUpdate(exposed.west(15), stone);
        level.setBlockAndUpdate(enclosed.west(15), Blocks.GLASS.defaultBlockState());

        LevelChunk chunk = level.getChunk(chunkPos.x, chunkPos.z);
        BlockLightEngine initialLight = new BlockLightEngine(level.getChunkSource());
        for (int y = chunk.getMinSection(); y < chunk.getMaxSection(); y++) {
            if (!chunk.getSection(chunk.getSectionIndexFromSectionY(y)).hasOnlyAir()) {
                initialLight.updateSectionStatus(SectionPos.of(chunkPos, y), false);
            }
        }
        initialLight.propagateLightSources(chunkPos);
        initialLight.runLightUpdates();
        helper.assertTrue(initialLight.getLightValue(exposed) == 15, "区块首次照明应当收录朝邻区块露出的流体格。");
        helper.assertTrue(initialLight.getLightValue(enclosed) == 14, "区块首次照明应当只将上层流体的光传入封闭的流体格。");
        helper.succeed();
    }
}
