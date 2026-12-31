package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.creature.ghast.GhastFruityEntity;
import com.dawnduskterminal.modules.creature.ghast.content.GhastFruity;
import com.dawnduskterminal.modules.experiment.e010.CageWander;
import com.dawnduskterminal.modules.experiment.e010.Experiment010Cages;
import com.dawnduskterminal.modules.experiment.e010.content.Experiment010;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFEntities;

import java.util.function.Supplier;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class Experiment010CaptureTests {
    private static final BlockPos CORNER = new BlockPos(12, 12, 12);

    private static void build(ServerLevel level, BlockPos min, int size) {
        var max = min.offset(size - 1, size - 1, size - 1);
        var state = Experiment010.BLOCK.get().defaultBlockState();
        for (var pos : BlockPos.betweenClosed(min, max)) {
            if (pos.getX() == min.getX()
                    || pos.getX() == max.getX()
                    || pos.getY() == min.getY()
                    || pos.getY() == max.getY()
                    || pos.getZ() == min.getZ()
                    || pos.getZ() == max.getZ()) {
                level.setBlock(pos, state, 2);
            }
        }
    }

    private static void center(Entity entity, Vec3 point) {
        entity.setPos(point.x, point.y - entity.getBbHeight() / 2, point.z);
        entity.setDeltaMovement(Vec3.ZERO);
    }

    private static void checkPanels(GameTestHelper helper, BlockPos min, boolean active) {
        var level = helper.getLevel();
        var bounds = net.minecraft.world.phys.AABB.encapsulatingFullBlocks(min, min.offset(2, 2, 2));
        int count = 0;
        for (var pos : BlockPos.betweenClosed(min, min.offset(2, 2, 2))) {
            var state = level.getBlockState(pos);
            if (!state.is(Experiment010.BLOCK.get())) continue;
            for (var face : Direction.values()) {
                boolean shown = state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(face));
                boolean exterior = !bounds.contains(Vec3.atCenterOf(pos.relative(face)));
                helper.assertTrue(shown == (active && exterior), "Wrong shell panel at " + pos + " on " + face);
                if (shown) count++;
            }
        }
        helper.assertTrue(count == (active ? 54 : 0), "Incorrect number of panels: " + count);
    }

    @GameTest(template = "ddt_large")
    public static void shellPanelsFollowAssemblyWithoutMobs(GameTestHelper helper) {
        var level = helper.getLevel();
        var min = helper.absolutePos(CORNER);
        build(level, min, 3);
        helper.runAfterDelay(2, () -> {
            checkPanels(helper, min, true);
            level.removeBlock(min, false);
        });
        helper.runAfterDelay(4, () -> {
            checkPanels(helper, min, false);
            level.setBlock(min, Experiment010.BLOCK.get().defaultBlockState(), 2);
        });
        helper.runAfterDelay(6, () -> {
            checkPanels(helper, min, true);
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_large")
    public static void allSixWallsAdmitButNeverReleaseGhasts(GameTestHelper helper) {
        var level = helper.getLevel();
        var min = helper.absolutePos(CORNER);
        build(level, min, 8);
        var middle = Vec3.atLowerCornerOf(min).add(4, 4, 4);
        Ghast ghast = EntityType.GHAST.create(level);
        for (var face : Direction.values()) {
            var outward = Vec3.atLowerCornerOf(face.getNormal());
            center(ghast, middle.add(outward.scale(6)));
            ghast.move(MoverType.SELF, outward.scale(-3));
            helper.assertFalse(Experiment010Cages.captured(ghast), "Only part of the body entered " + face);
            ghast.move(MoverType.SELF, outward.scale(-3));
            helper.assertTrue(Experiment010Cages.captured(ghast), "Could not enter from " + face);
            ghast.move(MoverType.SELF, outward.scale(10));
            helper.assertTrue(Experiment010Cages.captured(ghast), "Escaped through " + face);
            helper.assertTrue(
                    ghast.getBoundingBox().getCenter().distanceTo(middle.add(outward.scale(2))) < 1e-5,
                    "Movement stopped short of the outer boundary on " + face);
        }
        helper.assertTrue(EventHooks.checkMobDespawn(ghast), "Caged ghasts must not despawn");
        helper.assertFalse(ghast.isPersistenceRequired(), "Capture must not set permanent persistence");
        level.removeBlock(min, false);
        helper.assertFalse(Experiment010Cages.captured(ghast), "Missing corner must disable capture immediately");
        helper.assertFalse(EventHooks.checkMobDespawn(ghast), "Despawn immunity must end on break");
        level.setBlock(min, Experiment010.BLOCK.get().defaultBlockState(), 2);
        helper.assertTrue(Experiment010Cages.captured(ghast), "Corner repair must reactivate the cage");
        build(level, min.east(7), 8);
        center(ghast, middle);
        ghast.move(MoverType.SELF, new Vec3(8, 0, 0));
        helper.assertTrue(ghast.getX() <= middle.x + 2.00001, "Shared wall leaked into an adjacent cage");
        helper.succeed();
    }

    @GameTest(template = "ddt_large")
    public static void cageChecksSizeFamilyAndIntegrity(GameTestHelper helper) {
        var level = helper.getLevel();
        var min = helper.absolutePos(CORNER);
        build(level, min, 4);
        var wall = min.offset(0, 2, 2);
        var from = Vec3.atCenterOf(wall).add(-3, 0, 0);
        for (var type : java.util.List.of(EntityType.GHAST, EntityType.PIG, EntityType.SNOWBALL)) {
            var entity = type.create(level);
            center(entity, from);
            helper.assertFalse(Experiment010Cages.canPass(entity, wall), "Wrong entry permission for " + type);
        }
        var small = TFEntities.CARMINITE_GHASTLING.get().create(level);
        center(small, from);
        helper.assertTrue(Experiment010Cages.canPass(small, wall), "Small Twilight Forest ghast could not enter");
        level.removeBlock(wall.east(3), false);
        helper.assertFalse(Experiment010Cages.canPass(small, wall), "Broken cage allowed entry");
        helper.succeed();
    }

    @GameTest(template = "ddt_large")
    public static void fiveBlockShellFitsVanillaGhast(GameTestHelper helper) {
        var level = helper.getLevel();
        var min = helper.absolutePos(CORNER);
        build(level, min, 5);
        var middle = Vec3.atCenterOf(min.offset(2, 2, 2));
        var ghast = EntityType.GHAST.create(level);
        center(ghast, middle.add(-5, 0, 0));
        ghast.move(MoverType.SELF, new Vec3(12, 0, 0));
        helper.assertTrue(Experiment010Cages.captured(ghast), "Crossed both walls in a single move");
        helper.assertTrue(Math.abs(ghast.getX() - middle.x - 0.5) < 1e-5, "Far wall is misplaced");
        ghast.move(MoverType.SELF, new Vec3(-12, 0, 0));
        helper.assertTrue(Math.abs(ghast.getX() - middle.x + 0.5) < 1e-5, "Near wall failed to close");
        helper.succeed();
    }

    @GameTest(template = "ddt_large", batch = "cage_wander")
    public static void cageBiasScattersWithinNativeRange(GameTestHelper helper) {
        var level = helper.getLevel();
        var min = helper.absolutePos(CORNER);
        build(level, min, 8);
        var middle = Vec3.atLowerCornerOf(min).add(4, 4, 4);
        var ghast = EntityType.GHAST.create(level);
        ghast.getRandom().setSeed(1010L);
        for (int distance : new int[] {0, 12, 24, 25}) {
            center(ghast, middle.add(-6 - distance, 0, 0));
            int changed = 0;
            int wide = 0;
            int narrow = 0;
            for (int i = 0; i < 4000; i++) {
                var original = ghast.position().add(0, i % 2 == 0 ? 5 : -5, 12);
                var result = CageWander.bias(ghast, original, false);
                if (result == original) continue;
                changed++;
                var delta = result.subtract(ghast.position());
                double lateral = Math.hypot(delta.y, delta.z);
                if (lateral > 0.30 * delta.x) wide++;
                if (lateral < 0.15 * delta.x) narrow++;
                helper.assertTrue(
                        delta.x > 0 && delta.z > 0 && Math.abs(delta.y) > 0.1, "Scatter collapsed onto the center");
                helper.assertTrue(
                        Math.abs(Math.max(Math.max(Math.abs(delta.x), Math.abs(delta.y)), Math.abs(delta.z)) - 12)
                                < 1e-6,
                        "Native per-axis range changed");
            }
            if (distance <= 24) {
                helper.assertTrue(
                        wide > changed * 0.12 && narrow > changed * 0.12,
                        "Expected both glancing and close approaches at distance " + distance);
            }
            double expected = distance > 24 ? 0 : 0.85 - 0.75 * distance / 24;
            helper.assertTrue(
                    distance > 24 ? changed == 0 : Math.abs(changed / 4000.0 - expected) < 0.025,
                    "Unexpected bias at distance " + distance + ": " + changed);
        }
        center(ghast, middle.add(-6, 0, 0));
        var target = EntityType.PIG.create(level);
        center(target, middle);
        ghast.setTarget(target);
        Vec3 original = ghast.position().add(-6, 0, 1);
        ghast.setCharging(true);
        for (int i = 0; i < 40; i++) {
            helper.assertTrue(CageWander.bias(ghast, original, false) == original, "Charging redirected");
        }
        ghast.setCharging(false);
        boolean biased = false;
        for (int i = 0; i < 40; i++) {
            biased |= CageWander.bias(ghast, original, false) != original;
        }
        helper.assertTrue(biased && ghast.getTarget() == target, "Idle flight must not drop the attack target");
        ghast.setTarget(null);
        ghast.getMoveControl().setWantedPosition(ghast.getX() + 15, ghast.getY(), ghast.getZ(), 1);
        ghast.getMoveControl().tick();
        helper.assertTrue(ghast.getDeltaMovement().x > 0, "Far wall blocked approach during flight preview");
        for (int step = 0; step < 80; step++) {
            ghast.travel(Vec3.ZERO);
            ghast.getMoveControl().tick();
        }
        helper.assertTrue(Experiment010Cages.captured(ghast), "Ordinary flight failed to enter the cage");
        helper.succeed();
    }

    @GameTest(template = "ddt_large")
    public static void capturedGhastsKeepDriftingAwayFromWalls(GameTestHelper helper) {
        var level = helper.getLevel();
        var min = helper.absolutePos(CORNER);
        build(level, min, 5);
        var middle = Vec3.atCenterOf(min.offset(2, 2, 2));
        for (Ghast mob : java.util.List.of(
                EntityType.GHAST.create(level), GhastFruity.GHASTFRUITY.get().create(level))) {
            mob.getRandom().setSeed(12345);
            double free = (5 - mob.getBbWidth()) / 2.0;
            center(mob, middle.add(free, 0, 0));
            int onWall = 0;
            double travelled = 0;
            for (int step = 0; step < 160; step++) {
                var previous = mob.position();
                mob.tick();
                helper.assertTrue(Experiment010Cages.captured(mob), "Drift crossed a cage wall");
                var delta = mob.getBoundingBox().getCenter().subtract(middle);
                if (Math.max(Math.abs(delta.x), Math.max(Math.abs(delta.y), Math.abs(delta.z))) > free - 0.01) {
                    onWall++;
                }
                travelled += mob.position().distanceTo(previous);
            }
            helper.assertTrue(onWall < 40 && travelled > free, "Caged ghast remained against the wall");
            mob.getMoveControl().setWantedPosition(mob.getX() + 6, mob.getY(), mob.getZ(), 1);
            helper.assertFalse(CageWander.driftInside(mob), "Overrode the next movement goal");
            mob.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_large")
    public static void urGhastCannotPhaseOutOfCompleteCage(GameTestHelper helper) {
        var level = helper.getLevel();
        var boss = TFEntities.UR_GHAST.get().create(level);
        int width = (int) Math.ceil(Math.max(boss.getBbWidth(), boss.getBbHeight())) + 4;
        var min = helper.absolutePos(new BlockPos(3, 3, 3));
        build(level, min, width);
        var middle = Vec3.atLowerCornerOf(min).add(width / 2.0, width / 2.0, width / 2.0);
        center(boss, middle);
        boss.noPhysics = true;
        boss.setDeltaMovement(4, 0, 0);
        boss.travel(Vec3.ZERO);
        helper.assertTrue(
                Experiment010Cages.captured(boss) && boss.getX() > middle.x,
                "No-clip flight must stop at the outer boundary");
        level.removeBlock(min, false);
        boss.setDeltaMovement(4, 0, 0);
        boss.travel(Vec3.ZERO);
        helper.assertTrue(boss.getX() > middle.x + 4, "Breaking the shell must release the boss");
        helper.succeed();
    }

    @GameTest(template = "ddt_large", batch = "cage_fruity")
    public static void ghastfruityEntersAnEmptyThreeBlockCageDuringWandering(GameTestHelper helper) {
        var level = helper.getLevel();
        var min = helper.absolutePos(CORNER);
        var fruit = GhastFruity.GHASTFRUITY.get().create(level);
        build(level, min, 3);
        center(fruit, Vec3.atCenterOf(min.offset(-2, 1, 1)));
        var middle = Vec3.atCenterOf(min.offset(1, 1, 1));
        var wall = min.offset(0, 1, 1);
        helper.assertTrue(Experiment010Cages.canPass(fruit, wall), "A hollow 3x3x3 shell should admit Ghastfruity");
        level.setBlock(min.offset(1, 1, 1), Experiment010.BLOCK.get().defaultBlockState(), 2);
        helper.assertFalse(Experiment010Cages.canPass(fruit, wall), "A solid cube must not activate");
        level.removeBlock(min.offset(1, 1, 1), false);

        checkWandering(
                helper,
                middle,
                3,
                "Ghastfruity",
                () -> GhastFruity.GHASTFRUITY.get().create(level));
        checkWandering(helper, middle, 3, "Low-flying Ghastfruity", () -> {
            var mob = GhastFruity.GHASTFRUITY.get().create(level);
            mob.setHeldBlock(GhastFruityEntity.HeldBlock.REAPPEARING_BLOCK);
            return mob;
        });
        helper.succeed();
    }

    @GameTest(template = "ddt_large", batch = "cage_ghast")
    public static void vanillaGhastEntersFiveBlockCageDuringWandering(GameTestHelper helper) {
        var level = helper.getLevel();
        var min = helper.absolutePos(CORNER);
        build(level, min, 5);
        checkWandering(helper, Vec3.atCenterOf(min.offset(2, 2, 2)), 5, "Ghast", () -> EntityType.GHAST.create(level));
        helper.succeed();
    }

    // 碰撞箱与最近的笼壁相距两格。保留不同的起飞高度与横向偏移，实际执行选点、飞行预检与移动控制。
    private static void checkWandering(
            GameTestHelper helper, Vec3 middle, int size, String variant, Supplier<Ghast> factory) {
        int samples = 32;
        int caught = 0;
        for (int i = 0; i < samples; i++) {
            var mob = factory.get();
            mob.getRandom().setSeed(97531L + i * 7919L);
            double start = (size + mob.getBbWidth()) / 2.0 + 2;
            center(mob, middle.add(-start, (i % 5 - 2) * 0.6, (i % 7 - 3) * 0.7));
            for (int step = 0; step < 200; step++) {
                mob.tick();
                if (Experiment010Cages.captured(mob)) {
                    caught++;
                    break;
                }
                if (mob.position().distanceToSqr(middle) > 144) break;
            }
            mob.discard();
        }
        helper.assertTrue(caught * 3 >= samples * 2, variant + " free-flight captures: " + caught + "/" + samples);
    }

    private Experiment010CaptureTests() {}
}
