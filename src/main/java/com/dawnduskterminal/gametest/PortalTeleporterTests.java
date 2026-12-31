package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import com.dawnduskterminal.modules.material.content.Materials;
import com.dawnduskterminal.modules.portal.block.NetherGateBlock;
import com.dawnduskterminal.modules.portal.block.PortalBlock;
import com.dawnduskterminal.modules.portal.content.NetherGate;
import com.dawnduskterminal.modules.portal.content.TwilightPoolPortal;
import com.dawnduskterminal.modules.portal.logic.PortalShape;
import com.dawnduskterminal.modules.portal.logic.PortalState;
import com.dawnduskterminal.modules.portal.logic.PortalTeleporter;
import com.dawnduskterminal.modules.terrain.content.ChaosStone;
import com.dawnduskterminal.modules.terrain.content.RosyGround;
import com.dawnduskterminal.registry.AttachmentRegistry;
import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.world.ChronoLineState;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.progress.LoggerChunkProgressListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFDimension;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class PortalTeleporterTests {
    private static final BlockPos CURRENT = new BlockPos(8192, 64, 8192);
    private static final BlockPos RETURN = new BlockPos(-33, 64, -49);

    private PortalTeleporterTests() {}

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void recordedReturnDoesNotLoadDiscardedRegion(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            TestPlayer player = returningPlayer(chrono);
            prepareLanding(overworld, RETURN);
            helper.assertTrue(
                    overworld.getChunkSource().getChunkNow(CURRENT.getX() >> 4, CURRENT.getZ() >> 4) == null,
                    "The discarded region must initially be unloaded");
            PortalTeleporter.teleportEntity(player);
            assertLanding(helper, player, overworld, RETURN);
            helper.assertTrue(
                    overworld.getChunkSource().getChunkNow(CURRENT.getX() >> 4, CURRENT.getZ() >> 4) == null,
                    "A recorded return must not load the discarded region");
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void recordedReturnDoesNotBuildDiscardedPlatform(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            TestPlayer player = returningPlayer(chrono);
            LevelChunk discarded = overworld.getChunk(CURRENT.getX() >> 4, CURRENT.getZ() >> 4);
            // 平坦测试世界的自然地表低于搜索下限，舍弃区域一旦被搜索就只会落进回退分支
            helper.assertTrue(
                    overworld.getChunkSource().getGenerator() instanceof FlatLevelSource,
                    "The discarded region must use the flat test generator");
            helper.assertTrue(
                    overworld.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CURRENT.getX(), CURRENT.getZ())
                            < PortalTeleporter.LANDING_MIN_Y,
                    "The discarded column must not provide a natural landing");
            BlockState before = discarded.getBlockState(CURRENT.below());
            prepareLanding(overworld, RETURN);
            PortalTeleporter.teleportEntity(player);
            helper.assertTrue(
                    discarded.getBlockState(CURRENT.below()).equals(before),
                    "The discarded region must not receive a fallback platform");
            assertLanding(helper, player, overworld, RETURN);
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void leavingDimensionUsesRecordedOriginWithoutBuildingPlatform(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            TestPlayer player = returningPlayer(chrono);
            Vec3 origin = new Vec3(CURRENT.getX() + 0.25D, CURRENT.getY(), CURRENT.getZ() + 0.75D);
            player.setData(
                    AttachmentRegistry.PORTAL_STATE,
                    new PortalState(Level.OVERWORLD.location().toString(), origin.x, origin.y, origin.z));
            // 平坦测试世界处处低于落地下限，回程搜索必然失败并落进不铺平台的分支
            helper.assertTrue(
                    overworld.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CURRENT.getX(), CURRENT.getZ())
                            < PortalTeleporter.LANDING_MIN_Y,
                    "The return column must not provide a natural landing");
            PortalTeleporter.teleportEntity(player);
            helper.assertTrue(
                    player.landing != null && player.landing.distanceToSqr(origin) < 1.0E-9D,
                    "A failed return search must land on the recorded origin");
            helper.assertTrue(
                    overworld.blockWrites == 0, "Leaving the chrono dimension must not modify the target terrain");
            helper.assertTrue(
                    player.teleports == 1 && player.destination == overworld,
                    "Leaving must teleport once to the overworld");
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void missingReturnUsesCurrentCoordinates(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            TestPlayer player = new TestPlayer(chrono);
            player.setPos(CURRENT.getX() + 0.25D, CURRENT.getY(), CURRENT.getZ() + 0.75D);
            prepareLanding(overworld, CURRENT);
            PortalTeleporter.teleportEntity(player);
            assertLanding(helper, player, overworld, CURRENT);
            helper.assertTrue(
                    player.getData(AttachmentRegistry.PORTAL_STATE).equals(PortalState.empty()),
                    "Returning without a record must not create one");
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void mismatchedReturnDimensionUsesCurrentCoordinates(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            TestPlayer player = returningPlayer(chrono);
            PortalState state = new PortalState(Level.NETHER.location().toString(), -32.25D, 64.75D, -48.25D);
            player.setData(AttachmentRegistry.PORTAL_STATE, state);
            prepareLanding(overworld, CURRENT);
            PortalTeleporter.teleportEntity(player);
            assertLanding(helper, player, overworld, CURRENT);
            helper.assertTrue(
                    player.getData(AttachmentRegistry.PORTAL_STATE).equals(state),
                    "A dimension mismatch must preserve the existing return record");
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void enteringBuildsTwilightStyleArrivalGate(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            TestPlayer player = new TestPlayer(overworld);
            Vec3 origin = new Vec3(CURRENT.getX() + 0.25D, CURRENT.getY() + 0.75D, CURRENT.getZ() + 0.75D);
            player.setPos(origin);
            player.setData(
                    AttachmentRegistry.PORTAL_STATE,
                    new PortalState(
                            Level.OVERWORLD.location().toString(), RETURN.getX(), RETURN.getY(), RETURN.getZ()));
            prepareArrivalGroundAt(chrono, CURRENT.below(2));
            PortalTeleporter.teleportEntity(player);
            helper.assertTrue(
                    player.teleports == 1 && player.destination == chrono,
                    "Entering must teleport once to the chrono dimension");
            helper.assertTrue(
                    player.getData(AttachmentRegistry.PORTAL_STATE)
                            .equals(new PortalState(
                                    Level.OVERWORLD.location().toString(), origin.x, origin.y, origin.z)),
                    "Entering must remember the original dimension and exact coordinates");
            helper.assertTrue(
                    chrono.requestedChunks.contains(new ChunkPos(CURRENT).toLong())
                            && !chrono.requestedChunks.contains(new ChunkPos(RETURN).toLong()),
                    "Entering must search at the current coordinates, not at an older return record");
            BlockPos base = CURRENT.below(2);
            assertArrivalGate(helper, chrono, base);
            assertOnGrassRing(helper, chrono, player, base);
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void touchingSinglePortalBlockInOverworldTeleports(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            prepareArrivalGroundAt(chrono, CURRENT.below(1));
            overworld.setBlockAndUpdate(CURRENT.below(), Blocks.STONE.defaultBlockState());
            overworld.setBlockAndUpdate(CURRENT, UnstableLiquid.BLOCK.get().defaultBlockState());
            TestPlayer player = new TestPlayer(overworld);
            player.setPos(CURRENT.getX() + 0.5D, CURRENT.getY() + 0.25D, CURRENT.getZ() + 0.5D);
            BlockPos.MutableBlockPos touched =
                    new BlockPos.MutableBlockPos(CURRENT.getX(), CURRENT.getY(), CURRENT.getZ());
            overworld.getBlockState(CURRENT).entityInside(overworld, touched, player);
            // 实体碰撞扫描用的可变坐标在调用后会被引擎复用；绑定不能保存这个可变对象
            touched.set(CURRENT.getX() + 100, CURRENT.getY(), CURRENT.getZ() + 100);
            helper.assertTrue(
                    player.teleports == 1 && player.destination == chrono,
                    "A single active portal block must teleport on contact");

            chrono.blockWrites = 0;
            TestPlayer second = new TestPlayer(overworld);
            second.setPos(CURRENT.getX() + 0.5D, CURRENT.getY() + 0.25D, CURRENT.getZ() + 0.5D);
            overworld.getBlockState(CURRENT).entityInside(overworld, CURRENT, second);
            helper.assertTrue(
                    second.teleports == 1 && second.destination == chrono,
                    "The same single portal block must reuse its bound arrival gate");
            helper.assertTrue(chrono.blockWrites == 0, "The bound arrival gate must not be rebuilt");

            TestPlayer back = new TestPlayer(chrono);
            back.setPos(CURRENT.getX() + 0.5D, CURRENT.getY() - 0.5D, CURRENT.getZ() + 0.5D);
            chrono.getBlockState(CURRENT.below(1)).entityInside(chrono, CURRENT.below(1), back);
            helper.assertTrue(
                    back.teleports == 1
                            && back.destination == overworld
                            && back.landing != null
                            && back.landing.distanceToSqr(Vec3.atCenterOf(CURRENT)) < 4.0D,
                    "Returning must land beside the original single portal block, got " + back.landing);
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void overworldPortalAndArrivalGateArePaired(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            BlockPos pool = CURRENT;
            BlockPos chronoBase = pool.below(1);
            for (int dx = -1; dx <= 2; dx++) {
                for (int dz = -1; dz <= 2; dz++) {
                    BlockPos pos = pool.offset(dx, 0, dz);
                    overworld.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
                    boolean interior = dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1;
                    if (interior) {
                        overworld.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
                    } else {
                        overworld.setBlockAndUpdate(
                                pos, RosyGround.ROSY_GRASS.get().defaultBlockState());
                        overworld.setBlockAndUpdate(pos.above(), Blocks.POPPY.defaultBlockState());
                    }
                }
            }
            ItemEntity item = new ItemEntity(
                    overworld,
                    pool.getX() + 0.5D,
                    pool.getY() + 0.5D,
                    pool.getZ() + 0.5D,
                    new ItemStack(Materials.ENCASED_DUST.get()));
            PortalBlock.tryIgnite(overworld, pool, item);
            helper.assertTrue(
                    overworld.getBlockState(pool).is(UnstableLiquid.BLOCK.get()),
                    "The overworld water pool must open a portal");
            prepareArrivalGroundAt(chrono, chronoBase);

            TestPlayer first = new TestPlayer(overworld);
            first.setPos(pool.getX() + 0.5D, pool.getY() + 0.5D, pool.getZ() + 0.5D);
            BlockPos.MutableBlockPos touched = new BlockPos.MutableBlockPos(pool.getX(), pool.getY(), pool.getZ());
            overworld.getBlockState(pool).entityInside(overworld, touched, first);
            touched.set(pool.getX() + 100, pool.getY(), pool.getZ() + 100);
            helper.assertTrue(
                    first.teleports == 1 && first.destination == chrono,
                    "The first entry must create and bind a chrono arrival gate");

            chrono.blockWrites = 0;
            TestPlayer second = new TestPlayer(overworld);
            second.setPos(pool.getX() + 0.5D, pool.getY() + 0.5D, pool.getZ() + 0.5D);
            overworld.getBlockState(pool).entityInside(overworld, pool, second);
            helper.assertTrue(
                    second.teleports == 1 && second.destination == chrono,
                    "The second entry must use the bound arrival gate");
            helper.assertTrue(chrono.blockWrites == 0, "A bound arrival gate must not be rebuilt");

            TestPlayer back = new TestPlayer(chrono);
            back.setPos(chronoBase.getX() + 0.5D, chronoBase.getY() + 0.5D, chronoBase.getZ() + 0.5D);
            chrono.getBlockState(chronoBase).entityInside(chrono, chronoBase, back);
            helper.assertTrue(
                    back.teleports == 1 && back.destination == overworld,
                    "Returning must use the bound overworld portal");
            helper.assertTrue(
                    back.landing != null
                            && back.landing.y == pool.getY() + 1D
                            && back.landing.distanceToSqr(Vec3.atBottomCenterOf(pool)) < 16.0D,
                    "Returning must land at the original overworld portal, got " + back.landing);
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void arrivalGateIgnoresCaveBelowTheSurface(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            BlockPos base = CURRENT.below(2);
            prepareArrivalGroundAt(chrono, base);
            BlockPos cave = new BlockPos(CURRENT.getX(), 32, CURRENT.getZ());
            for (int dx = -1; dx <= 2; dx++) {
                for (int dz = -1; dz <= 2; dz++) {
                    chrono.setBlockAndUpdate(cave.offset(dx, 0, dz), Blocks.STONE.defaultBlockState());
                    for (int dy = 1; dy <= 5; dy++) {
                        chrono.setBlockAndUpdate(cave.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
                    }
                }
            }
            TestPlayer player = new TestPlayer(overworld);
            player.setPos(CURRENT.getX() + 0.25D, CURRENT.getY() + 0.75D, CURRENT.getZ() + 0.75D);
            PortalTeleporter.teleportEntity(player);
            assertArrivalGate(helper, chrono, base);
            assertOnGrassRing(helper, chrono, player, base);
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void arrivalGateAvoidsOceanSurface(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            BlockPos base = CURRENT.below(2);
            BlockState portal = UnstableLiquid.BLOCK.get().defaultBlockState();
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    BlockPos pos = base.offset(dx, 0, dz);
                    chrono.setBlockAndUpdate(pos, portal);
                    chrono.setBlockAndUpdate(
                            pos.below(), RosyGround.ROSY_DIRT.get().defaultBlockState());
                }
            }
            BlockState grass = RosyGround.ROSY_GRASS.get().defaultBlockState();
            // 旧版在海面上留下的到达门：池边下方的海水会让它不再被当作可复用的门
            for (int dx = -1; dx <= 2; dx++) {
                for (int dz = -1; dz <= 2; dz++) {
                    BlockPos pos = base.offset(dx, 0, dz);
                    boolean interior = dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1;
                    chrono.setBlockAndUpdate(pos, interior ? portal : grass);
                    if (!interior) {
                        chrono.setBlockAndUpdate(pos.below(), portal);
                    }
                }
            }
            for (int dx = 10; dx <= 14; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos pos = base.offset(dx, 0, dz);
                    chrono.setBlockAndUpdate(pos, grass);
                    chrono.setBlockAndUpdate(
                            pos.below(), RosyGround.ROSY_DIRT.get().defaultBlockState());
                }
            }
            TestPlayer player = new TestPlayer(overworld);
            player.setPos(CURRENT.getX() + 0.25D, CURRENT.getY() + 0.75D, CURRENT.getZ() + 0.75D);
            PortalTeleporter.teleportEntity(player);
            helper.assertTrue(
                    player.teleports == 1 && player.destination == chrono,
                    "The arrival must still find the land beside the ocean");
            helper.assertTrue(
                    chrono.getBlockState(base).is(UnstableLiquid.BLOCK.get()),
                    "The arrival gate must not be built on the ocean column at the origin");
            helper.assertTrue(
                    player.landing != null
                            && player.landing.y == base.getY() + 1D
                            && BlockPos.containing(player.landing).getX() >= base.getX() + 8,
                    "The arrival gate must stand on the nearby land, got " + player.landing);
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void arrivalGateLoadsTargetChunkBeforeReadingHeightmap(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            helper.assertTrue(
                    chrono.getChunkSource().getChunkNow(CURRENT.getX() >> 4, CURRENT.getZ() >> 4) == null,
                    "The target chunk must start unloaded");
            TestPlayer player = new TestPlayer(overworld);
            player.setPos(CURRENT.getX() + 0.25D, CURRENT.getY() + 0.75D, CURRENT.getZ() + 0.75D);
            PortalTeleporter.teleportEntity(player);
            helper.assertTrue(
                    player.teleports == 1 && player.destination == chrono,
                    "The arrival must still enter the chrono dimension");
            helper.assertTrue(
                    chrono.unloadedHeightQueries == 0,
                    "Heightmaps must not be read from unloaded target chunks, got " + chrono.unloadedHeightQueries);
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void arrivalGateFallsBackToSolidPlatformOverOcean(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            BlockPos base = CURRENT.below(2);
            BlockState portal = UnstableLiquid.BLOCK.get().defaultBlockState();
            for (int dx = -64; dx <= 64; dx++) {
                for (int dz = -64; dz <= 64; dz++) {
                    chrono.setBlockAndUpdate(base.offset(dx, 0, dz), portal);
                }
            }
            TestPlayer player = new TestPlayer(overworld);
            player.setPos(CURRENT.getX() + 0.25D, CURRENT.getY() + 0.75D, CURRENT.getZ() + 0.75D);
            PortalTeleporter.teleportEntity(player);
            helper.assertTrue(
                    player.teleports == 1 && player.destination == chrono,
                    "Teleport must succeed even when no land is available");
            BlockPos feet = BlockPos.containing(player.landing);
            helper.assertTrue(
                    chrono.getBlockState(feet.below()).is(RosyGround.ROSY_GRASS.get()),
                    "The fallback landing must be on the gate ring");
            helper.assertTrue(
                    chrono.getBlockState(feet.below(2)).getFluidState().isEmpty(),
                    "The gate must stand on the solid foundation, not on fluid");
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void arrivingReusesGateAtSectionTop(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            BlockPos base = CURRENT.below(1);
            prepareArrivalGroundAt(chrono, base);
            TestPlayer first = new TestPlayer(overworld);
            first.setPos(CURRENT.getX() + 0.25D, CURRENT.getY() + 0.75D, CURRENT.getZ() + 0.75D);
            PortalTeleporter.teleportEntity(first);
            assertArrivalGate(helper, chrono, base);
            assertOnGrassRing(helper, chrono, first, base);

            // 地表压在小节顶格（y=63）时，扫描必须仍能找到这座门；否则会反复重建并挪位
            TestPlayer second = new TestPlayer(overworld);
            second.setPos(CURRENT.getX() + 0.25D, CURRENT.getY() + 0.75D, CURRENT.getZ() + 0.75D);
            chrono.blockWrites = 0;
            PortalTeleporter.teleportEntity(second);
            helper.assertTrue(
                    second.teleports == 1 && second.destination == chrono,
                    "The second arrival must enter the chrono dimension");
            helper.assertTrue(chrono.blockWrites == 0, "An existing arrival gate at section top must be reused");
            assertArrivalGate(helper, chrono, base);
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void arrivalPortalIsBuiltBesideTerrainUnstableLiquid(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            TestPlayer player = new TestPlayer(overworld);
            player.setPos(CURRENT.getX() + 0.25D, CURRENT.getY() + 0.75D, CURRENT.getZ() + 0.75D);
            BlockPos base = CURRENT.below(2);
            prepareArrivalGroundAt(chrono, base);
            // 晨昏线的天然液体就是不稳定液体：在门位旁放一片超过水池上限、有地基和可种植池边的液体，
            // 它不能把到达门误认成已有门池
            fillTerrainUnstableLiquid(chrono, base, base.offset(-8, 0, 0));
            PortalTeleporter.teleportEntity(player);
            assertArrivalGate(helper, chrono, base);
            assertOnGrassRing(helper, chrono, player, base);
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void nonPlayerReturnsAtCurrentCoordinates(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            ArmorStand entity = new ArmorStand(chrono, CURRENT.getX() + 0.25D, CURRENT.getY(), CURRENT.getZ() + 0.75D);
            prepareLanding(overworld, CURRENT);
            try {
                PortalTeleporter.teleportEntity(entity);
                var arrived = overworld.getEntity(entity.getUUID());
                helper.assertTrue(
                        arrived != null && arrived.position().equals(Vec3.atBottomCenterOf(CURRENT)),
                        "A non-player must return to the overworld at its current coordinates");
                helper.assertTrue(
                        overworld.heightQueries == 1 && overworld.blockWrites == 0,
                        "A non-player return must search once without building an arrival portal");
            } finally {
                var arrived = overworld.getEntity(entity.getUUID());
                if (arrived != null) {
                    arrived.discard();
                }
                entity.discard();
            }
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void managementCommandKeepsDirectLandingContract(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            TestPlayer player = returningPlayer(overworld);
            var line = ChronoLineState.serverLine();
            BlockPos landing = BlockPos.containing(line.originX(), 64, line.originZ());
            prepareLanding(chrono, landing);
            PortalState before = player.getData(AttachmentRegistry.PORTAL_STATE);
            try {
                int result = overworld
                        .getServer()
                        .getCommands()
                        .getDispatcher()
                        .execute("ddt tp 0", player.createCommandSourceStack().withPermission(2));
                helper.assertTrue(result == 1, "The management command must succeed");
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                throw new AssertionError("The management command must remain callable", e);
            }
            assertLanding(helper, player, chrono, landing);
            helper.assertTrue(
                    player.getData(AttachmentRegistry.PORTAL_STATE).equals(before),
                    "The management command must not overwrite the portal return record");
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void specialPortalsSelectAndReuseTheirOwnExits(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            var tfKey = TFDimension.DIMENSION_KEY;
            var server = chrono.getServer();
            var levels = server.forgeGetWorldMap();
            try (var storage = LevelStorageSource.createDefault(Files.createTempDirectory("ddt-route-test"))
                            .createAccess("routes");
                    var twilight = new TrackingLevel(overworld, storage, tfKey);
                    var nether = new TrackingLevel(overworld, storage, Level.NETHER)) {
                var oldTf = levels.put(tfKey, twilight);
                var oldNether = levels.put(Level.NETHER, nether);
                server.markWorldsDirty();
                try {
                    var pool = new BlockPos(-64, 64, -64);
                    var builder = new ServerPlayer(
                            server,
                            twilight,
                            new GameProfile(UUID.randomUUID(), "gate-builder"),
                            ClientInformation.createDefault());
                    var routes = server.getAdvancements().get(DawnDuskTerminal.id("routes"));
                    helper.assertTrue(routes != null, "应加载维度交通进度。");
                    var progress = builder.getAdvancements().getOrStartProgress(routes);
                    for (var side : List.of(twilight, chrono)) {
                        var catalyst = side == twilight ? Materials.ENCASED_DUST.get() : Items.DIAMOND;
                        buildFlowerPool(side, pool);
                        var item = new ItemEntity(side, pool.getX(), pool.getY(), pool.getZ(), new ItemStack(catalyst));
                        builder.setServerLevel(side);
                        item.setThrower(builder);
                        if (side == chrono) {
                            helper.assertFalse(
                                    TFBlocks.TWILIGHT_PORTAL
                                            .get()
                                            .tryToCreatePortal(side, pool, item, new TestPlayer(side)),
                                    "TF must leave the DDT diamond for the DDT gate");
                        }
                        PortalBlock.tryIgnite(side, pool, item);
                        helper.assertTrue(
                                item.isRemoved() && side.getBlockState(pool).is(TwilightPoolPortal.BLOCK.get()),
                                "The local catalyst must open the twilight pool");
                        helper.assertTrue(
                                side == chrono
                                        ? progress.getCriterion("twilight").isDone()
                                        : !progress.hasProgress(),
                                "只有在晨昏线一侧亲自开通线路才计入进度。");
                    }
                    var traveler = touchGate(helper, twilight, pool, chrono);
                    helper.assertTrue(
                            traveler.landing.distanceToSqr(Vec3.atCenterOf(pool)) < 16,
                            "The existing DDT pool must be reused");
                    touchGate(helper, chrono, pool, twilight);
                    var natural = pool.offset(8, 0, 0);
                    for (int x = 0; x < 2; x++)
                        for (int z = 0; z < 2; z++)
                            chrono.setBlockAndUpdate(
                                    natural.offset(x, 0, z),
                                    UnstableLiquid.BLOCK.get().defaultBlockState());
                    touchGate(helper, chrono, natural, overworld);
                    var homePool = pool.north(8);
                    buildFlowerPool(chrono, homePool);
                    var dust = new ItemEntity(
                            chrono,
                            homePool.getX(),
                            homePool.getY(),
                            homePool.getZ(),
                            new ItemStack(Materials.ENCASED_DUST.get()));
                    dust.setThrower(builder);
                    PortalBlock.tryIgnite(chrono, homePool, dust);
                    helper.assertTrue(
                            progress.getCriterion("overworld").isDone() && !progress.isDone(), "开通两条水池线路后仍须开通下界线路。");

                    var remotePool = pool.offset(64, 100, 0);
                    for (int x = -6; x <= 6; x++) {
                        for (int z = -6; z <= 6; z++) {
                            var p = remotePool.offset(x, 0, z);
                            twilight.setBlockAndUpdate(p.below(97), Blocks.DIRT.defaultBlockState());
                            twilight.setBlockAndUpdate(p.below(96), Blocks.GRASS_BLOCK.defaultBlockState());
                            twilight.setBlockAndUpdate(p.below(95), Blocks.SNOW.defaultBlockState());
                        }
                    }
                    for (int x = -1; x <= 2; x++) {
                        for (int z = -1; z <= 2; z++) {
                            var p = remotePool.offset(x, 0, z);
                            chrono.setBlockAndUpdate(p.below(), Blocks.STONE.defaultBlockState());
                            chrono.setBlockAndUpdate(
                                    p,
                                    (x >= 0 && x < 2 && z >= 0 && z < 2
                                                    ? TwilightPoolPortal.BLOCK.get()
                                                    : Blocks.GRASS_BLOCK)
                                            .defaultBlockState());
                            boolean interior = x >= 0 && x < 2 && z >= 0 && z < 2;
                            BlockPos buried = p.below(101);
                            twilight.setBlockAndUpdate(buried.below(), Blocks.DIRT.defaultBlockState());
                            twilight.setBlockAndUpdate(
                                    buried,
                                    (interior ? TwilightPoolPortal.BLOCK.get() : Blocks.GRASS_BLOCK)
                                            .defaultBlockState());
                            if (interior)
                                twilight.setBlockAndUpdate(
                                        p, TwilightPoolPortal.BLOCK.get().defaultBlockState());
                        }
                    }
                    var grounded = touchGate(helper, chrono, remotePool, twilight);
                    helper.assertTrue(
                            grounded.landing.y == 69,
                            "A high DDT gate must land at the Twilight surface, got " + grounded.landing);
                    BlockPos feet = BlockPos.containing(grounded.landing);
                    BlockPos exitPool = feet.north().below();
                    BlockPos rim = feet.below();
                    helper.assertTrue(
                            twilight.getBlockState(exitPool).is(TwilightPoolPortal.BLOCK.get())
                                    && twilight.getBlockState(rim).is(Blocks.GRASS_BLOCK)
                                    && twilight.getBlockState(exitPool.below()).is(Blocks.DIRT),
                            "A generated portal must have a bank and solid floor");
                    helper.assertTrue(
                            twilight.getBlockState(feet).is(Blocks.SNOW)
                                    && twilight.getBlockState(rim)
                                            .getValue(net.minecraft.world.level.block.SnowyDirtBlock.SNOWY),
                            "Snow and snowy grass must be preserved beside the generated pool");
                    twilight.setBlockAndUpdate(rim, Blocks.AIR.defaultBlockState());
                    var blocked = new TestPlayer(twilight);
                    blocked.setPos(Vec3.atCenterOf(exitPool));
                    twilight.getBlockState(exitPool).entityInside(twilight, exitPool, blocked);
                    helper.assertTrue(blocked.destination == null, "A broken bank must immediately disable travel");
                    twilight.getBlockState(exitPool).tick(twilight, exitPool, twilight.getRandom());
                    helper.assertTrue(
                            twilight.getBlockState(exitPool).isAir(), "The invalid pool must disappear on update");

                    var frame = new BlockPos(80, 64, 80);
                    helper.assertTrue(
                            igniteFrame(chrono, frame, Blocks.OBSIDIAN, ChaosStone.CHAOS_STONE.get(), builder),
                            "Flint and steel must ignite the frame in DDT");
                    helper.assertTrue(progress.isDone(), "亲自开通全部三条线路后应完成维度交通进度。");
                    var vanilla = new BlockPos(10, 64, 10);
                    helper.assertFalse(
                            igniteFrame(nether, vanilla, Blocks.OBSIDIAN, Blocks.OBSIDIAN),
                            "Nether ignition must remain available to vanilla");
                    for (int x = 0; x < 2; x++)
                        for (int y = 0; y < 3; y++)
                            nether.setBlock(vanilla.offset(x, y, 0), Blocks.NETHER_PORTAL.defaultBlockState(), 2);
                    var first = touchGate(helper, chrono, frame, nether);
                    var exit = BlockPos.containing(first.landing).north();
                    helper.assertTrue(
                            nether.getBlockState(exit).is(NetherGate.BLOCK.get()),
                            "The generated portal must have the DDT route");
                    helper.assertTrue(
                            Math.abs(exit.getX() - 10) <= 14 && Math.abs(exit.getZ() - 10) <= 14 && exit.getY() < 128,
                            "The exit must use Nether scale below the roof");
                    helper.assertTrue(
                            nether.getBlockState(vanilla).is(Blocks.NETHER_PORTAL), "The vanilla portal must survive");
                    var back = touchGate(helper, nether, exit, chrono);
                    helper.assertTrue(
                            back.landing.distanceToSqr(Vec3.atCenterOf(frame)) < 20,
                            "The original DDT frame must be reused");
                    var bottom = frame.below();
                    chrono.setBlockAndUpdate(bottom, Blocks.OBSIDIAN.defaultBlockState());
                    chrono.setBlockAndUpdate(
                            bottom, ChaosStone.CHAOS_STONE.get().defaultBlockState());
                    helper.assertTrue(
                            chrono.getBlockState(frame).is(NetherGate.BLOCK.get()),
                            "A chaos stone frame block must keep the portal active after a neighbor update");
                    chrono.setBlockAndUpdate(bottom, Blocks.AIR.defaultBlockState());
                    helper.assertTrue(
                            chrono.getBlockState(frame).isAir(), "Breaking the frame must extinguish the portal");
                } finally {
                    if (oldTf == null) levels.remove(tfKey);
                    else levels.put(tfKey, oldTf);
                    if (oldNether == null) levels.remove(Level.NETHER);
                    else levels.put(Level.NETHER, oldNether);
                    server.markWorldsDirty();
                }
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void chaosStoneFrameWorksInChrono(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            BlockPos origin = new BlockPos(48, 64, 48);
            Block chaosStone = ChaosStone.CHAOS_STONE.get();
            helper.assertTrue(
                    igniteFrame(chrono, origin, chaosStone, chaosStone),
                    "A frame made entirely of chaos stone must ignite");
            helper.assertTrue(
                    chrono.getBlockState(origin).is(NetherGate.BLOCK.get()),
                    "Ignition must create the DDT nether gate");
            igniteFrame(overworld, origin, chaosStone, chaosStone);
            helper.assertTrue(
                    net.minecraft.world.level.portal.PortalShape.findEmptyPortalShape(
                                    overworld, origin, Direction.Axis.X)
                            .isEmpty(),
                    "Vanilla portal validation outside DDT must reject chaos stone");
        });
        helper.succeed();
    }

    private static boolean igniteFrame(ServerLevel level, BlockPos origin, Block primary, Block alternate) {
        return igniteFrame(level, origin, primary, alternate, new TestPlayer(level));
    }

    private static void buildFlowerPool(ServerLevel level, BlockPos pool) {
        for (int x = -1; x <= 2; x++) {
            for (int z = -1; z <= 2; z++) {
                var p = pool.offset(x, 0, z);
                level.setBlockAndUpdate(p.below(), Blocks.STONE.defaultBlockState());
                if (x >= 0 && x < 2 && z >= 0 && z < 2) {
                    level.setBlockAndUpdate(p, Blocks.WATER.defaultBlockState());
                } else {
                    level.setBlockAndUpdate(p, Blocks.GRASS_BLOCK.defaultBlockState());
                    level.setBlockAndUpdate(p.above(), Blocks.POPPY.defaultBlockState());
                }
            }
        }
    }

    private static boolean igniteFrame(
            ServerLevel level, BlockPos origin, Block primary, Block alternate, ServerPlayer player) {
        for (int x = -1; x <= 2; x++)
            for (int y = -1; y <= 3; y++) {
                if (x == -1 || x == 2 || y == -1 || y == 3)
                    level.setBlockAndUpdate(
                            origin.offset(x, y, 0), ((x + y) % 2 == 0 ? primary : alternate).defaultBlockState());
            }
        level.setBlockAndUpdate(origin.south().below(), Blocks.STONE.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
        var hit = new BlockHitResult(Vec3.atCenterOf(origin.below()), Direction.UP, origin.below(), false);
        var event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, origin.below(), hit);
        NetherGateBlock.ignite(event);
        return event.isCanceled();
    }

    private static TestPlayer touchGate(
            GameTestHelper helper, ServerLevel source, BlockPos gate, ServerLevel expected) {
        var player = new TestPlayer(source);
        player.setPos(Vec3.atCenterOf(gate));
        source.getBlockState(gate).entityInside(source, gate, player);
        helper.assertTrue(
                player.destination == expected,
                "Gate at " + gate + " must lead to " + expected.dimension() + ": " + player.message);
        return player;
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    @SuppressWarnings("deprecation")
    public static void buildsExitInGeneratedTwilightTerrain(GameTestHelper helper) {
        withWorlds(helper, (overworld, chrono) -> {
            var server = chrono.getServer();
            var levels = server.forgeGetWorldMap();
            try (var input = TFDimension.class.getResourceAsStream(
                            "/data/twilightforest/dimension/twilight_forest.json");
                    var reader = new InputStreamReader(input, StandardCharsets.UTF_8);
                    var storage = LevelStorageSource.createDefault(Files.createTempDirectory("ddt-generated-twilight"))
                            .createAccess("routes")) {
                var stem = LevelStem.CODEC
                        .parse(
                                RegistryOps.create(JsonOps.INSTANCE, server.registryAccess()),
                                JsonParser.parseReader(reader))
                        .getOrThrow();
                try (var twilight = new TrackingLevel(overworld, storage, TFDimension.DIMENSION_KEY, stem)) {
                    var previous = levels.put(TFDimension.DIMENSION_KEY, twilight);
                    server.markWorldsDirty();
                    try {
                        BlockPos pool = new BlockPos(16, 200, 16);
                        BlockState portal = TwilightPoolPortal.BLOCK.get().defaultBlockState();
                        helper.assertTrue(
                                portal.skipRendering(portal, Direction.EAST), "Adjacent pool faces must be culled");
                        for (int x = -1; x <= 2; x++) {
                            for (int z = -1; z <= 2; z++) {
                                BlockPos pos = pool.offset(x, 0, z);
                                chrono.setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
                                chrono.setBlockAndUpdate(
                                        pos,
                                        x >= 0 && x < 2 && z >= 0 && z < 2
                                                ? portal
                                                : Blocks.GRASS_BLOCK.defaultBlockState());
                            }
                        }
                        var traveler = touchGate(helper, chrono, pool, twilight);
                        BlockPos feet = BlockPos.containing(traveler.landing);
                        helper.assertTrue(
                                feet.getY() < pool.getY()
                                        && twilight.getBlockState(feet.north().below())
                                                .is(portal.getBlock()),
                                "The generated forest must have a ground-level DDT return pool");
                        touchGate(helper, twilight, feet.north().below(), chrono);
                    } finally {
                        if (previous == null) levels.remove(TFDimension.DIMENSION_KEY);
                        else levels.put(TFDimension.DIMENSION_KEY, previous);
                        server.markWorldsDirty();
                    }
                }
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        });
        helper.succeed();
    }

    private static TestPlayer returningPlayer(ServerLevel level) {
        TestPlayer player = new TestPlayer(level);
        player.setPos(CURRENT.getX() + 0.25D, CURRENT.getY(), CURRENT.getZ() + 0.75D);
        player.setData(
                AttachmentRegistry.PORTAL_STATE,
                new PortalState(Level.OVERWORLD.location().toString(), -32.25D, 64.75D, -48.25D));
        return player;
    }

    private static void prepareLanding(TrackingLevel level, BlockPos feet) {
        level.setBlockAndUpdate(feet.below(), Blocks.STONE.defaultBlockState());
        level.heightQueries = 0;
        level.blockWrites = 0;
        level.requestedChunks.clear();
        level.queriedColumns.clear();
    }

    /** 到达门选点要求 4 乘 4 的地面全是土类方块，因此在门位脚下铺一块 5 乘 5 的霞草 */
    private static void prepareArrivalGroundAt(TrackingLevel level, BlockPos base) {
        BlockState grass = RosyGround.ROSY_GRASS.get().defaultBlockState();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlockAndUpdate(base.offset(dx, 0, dz), grass);
            }
        }
        level.heightQueries = 0;
        level.blockWrites = 0;
        level.requestedChunks.clear();
        level.queriedColumns.clear();
    }

    /**
     * 在门位旁铺一片 9 乘 9 的不稳定液体，池底为霞土、池边为霞草。
     * 池内 81 格超过 {@code MAX_WATER} 的 64 格，且地基与池边都合格，因此唯一让
     * {@code isUsablePool} 拒绝它的理由就是水池上限
     */
    private static void fillTerrainUnstableLiquid(TrackingLevel level, BlockPos base, BlockPos centre) {
        BlockState grass = RosyGround.ROSY_GRASS.get().defaultBlockState();
        BlockState dirt = RosyGround.ROSY_DIRT.get().defaultBlockState();
        BlockState portal = UnstableLiquid.BLOCK.get().defaultBlockState();
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                boolean pool = dx >= -4 && dx <= 4 && dz >= -4 && dz <= 4;
                BlockPos floor = centre.offset(dx, 0, dz);
                level.setBlockAndUpdate(floor, pool ? portal : grass);
                level.setBlockAndUpdate(floor.below(), dirt);
            }
        }
    }

    /** 照暮色森林 TFTeleporter.makePortalAt 的结构逐格检查到达门 */
    private static void assertArrivalGate(GameTestHelper helper, TrackingLevel level, BlockPos base) {
        for (int dx = -1; dx <= 2; dx++) {
            for (int dz = -1; dz <= 2; dz++) {
                boolean pool = dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1;
                BlockPos floor = base.offset(dx, 0, dz);
                if (pool) {
                    helper.assertTrue(
                            level.getBlockState(floor).is(UnstableLiquid.BLOCK.get())
                                    && PortalShape.isCompletePortalPart(level, floor),
                            "The arrival gate must be a complete 2 by 2 portal at " + floor);
                    helper.assertTrue(
                            level.getBlockState(floor.below()).is(RosyGround.ROSY_DIRT.get()),
                            "The portal must have a soil floor beneath it at " + floor.below());
                } else {
                    helper.assertTrue(
                            level.getBlockState(floor).is(RosyGround.ROSY_GRASS.get()),
                            "The gate ring must be rosy grass at " + floor);
                    BlockState above = level.getBlockState(floor.above());
                    helper.assertTrue(
                            above.isAir() || PortalShape.isPlant(above),
                            "The ring top must be air or a natural decoration at " + floor.above() + ", got " + above);
                }
                for (int dy = 1; dy <= 5; dy++) {
                    if (!pool && dy == 1) {
                        continue;
                    }
                    BlockPos cleared = base.offset(dx, dy, dz);
                    helper.assertTrue(level.getBlockState(cleared).isAir(), "The gate must clear " + cleared);
                }
            }
        }
    }

    private static void assertOnGrassRing(
            GameTestHelper helper, TrackingLevel level, TestPlayer player, BlockPos base) {
        BlockPos feet = BlockPos.containing(player.landing);
        helper.assertTrue(
                player.landing.y == base.getY() + 1,
                "The landing must be one block above the gate layer, got " + player.landing);
        int dx = feet.getX() - base.getX();
        int dz = feet.getZ() - base.getZ();
        boolean ring = dx >= -1 && dx <= 2 && dz >= -1 && dz <= 2 && !(dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1);
        helper.assertTrue(
                ring && level.getBlockState(feet.below()).is(RosyGround.ROSY_GRASS.get()),
                "The landing must stand on the grass ring, got " + player.landing);
    }

    private static void assertLanding(GameTestHelper helper, TestPlayer player, TrackingLevel level, BlockPos feet) {
        helper.assertTrue(
                player.teleports == 1 && player.destination == level,
                "The entity must teleport once to the final target dimension");
        helper.assertTrue(
                Vec3.atBottomCenterOf(feet).equals(player.landing),
                "The landing must use the selected origin, including negative-coordinate flooring");
        helper.assertTrue(level.heightQueries == 1, "A safe final column must be searched exactly once");
        helper.assertTrue(level.blockWrites == 0, "A safe return or management command must not modify terrain");
        helper.assertTrue(
                level.requestedChunks.equals(Set.of(new ChunkPos(feet).toLong())),
                "Only the final landing chunk may be accessed");
    }

    static void withChronoLevel(GameTestHelper helper, Consumer<ServerLevel> test) {
        withWorlds(helper, (overworld, chrono) -> test.accept(chrono));
    }

    static void withGeneratedChronoLevel(GameTestHelper helper, Consumer<ServerLevel> test) {
        try (var input = DawnDuskTerminal.class.getResourceAsStream("/data/dawnduskterminal/dimension/chrono.json");
                var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            var stem = LevelStem.CODEC
                    .parse(
                            RegistryOps.create(
                                    JsonOps.INSTANCE, helper.getLevel().registryAccess()),
                            JsonParser.parseReader(reader))
                    .getOrThrow();
            withWorlds(helper, stem, (overworld, chrono) -> test.accept(chrono));
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static void withWorlds(GameTestHelper helper, BiConsumer<TrackingLevel, TrackingLevel> test) {
        var level = helper.getLevel();
        withWorlds(
                helper,
                new LevelStem(
                        level.dimensionTypeRegistration(),
                        level.getChunkSource().getGenerator()),
                test);
    }

    @SuppressWarnings("deprecation")
    private static void withWorlds(
            GameTestHelper helper, LevelStem stem, BiConsumer<TrackingLevel, TrackingLevel> test) {
        ServerLevel original = helper.getLevel();
        MinecraftServer server = original.getServer();
        // 独立目录保留供诊断使用；只临时替换服务器维度映射，不修改原世界或删除区块文件。
        try (var storage = LevelStorageSource.createDefault(Files.createTempDirectory("ddt-r01-worlds-"))
                        .createAccess("portal");
                var overworld = new TrackingLevel(original, storage, Level.OVERWORLD);
                var chrono = new TrackingLevel(original, storage, DimensionRegistry.CHRONO, stem)) {
            var levels = server.forgeGetWorldMap();
            ServerLevel previousOverworld = levels.put(Level.OVERWORLD, overworld);
            ServerLevel previousChrono = levels.put(DimensionRegistry.CHRONO, chrono);
            server.markWorldsDirty();
            try {
                test.accept(overworld, chrono);
            } finally {
                levels.put(Level.OVERWORLD, previousOverworld);
                if (previousChrono == null) {
                    levels.remove(DimensionRegistry.CHRONO);
                } else {
                    levels.put(DimensionRegistry.CHRONO, previousChrono);
                }
                server.markWorldsDirty();
            }
        } catch (IOException e) {
            throw new AssertionError("Isolated portal test worlds must open and close successfully", e);
        }
    }

    private static final class TestPlayer extends FakePlayer {
        private ServerLevel destination;
        private String message;
        private Vec3 landing;
        private int teleports;

        private TestPlayer(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "portal-test"));
        }

        @Override
        public void displayClientMessage(net.minecraft.network.chat.Component component, boolean overlay) {
            message = component.getString();
        }

        // 仅截获最终传送，不将模拟玩家加入服务器玩家列表；非玩家用例另行验证实际跨维度传送。
        @Override
        public boolean teleportTo(
                ServerLevel level,
                double x,
                double y,
                double z,
                Set<RelativeMovement> relative,
                float yaw,
                float pitch) {
            teleportTo(level, x, y, z, yaw, pitch);
            return true;
        }

        @Override
        public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
            destination = level;
            landing = new Vec3(x, y, z);
            teleports++;
        }
    }

    private static final class TrackingLevel extends ServerLevel {
        private int heightQueries;
        private int unloadedHeightQueries;
        private int blockWrites;
        private final Set<Long> requestedChunks = new HashSet<>();
        private final Set<Long> queriedColumns = new HashSet<>();

        private TrackingLevel(
                ServerLevel original,
                LevelStorageSource.LevelStorageAccess storage,
                net.minecraft.resources.ResourceKey<Level> dimension) {
            this(
                    original,
                    storage,
                    dimension,
                    new LevelStem(
                            original.dimensionTypeRegistration(),
                            original.getChunkSource().getGenerator()));
        }

        private TrackingLevel(
                ServerLevel original,
                LevelStorageSource.LevelStorageAccess storage,
                net.minecraft.resources.ResourceKey<Level> dimension,
                LevelStem stem) {
            super(
                    original.getServer(),
                    Util.backgroundExecutor(),
                    storage,
                    new DerivedLevelData(
                            original.getServer().getWorldData(),
                            original.getServer().getWorldData().overworldData()),
                    dimension,
                    stem,
                    LoggerChunkProgressListener.createCompleted(),
                    false,
                    0L,
                    List.of(),
                    false,
                    null);
        }

        @Override
        public LevelChunk getChunk(int x, int z) {
            if (requestedChunks != null) {
                requestedChunks.add(ChunkPos.asLong(x, z));
            }
            return super.getChunk(x, z);
        }

        @Override
        public int getHeight(Heightmap.Types type, int x, int z) {
            if (!hasChunk(x >> 4, z >> 4)) {
                unloadedHeightQueries++;
            }
            heightQueries++;
            if (queriedColumns != null) {
                queriedColumns.add(ChunkPos.asLong(x, z));
            }
            return super.getHeight(type, x, z);
        }

        @Override
        public boolean setBlock(BlockPos pos, BlockState state, int flags, int recursionLeft) {
            blockWrites++;
            return super.setBlock(pos, state, flags, recursionLeft);
        }
    }
}
