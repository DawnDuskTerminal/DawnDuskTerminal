package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.portal.content.TwilightPoolPortal;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.Map;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class TwilightPoolExitTests {
    private TwilightPoolExitTests() {}

    @GameTest(template = "ddt_empty", batch = "portal_teleporter", skyAccess = true)
    public static void fallbackPoolPreservesProtectedSite(GameTestHelper helper) throws ReflectiveOperationException {
        var level = helper.getLevel();
        var fallback = Class.forName("com.dawnduskterminal.modules.portal.logic.RouteExit")
                .getDeclaredMethod("buildFallbackSurfacePool", ServerLevel.class, BlockPos.class, LivingEntity.class);
        fallback.setAccessible(true);
        BlockPos origin = helper.absolutePos(new BlockPos(7, 6, 7));
        level.setBlockAndUpdate(origin, Blocks.STONE.defaultBlockState());
        BlockPos protectedCell = origin.offset(2, -1, 2);
        level.setBlockAndUpdate(protectedCell, Blocks.SHULKER_BOX.defaultBlockState());
        var before = snapshot(level, origin.offset(-1, -1, -1), origin.offset(2, 4, 2));
        var traveler = new ArmorStand(EntityType.ARMOR_STAND, level);
        helper.assertTrue(fallback.invoke(null, level, origin, traveler) == null, "A protected pool must be rejected");
        assertUnchanged(helper, before);
        level.setBlockAndUpdate(protectedCell, Blocks.STONE.defaultBlockState());
        helper.assertTrue(fallback.invoke(null, level, origin, traveler) != null, "The unprotected pool must be built");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "portal_teleporter")
    public static void fallbackGatePreservesBedrockSite(GameTestHelper helper) throws ReflectiveOperationException {
        var level = helper.getLevel();
        var fallback = Class.forName("com.dawnduskterminal.modules.portal.logic.RouteExit")
                .getDeclaredMethod("buildFallbackNetherGate", ServerLevel.class, BlockPos.class, int.class, int.class);
        fallback.setAccessible(true);
        BlockPos feet = helper.absolutePos(new BlockPos(7, 6, 7));
        level.setBlockAndUpdate(feet.offset(-1, -1, -1), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(feet.offset(2, 4, 1), Blocks.BEDROCK.defaultBlockState());
        var before = snapshot(level, feet.offset(-1, -1, -1), feet.offset(2, 4, 1));
        helper.assertTrue(
                fallback.invoke(null, level, feet, feet.getY() - 3, feet.getY() + 5) == null,
                "A protected nether gate site must be rejected");
        assertUnchanged(helper, before);
        level.setBlockAndUpdate(feet.offset(2, 4, 1), Blocks.AIR.defaultBlockState());
        helper.assertTrue(
                fallback.invoke(null, level, feet, feet.getY() - 3, feet.getY() + 5) != null,
                "The unprotected nether gate must be built");
        helper.succeed();
    }

    private static Map<BlockPos, BlockState> snapshot(ServerLevel level, BlockPos min, BlockPos max) {
        Map<BlockPos, BlockState> states = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            states.put(pos.immutable(), level.getBlockState(pos));
        }
        return states;
    }

    private static void assertUnchanged(GameTestHelper helper, Map<BlockPos, BlockState> before) {
        before.forEach((pos, state) -> helper.assertTrue(
                helper.getLevel().getBlockState(pos).equals(state), "Protected exit site changed at " + pos));
    }

    // 测试场顶盖由不可破坏的屏障构成，不能用作安全平台的地基。
    @GameTest(template = "ddt_empty", batch = "portal_teleporter", skyAccess = true)
    public static void fallbackRequiresSafePoolEntrance(GameTestHelper helper) throws ReflectiveOperationException {
        var level = helper.getLevel();
        var fallback = Class.forName("com.dawnduskterminal.modules.portal.logic.RouteExit")
                .getDeclaredMethod("buildFallbackSurfacePool", ServerLevel.class, BlockPos.class, LivingEntity.class);
        fallback.setAccessible(true);
        var traveler = new ArmorStand(EntityType.ARMOR_STAND, level);
        BlockPos edge = level.getWorldBorder()
                .clampToBounds(0, 64, level.getWorldBorder().getMaxZ() - 1);
        helper.assertTrue(
                fallback.invoke(null, level, edge, traveler) == null, "The entire platform must fit inside the border");

        BlockPos column = helper.absolutePos(new BlockPos(7, 4, 7));
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
        BlockPos origin = column.atY(Math.max(column.getY(), surface));
        level.setBlockAndUpdate(origin, Blocks.STONE.defaultBlockState());
        BlockPos feet = origin.above().south(2);
        helper.assertTrue(
                fallback.invoke(null, level, origin, EntityType.RAVAGER.create(level)) == null,
                "An oversized traveler must not trigger construction");
        var boat = new Boat(level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        helper.assertTrue(level.addFreshEntity(boat), "The entrance must be occupied");
        try {
            helper.assertTrue(
                    fallback.invoke(null, level, origin, traveler) == null, "The boat must block the entrance");
            helper.assertTrue(level.getBlockState(origin).is(Blocks.STONE), "Rejected exits must not change terrain");
        } finally {
            boat.discard();
        }
        helper.assertTrue(
                fallback.invoke(null, level, origin, traveler) != null, "A safe fallback must remain available");
        helper.assertTrue(level.getBlockState(origin).is(TwilightPoolPortal.BLOCK.get()), "The pool must be built");
        helper.succeed();
    }
}
