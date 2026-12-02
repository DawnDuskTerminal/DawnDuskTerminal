package com.dawnduskterminal.gametest;

import com.dawnduskterminal.world.UnderIslandSurface;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * 竖直遮挡下各层地表的判定
 *
 * <p>直接喂 {@link UnderIslandSurface#findGround} 与 {@link UnderIslandSurface#lowerLayers}
 * 合成的方块列，不铺区块、不落方块：判的是「浮空体怎么跳过、有几层、每层归谁」，
 * 与世界的实际地形无关
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class UnderIslandSurfaceTests {
    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState WATER = Blocks.WATER.defaultBlockState();

    @GameTest(template = "ddt_empty")
    public static void groundUnderThePlateIsFound(GameTestHelper helper) {
        int found = UnderIslandSurface.findGround(plateOverGround(), Heightmap.Types.WORLD_SURFACE_WG, -64, 0, 0, 155);

        helper.assertTrue(found == 81, "the ground under a floating plate must be found, got " + found);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void solidColumnIsUntouched(GameTestHelper helper) {
        int found = UnderIslandSurface.findGround(
                column(new Run(78, 154, STONE)), Heightmap.Types.WORLD_SURFACE_WG, -64, 0, 0, 155);

        helper.assertTrue(found == UnderIslandSurface.NONE, "a solid column is terrain, got " + found);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void voidBelowThePlateIsUntouched(GameTestHelper helper) {
        int found = UnderIslandSurface.findGround(
                column(new Run(150, 154, STONE)), Heightmap.Types.WORLD_SURFACE_WG, -64, 0, 0, 155);

        helper.assertTrue(found == UnderIslandSurface.NONE, "nothing below the plate means no ground, got " + found);
        helper.succeed();
    }

    /**
     * 浮空体内部的薄夹层不能当成两层之间的空腔
     *
     * <p>夹层只有三格深，达不到 {@link UnderIslandSurface#MIN_GAP}，真正的空腔在它下面
     */
    @GameTest(template = "ddt_empty")
    public static void thinPocketInsideThePlateIsSkipped(GameTestHelper helper) {
        int found = UnderIslandSurface.findGround(
                column(new Run(78, 80, STONE), new Run(148, 149, STONE), new Run(153, 154, STONE)),
                Heightmap.Types.WORLD_SURFACE_WG,
                -64,
                0,
                0,
                155);

        helper.assertTrue(found == 81, "an inner pocket must not become a layer, got " + found);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void narrowSlitUnderThePlateIsUntouched(GameTestHelper helper) {
        int found = UnderIslandSurface.findGround(
                column(new Run(78, 147, STONE), new Run(150, 154, STONE)),
                Heightmap.Types.WORLD_SURFACE_WG,
                -64,
                0,
                0,
                155);

        helper.assertTrue(found == UnderIslandSurface.NONE, "a two block slit is not open air, got " + found);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void openWaterIsNoGround(GameTestHelper helper) {
        UnderIslandSurface.ColumnReader column = column(new Run(74, 80, WATER), new Run(150, 154, STONE));

        int surface = UnderIslandSurface.findGround(column, Heightmap.Types.WORLD_SURFACE_WG, -64, 0, 0, 155);
        int floor = UnderIslandSurface.findGround(column, Heightmap.Types.OCEAN_FLOOR, -64, 0, 0, 155);

        helper.assertTrue(surface == 81, "the world surface under a plate is the water top, got " + surface);
        helper.assertTrue(
                floor == UnderIslandSurface.NONE, "ocean floor reads through water, so none exists here, got " + floor);
        helper.succeed();
    }

    /**
     * 落点泡在流体里时不算地表
     *
     * <p>{@code OCEAN_FLOOR} 的判据是「挡移动」，水不挡，于是命中的是水下的石头；
     * 那一格之上是水，树不能长在那里
     */
    @GameTest(template = "ddt_empty")
    public static void candidateInFluidIsRejected(GameTestHelper helper) {
        int found = UnderIslandSurface.findGround(
                column(new Run(74, 78, STONE), new Run(79, 80, WATER), new Run(150, 154, STONE)),
                Heightmap.Types.OCEAN_FLOOR,
                -64,
                0,
                0,
                155);

        helper.assertTrue(found == UnderIslandSurface.NONE, "a candidate standing in water is rejected, got " + found);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void columnBelowTheBandIsUntouched(GameTestHelper helper) {
        int found = UnderIslandSurface.findGround(
                column(new Run(78, 80, STONE), new Run(120, 124, STONE)),
                Heightmap.Types.WORLD_SURFACE_WG,
                -64,
                0,
                0,
                125);

        helper.assertTrue(
                found == UnderIslandSurface.NONE, "a column below the sky island band keeps its top, got " + found);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void singlePlateGivesOneLowerLayer(GameTestHelper helper) {
        List<Integer> layers = UnderIslandSurface.lowerLayers(
                plateOverGround(), Heightmap.Types.WORLD_SURFACE_WG, -64, 0, 0, 155, y -> true);

        helper.assertTrue(layers.equals(List.of(81)), "one plate means one lower layer, got " + layers);
        helper.succeed();
    }

    /**
     * 叠起来的浮空体每层各得一份
     *
     * <p>上片压在岛带上，下片又被地面压住：三层地表都该有地物，不是只有最上面那层
     */
    @GameTest(template = "ddt_empty")
    public static void stackedPlatesGiveEveryLayer(GameTestHelper helper) {
        UnderIslandSurface.ColumnReader column =
                column(new Run(78, 80, STONE), new Run(138, 142, STONE), new Run(150, 154, STONE));

        List<Integer> layers =
                UnderIslandSurface.lowerLayers(column, Heightmap.Types.WORLD_SURFACE_WG, -64, 0, 0, 155, y -> true);

        helper.assertTrue(layers.equals(List.of(143, 81)), "every stacked layer must surface, got " + layers);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void layerOwnedByAnotherBiomeIsSkipped(GameTestHelper helper) {
        UnderIslandSurface.ColumnReader column =
                column(new Run(78, 80, STONE), new Run(138, 142, STONE), new Run(150, 154, STONE));

        List<Integer> layers =
                UnderIslandSurface.lowerLayers(column, Heightmap.Types.WORLD_SURFACE_WG, -64, 0, 0, 155, y -> y == 81);

        helper.assertTrue(layers.equals(List.of(81)), "a layer its biome does not own is left alone, got " + layers);
        helper.succeed();
    }

    /**
     * 主地形内部的洞底不算一层
     *
     * <p>地面之下的洞穴不是竖直遮挡下的露天层，往下走的每一步都要求空腔整体在
     * {@link UnderIslandSurface#BODY_FLOOR_Y} 以上，因此走出一层地面就终止
     */
    @GameTest(template = "ddt_empty")
    public static void caveFloorInsideTheGroundIsNoLayer(GameTestHelper helper) {
        UnderIslandSurface.ColumnReader column =
                column(new Run(78, 89, STONE), new Run(96, 100, STONE), new Run(150, 154, STONE));

        List<Integer> layers =
                UnderIslandSurface.lowerLayers(column, Heightmap.Types.WORLD_SURFACE_WG, -64, 0, 0, 155, y -> true);

        helper.assertTrue(
                layers.equals(List.of(101)), "the cave floor under the ground must not surface, got " + layers);
        helper.succeed();
    }

    private static UnderIslandSurface.ColumnReader plateOverGround() {
        return column(new Run(78, 80, STONE), new Run(150, 154, STONE));
    }

    private record Run(int from, int to, BlockState state) {}

    private static UnderIslandSurface.ColumnReader column(Run... runs) {
        return (x, y, z) -> {
            for (Run run : runs) {
                if (y >= run.from() && y <= run.to()) {
                    return run.state();
                }
            }
            return Blocks.AIR.defaultBlockState();
        };
    }
}
