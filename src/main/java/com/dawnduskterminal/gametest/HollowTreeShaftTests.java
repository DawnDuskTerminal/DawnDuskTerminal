package com.dawnduskterminal.gametest;

import static com.dawnduskterminal.gametest.WorldgenTests.MOD_ID;

import com.dawnduskterminal.registry.StructureRegistry;
import com.dawnduskterminal.world.structure.HollowTreeShaftPiece;
import com.dawnduskterminal.world.structure.HollowTreeShafts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFBlocks;
import twilightforest.world.components.structures.hollowtree.HollowTreePiece;
import twilightforest.world.components.structures.hollowtree.HollowTreeTrunk;

/** 验证空心巨树竖井的生成范围、树干衔接与结构序列化。 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class HollowTreeShaftTests {
    /**
     * 巨树底下那口井的几何：井腔、井壁与藤必须和树干里那一节严丝合缝，井口往上那一段树干内部也要清干净
     *
     * <p>期望按图钉住，不复算公式：半径 2 的树干，井口以下井腔是 3×3、井壁是那一圈 12 格原木、四角留着原地形；
     * 井口往上那几层只清井腔、不砌壁（那一段的原木圈归树干自己）。藤从头到尾一条。几何一旦改错，
     * 这里画出来的形状就不再是这张图
     */
    @GameTest(template = "ddt_empty")
    public static void hollowTreeShaftCarvesAWalledWellBelowTheTrunk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos chunkPos = new ChunkPos(helper.absolutePos(BlockPos.ZERO));
        BoundingBox area = writableArea(level, chunkPos);
        // 井要整个落在一个区块里：postProcess 只写可写范围（当前区块），跨出去的那几格会被裁掉
        int centerX = area.minX() + 8;
        int centerZ = area.minZ() + 8;
        int baseY = area.minY() + 24;
        int radius = 2;
        int depth = 8;
        int trunkAbove = 4;
        BoundingBox box = new BoundingBox(
                centerX - radius,
                baseY - depth,
                centerZ - radius,
                centerX + radius,
                baseY + trunkAbove - 1,
                centerZ + radius);
        helper.assertTrue(
                area.isInside(box.minX(), box.minY(), box.minZ()) && area.isInside(box.maxX(), box.maxY(), box.maxZ()),
                "测试前提：井要整个落在当前区块的可写范围里");
        fill(level, box.inflatedBy(1), Blocks.STONE.defaultBlockState());

        HollowTreeShaftPiece shaft = new HollowTreeShaftPiece(box, 1, Direction.EAST, depth);
        shaft.postProcess(
                level,
                level.structureManager(),
                level.getChunkSource().getGenerator(),
                level.random,
                area,
                chunkPos,
                new BlockPos(centerX, baseY, centerZ));

        // 井口以下与井口往上各一套期望。
        // 行是南北向的 dz，列是东西向的 dx；W 井壁原木、A 井腔空气、V 藤、S 原地形不动
        // 藤横着三格：距离式取整后同一面有三格满足 dist == hollow（正中一格加左右两格斜邻），树干也是这样
        String[] underMouth = {"SWWWS", "WAAVW", "WAAVW", "WAAVW", "SWWWS"};
        String[] aboveMouth = {"SSSSS", "SAAVS", "SAAVS", "SAAVS", "SSSSS"};
        assertCrossSection(helper, level, box, underMouth, box.minY(), baseY - 1, "below the mouth");
        assertCrossSection(helper, level, box, aboveMouth, baseY, box.maxY(), "inside the trunk above");
        helper.succeed();
    }

    /** 按图逐格核对一段高度上的横截面 */
    private static void assertCrossSection(
            GameTestHelper helper,
            ServerLevel level,
            BoundingBox box,
            String[] expected,
            int fromY,
            int toY,
            String where) {
        for (int row = 0; row < expected.length; row++) {
            for (int column = 0; column < expected[row].length(); column++) {
                char want = expected[row].charAt(column);
                for (int y = fromY; y <= toY; y++) {
                    BlockPos pos = new BlockPos(box.minX() + column, y, box.minZ() + row);
                    String at = where + " at (" + column + "," + y + "," + row + ") the well";
                    switch (want) {
                        case 'S' -> assertBlock(helper, pos, Blocks.STONE, at + " must leave the rock alone");
                        case 'A' -> helper.assertTrue(level.getBlockState(pos).isAir(), at + " must be air");
                        case 'W' ->
                            assertBlock(helper, pos, TFBlocks.TWILIGHT_OAK_LOG.get(), at + " must be lined with oak");
                        case 'V' -> assertBlock(helper, pos, Blocks.VINE, at + " must carry the vine");
                        default -> throw new AssertionError("bad expectation " + want + " " + at);
                    }
                }
            }
        }
    }

    /**
     * 井只替换非空气、非流体方块：洞穴与水各留各的，井壁不会凭空糊上去
     *
     * <p>井道穿过洞穴时，井腔那一格本来就是空气，再往下也算空着；水同理，既不抽干也不填平。
     * 井壁那一圈遇到空气同样不补，否则井壁就成了一条浮在洞穴里的原木墙
     */
    @GameTest(template = "ddt_empty")
    public static void hollowTreeShaftLeavesAirAndFluidAlone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos chunkPos = new ChunkPos(helper.absolutePos(BlockPos.ZERO));
        BoundingBox area = writableArea(level, chunkPos);
        // 与上一条用例同理：井要整个落在当前区块的可写范围里
        int centerX = area.minX() + 8;
        int centerZ = area.minZ() + 8;
        int baseY = area.minY() + 24;
        int radius = 2;
        BoundingBox box = new BoundingBox(
                centerX - radius, baseY - 8, centerZ - radius, centerX + radius, baseY - 1, centerZ + radius);
        helper.assertTrue(
                area.isInside(box.minX(), box.minY(), box.minZ()) && area.isInside(box.maxX(), box.maxY(), box.maxZ()),
                "测试前提：井要整个落在当前区块的可写范围里");
        fill(level, box.inflatedBy(1), Blocks.STONE.defaultBlockState());
        // 井腔里凿一整柱水、一整柱空气，井壁上再留一格空气
        int waterX = box.minX() + 2;
        int waterZ = box.minZ() + 1;
        int airX = box.minX() + 1;
        int airZ = box.minZ() + 1;
        int gapX = box.minX() + 3;
        int gapZ = box.minZ();
        for (int y = box.minY(); y <= box.maxY(); y++) {
            level.setBlockAndUpdate(new BlockPos(waterX, y, waterZ), Blocks.WATER.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(airX, y, airZ), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(gapX, y, gapZ), Blocks.AIR.defaultBlockState());
        }

        HollowTreeShaftPiece shaft = new HollowTreeShaftPiece(box, 1, Direction.EAST, 8);
        shaft.postProcess(
                level,
                level.structureManager(),
                level.getChunkSource().getGenerator(),
                level.random,
                area,
                chunkPos,
                new BlockPos(centerX, baseY, centerZ));

        for (int y = box.minY(); y <= box.maxY(); y++) {
            BlockPos water = new BlockPos(waterX, y, waterZ);
            assertBlock(helper, water, Blocks.WATER, "the well must not pump the water out at " + water);
            BlockPos air = new BlockPos(airX, y, airZ);
            helper.assertTrue(
                    level.getBlockState(air).isAir(), "the well must not fill the cave air at " + air + " back in");
            BlockPos gap = new BlockPos(gapX, y, gapZ);
            helper.assertTrue(
                    level.getBlockState(gap).isAir(), "the well must not build its wall into open air at " + gap);
        }
        // 井壁本身照样要砌：局部 （2,0） 那一格本来是石头
        assertBlock(
                helper,
                new BlockPos(box.minX() + 2, box.minY(), box.minZ()),
                TFBlocks.TWILIGHT_OAK_LOG.get(),
                "the wall must still be laid where the rock was solid");
        helper.succeed();
    }

    /**
     * 概率与井底高度：二分之一的树有井，井底在 {@code [4, 井口 y - 16]} 上均匀取
     *
     * <p>基岩层在 y 0 到 y 3，井底一旦低于 y=4 就会把基岩挖掉一块；井底一旦高过 {@code 井口 y - 16}，
     * 井就浅得没有意义。这两头都在这条用例里扫种子钉住
     */
    @GameTest(template = "ddt_empty")
    public static void hollowTreeShaftsStayAboveTheBedrockLayer(GameTestHelper helper) {
        // 半径 4 的树干：包围盒跨度 11、井口在 y=100，于是井底取 [4, 84]
        int mouthY = 100;
        BoundingBox trunkBox = new BoundingBox(0, mouthY, 0, 10, 180, 10);
        int shallowestBottom = mouthY - HollowTreeShafts.MIN_DROP;
        int deepestBottom = HollowTreeShafts.BEDROCK_TOP_Y;
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        int built = 0;
        for (long seed = 0; seed < 800; seed++) {
            HollowTreeShaftPiece shaft = HollowTreeShafts.maybeBuild(trunkBox, seed);
            if (shaft == null) {
                continue;
            }
            built++;
            int bottomY = shaft.getBoundingBox().minY();
            low = Math.min(low, bottomY);
            high = Math.max(high, bottomY);
            String who = "trunk seed " + seed + " dug a well down to y=" + bottomY;
            helper.assertTrue(bottomY >= deepestBottom, who + ", below the bedrock layer, which sits at y 0 to 3");
            helper.assertTrue(
                    bottomY <= shallowestBottom,
                    who + ", shallower than " + HollowTreeShafts.MIN_DROP + " blocks under the mouth at y=" + mouthY);
            helper.assertTrue(
                    shaft.depth() == mouthY - bottomY,
                    who + " but reports a depth of " + shaft.depth() + " while the mouth is at y=" + mouthY);
            helper.assertTrue(
                    shaft.mouthY() == mouthY - 1, who + " but its mouth is not the floor of the hollow trunk");
            helper.assertTrue(
                    shaft.getBoundingBox().maxY() == mouthY + HollowTreeShafts.mouthClearance(4) - 1,
                    who + " but the piece stops at y=" + shaft.getBoundingBox().maxY()
                            + " instead of just above the mouth, so the leftover ground on the uphill side would"
                            + " either stay or cost a scan of the whole trunk");
            helper.assertTrue(
                    shaft.getBoundingBox().maxY() < trunkBox.maxY() - 40,
                    who + " and the piece reaches y=" + shaft.getBoundingBox().maxY()
                            + ", which means it walks the whole trunk to find a few blocks of leftover ground");
            helper.assertTrue(
                    shaft.radius() == 4 && shaft.hollow() == 2,
                    who + " with radius " + shaft.radius() + " and hollow " + shaft.hollow()
                            + ", the trunk has 4 and 2");
        }
        helper.assertTrue(built > 0, "no seed out of 800 dug a well, the tree never gets one any more");
        helper.assertTrue(built > 800 / 3, built + " wells out of 800 trunks is far fewer than one in two");
        helper.assertTrue(built < 800 * 2 / 3, built + " wells out of 800 trunks is far more than one in two");
        // 两头都要真的取到：既要有直抵基岩层之上的深井，也要有刚好 16 格深的浅井
        helper.assertTrue(
                low == deepestBottom, "the deepest seed only reached y=" + low + ", nothing fills the bottom end");
        helper.assertTrue(
                high == shallowestBottom, "the shallowest seed only reached y=" + high + ", nothing fills the top end");
        // 同一棵树每次都要算出同一口井，否则区块重新生成时井会变样
        helper.assertTrue(sameWell(trunkBox, 7), "the same trunk must always come out the same way");
        // 井口离基岩层不足 16 格时取不出合格的井底：宁可没有
        BoundingBox shallow =
                new BoundingBox(0, HollowTreeShafts.BEDROCK_TOP_Y + HollowTreeShafts.MIN_DROP - 1, 0, 10, 40, 10);
        for (long seed = 0; seed < 64; seed++) {
            helper.assertTrue(
                    HollowTreeShafts.maybeBuild(shallow, seed) == null,
                    "a trunk whose mouth leaves less than " + HollowTreeShafts.MIN_DROP
                            + " blocks above the bedrock layer must not get a well");
        }
        // 刚好够的树照样能挖，井底只剩一个取值
        BoundingBox tight =
                new BoundingBox(0, HollowTreeShafts.BEDROCK_TOP_Y + HollowTreeShafts.MIN_DROP, 0, 10, 40, 10);
        boolean anyTight = false;
        for (long seed = 0; seed < 64; seed++) {
            HollowTreeShaftPiece shaft = HollowTreeShafts.maybeBuild(tight, seed);
            if (shaft == null) {
                continue;
            }
            anyTight = true;
            helper.assertTrue(
                    shaft.getBoundingBox().minY() == HollowTreeShafts.BEDROCK_TOP_Y,
                    "a trunk with exactly " + HollowTreeShafts.MIN_DROP + " blocks of room must bottom out on y="
                            + HollowTreeShafts.BEDROCK_TOP_Y + ", got "
                            + shaft.getBoundingBox().minY());
        }
        helper.assertTrue(anyTight, "a trunk with exactly the minimum room never got a well");
        helper.succeed();
    }

    /**
     * 补件的入口在真的树干件上也要成立：井跟在树干后面进列表，列表里没有树干时什么也不加
     *
     * <p>mixin 走的就是这一个入口。列表为空时连 {@code build} 都不能碰——空的构建器一算包围盒就抛异常，
     * 这一条把那个分支也钉住
     */
    @GameTest(template = "ddt_empty")
    public static void hollowTreeTrunksGetTheirShaftAttached(GameTestHelper helper) {
        BoundingBox trunkBox = new BoundingBox(0, 100, 0, 6, 180, 6);
        HollowTreeTrunk trunk = new HollowTreeTrunk(
                80,
                2,
                trunkBox,
                HollowTreePiece.DEFAULT_LOG,
                HollowTreePiece.DEFAULT_WOOD,
                HollowTreePiece.DEFAULT_ROOT,
                HollowTreePiece.DEFAULT_LEAVES,
                HollowTreePiece.DEFAULT_VINE,
                HollowTreePiece.DEFAULT_BUG,
                HollowTreePiece.DEFAULT_WOOD,
                HollowTreePiece.DEFAULT_DUNGEON_AIR,
                HollowTreePiece.DEFAULT_DUNGEON_LOOT_BLOCK,
                HollowTreePiece.DEFAULT_DUNGEON_LOOT_TABLE,
                HollowTreePiece.DEFAULT_DUNGEON_MONSTER);
        int attached = 0;
        HollowTreeShaftPiece first = null;
        for (long seed = 0; seed < 64; seed++) {
            StructurePiecesBuilder builder = new StructurePiecesBuilder();
            builder.addPiece(trunk);
            HollowTreeShaftPiece shaft = HollowTreeShafts.attach(builder, seed);
            if (shaft == null) {
                continue;
            }
            attached++;
            if (first == null) {
                first = shaft;
            }
        }
        helper.assertTrue(attached > 0, "no trunk out of 64 got a well attached");
        helper.assertTrue(attached < 64, "every trunk out of 64 got a well, the one in two roll is gone");
        helper.assertTrue(
                first.mouthY() == trunkBox.minY() - 1,
                "the well must open right under the hollow trunk, got " + first.getBoundingBox());
        helper.assertTrue(
                first.getBoundingBox().maxY() == trunkBox.minY() + HollowTreeShafts.mouthClearance(2) - 1,
                "the well must stop just above the mouth instead of walking the whole trunk, got "
                        + first.getBoundingBox());
        helper.assertTrue(
                first.depth() >= HollowTreeShafts.MIN_DROP,
                "the well must not be shallower than " + HollowTreeShafts.MIN_DROP + " blocks, got " + first.depth());
        helper.assertTrue(
                first.getBoundingBox().getXSpan() == trunkBox.getXSpan() - 2,
                "the well must be one wall ring narrower than the trunk, got " + first.getBoundingBox());
        helper.assertTrue(
                HollowTreeShafts.attach(new StructurePiecesBuilder(), 0) == null,
                "a piece list without the trunk must not grow a well");
        helper.succeed();
    }

    /**
     * 井里的藤必须接在树干那根上：两边一旦错开，玩家爬到井口就得换一面墙
     *
     * <p>这条用例让真的树干件在测试场地里摆一遍，再找出它把藤挂在了哪一面，与 {@link HollowTreeShafts} 按
     * 同一条公式算出的朝向对照。暮色森林改动装饰随机数的取法时，这里会先红
     */
    @GameTest(template = "ddt_empty")
    public static void hollowTreeShaftVineFollowsTheTrunkOne(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos chunkPos = new ChunkPos(helper.absolutePos(BlockPos.ZERO));
        BoundingBox area = writableArea(level, chunkPos);
        int centerX = area.minX() + 8;
        int centerZ = area.minZ() + 8;
        int baseY = area.minY() + 40;
        int radius = 2;
        int hollow = radius / 2;
        // 树干件每一边比树干轮廓宽一格，与暮色森林 findGenerationPoint 造包围盒的写法一致
        BoundingBox trunkBox = new BoundingBox(
                centerX - radius - 1,
                baseY,
                centerZ - radius - 1,
                centerX + radius + 1,
                baseY + 20,
                centerZ + radius + 1);
        helper.assertTrue(
                area.isInside(trunkBox.minX(), trunkBox.minY(), trunkBox.minZ())
                        && area.isInside(trunkBox.maxX(), trunkBox.maxY(), trunkBox.maxZ()),
                "测试前提：树干要整个落在当前区块的可写范围里");
        HollowTreeTrunk trunk = new HollowTreeTrunk(
                20,
                radius,
                trunkBox,
                HollowTreePiece.DEFAULT_LOG,
                HollowTreePiece.DEFAULT_WOOD,
                HollowTreePiece.DEFAULT_ROOT,
                HollowTreePiece.DEFAULT_LEAVES,
                HollowTreePiece.DEFAULT_VINE,
                HollowTreePiece.DEFAULT_BUG,
                HollowTreePiece.DEFAULT_WOOD,
                HollowTreePiece.DEFAULT_DUNGEON_AIR,
                HollowTreePiece.DEFAULT_DUNGEON_LOOT_BLOCK,
                HollowTreePiece.DEFAULT_DUNGEON_LOOT_TABLE,
                HollowTreePiece.DEFAULT_DUNGEON_MONSTER);
        trunk.postProcess(
                level,
                level.structureManager(),
                level.getChunkSource().getGenerator(),
                level.random,
                area,
                chunkPos,
                new BlockPos(centerX, baseY, centerZ));

        Direction fromTrunk = null;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            boolean alongX = side.getAxis() == Direction.Axis.X;
            int offset = radius + hollow * (alongX ? side.getStepX() : side.getStepZ());
            BlockPos pos = alongX
                    ? new BlockPos(trunkBox.minX() + offset + 1, baseY, trunkBox.minZ() + radius + 1)
                    : new BlockPos(trunkBox.minX() + radius + 1, baseY, trunkBox.minZ() + offset + 1);
            if (level.getBlockState(pos).is(Blocks.VINE)) {
                helper.assertTrue(
                        fromTrunk == null,
                        "the trunk must hang its vine on exactly one side, not on " + fromTrunk + " and " + side);
                fromTrunk = side;
            }
        }
        helper.assertTrue(
                fromTrunk != null, "the trunk must hang a vine down its hollow, otherwise the well cannot continue it");
        Direction fromWell = HollowTreeShafts.vineDirection(trunkBox, level.getSeed());
        helper.assertTrue(
                fromWell == fromTrunk,
                "the well must hang its vine where the trunk does, trunk " + fromTrunk + " versus well " + fromWell);

        // 藤是横着三格的一条，不是一个点：距离式取整后同一面有三格满足 dist == hollow。
        // 先把树干那三格钉住，再要求在井口底下那一层原样接上
        int step = fromTrunk.getAxis() == Direction.Axis.X ? fromTrunk.getStepX() : fromTrunk.getStepZ();
        BoundingBox below = new BoundingBox(
                centerX - radius,
                baseY - 1,
                centerZ - radius,
                centerX + radius,
                baseY - 1 + HollowTreeShafts.mouthClearance(radius) - 1,
                centerZ + radius);
        new HollowTreeShaftPiece(below, hollow, fromTrunk, 1)
                .postProcess(
                        level,
                        level.structureManager(),
                        level.getChunkSource().getGenerator(),
                        level.random,
                        area,
                        chunkPos,
                        new BlockPos(centerX, baseY - 1, centerZ));
        for (int across = -1; across <= 1; across++) {
            BlockPos inTrunk = vineCell(centerX, centerZ, baseY, hollow, fromTrunk, step, across);
            helper.assertTrue(
                    level.getBlockState(inTrunk).is(Blocks.VINE),
                    "the trunk must cover the whole three-wide strip of its vine side, missing " + inTrunk);
            BlockPos inWell = vineCell(centerX, centerZ, baseY - 1, hollow, fromTrunk, step, across);
            helper.assertTrue(
                    level.getBlockState(inWell).is(Blocks.VINE),
                    "the well must continue the whole three-wide strip, missing " + inWell);
            helper.assertTrue(
                    level.getBlockState(inWell).getValue(VineBlock.getPropertyForFace(fromTrunk)),
                    "the well vine must keep the trunk's face " + fromTrunk + ", got " + level.getBlockState(inWell));
        }
        helper.succeed();
    }

    /** 藤的那一条上的某一格：朝向面上固定，沿垂直方向挪 {@code across} 格 */
    private static BlockPos vineCell(
            int centerX, int centerZ, int y, int hollow, Direction side, int step, int across) {
        return side.getAxis() == Direction.Axis.X
                ? new BlockPos(centerX + hollow * step, y, centerZ + across)
                : new BlockPos(centerX + across, y, centerZ + hollow * step);
    }

    /** 件要能从自己的 NBT 认回来，否则存档读回以后井就不见了 */
    @GameTest(template = "ddt_empty")
    public static void hollowTreeShaftSurvivesTheRoundTrip(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructurePieceSerializationContext context = StructurePieceSerializationContext.fromLevel(level);
        ResourceLocation typeId = level.registryAccess()
                .registryOrThrow(Registries.STRUCTURE_PIECE)
                .getKey(StructureRegistry.HOLLOW_TREE_SHAFT.get());
        helper.assertTrue(
                typeId != null && MOD_ID.equals(typeId.getNamespace()),
                "the shaft piece type must be registered under " + MOD_ID + ", got " + typeId);

        BoundingBox box = new BoundingBox(3, 40, 3, 11, 72, 11);
        HollowTreeShaftPiece piece = new HollowTreeShaftPiece(box, 2, Direction.NORTH, 28);
        StructurePiece loaded = StructureRegistry.HOLLOW_TREE_SHAFT.get().load(context, piece.createTag(context));
        helper.assertTrue(
                loaded instanceof HollowTreeShaftPiece, "the shaft type must load a shaft piece, got " + loaded);
        HollowTreeShaftPiece shaft = (HollowTreeShaftPiece) loaded;
        helper.assertTrue(
                box.equals(shaft.getBoundingBox()),
                "the bounding box must survive the round trip, got " + shaft.getBoundingBox());
        helper.assertTrue(shaft.hollow() == 2, "the hollow radius must survive the round trip, got " + shaft.hollow());
        helper.assertTrue(shaft.depth() == 28, "the well depth must survive the round trip, got " + shaft.depth());
        helper.assertTrue(
                shaft.vineDirection() == Direction.NORTH,
                "the vine side must survive the round trip, got " + shaft.vineDirection());
        helper.succeed();
    }

    private static boolean sameWell(BoundingBox trunkBox, long seed) {
        HollowTreeShaftPiece first = HollowTreeShafts.maybeBuild(trunkBox, seed);
        HollowTreeShaftPiece second = HollowTreeShafts.maybeBuild(trunkBox, seed);
        if (first == null || second == null) {
            return first == second;
        }
        return first.getBoundingBox().equals(second.getBoundingBox())
                && first.hollow() == second.hollow()
                && first.depth() == second.depth()
                && first.vineDirection() == second.vineDirection();
    }

    private static void fill(ServerLevel level, BoundingBox box, BlockState state) {
        for (BlockPos pos :
                BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            level.setBlockAndUpdate(pos, state);
        }
    }

    private static void assertBlock(GameTestHelper helper, BlockPos pos, Block block, String message) {
        helper.assertTrue(
                helper.getLevel().getBlockState(pos).is(block),
                message + ", got " + helper.getLevel().getBlockState(pos));
    }

    /** 与 {@code ChunkGenerator#getWritableArea} 一致：当前区块、整根柱高 */
    private static BoundingBox writableArea(ServerLevel level, ChunkPos chunkPos) {
        return new BoundingBox(
                chunkPos.getMinBlockX(),
                level.getMinBuildHeight() + 1,
                chunkPos.getMinBlockZ(),
                chunkPos.getMaxBlockX(),
                level.getMaxBuildHeight() - 1,
                chunkPos.getMaxBlockZ());
    }
}
