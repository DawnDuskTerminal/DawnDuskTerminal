package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.creature.surface.SurfaceAnomalyEntity;
import com.dawnduskterminal.modules.creature.surface.content.AnomalySurface;
import com.dawnduskterminal.modules.creature.surface.content.Strings;
import com.dawnduskterminal.modules.creature.surface.content.SurfaceAnomaly;
import com.dawnduskterminal.modules.creature.virtualimage.content.VirtualImage;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class SurfaceAnomalyTests {
    @GameTest(template = "ddt_empty")
    public static void projectilesDisappearWhileCrossingSphere(GameTestHelper helper) {
        var level = helper.getLevel();
        var anomaly = helper.spawn(SurfaceAnomaly.ENTITY.get(), new BlockPos(8, 4, 8));
        Vec3 center = anomaly.position().add(0.0D, 4.0D, 0.0D);
        Vec3 from = center.add(-6.0D, 0.0D, 0.0D);
        Vec3 to = center.add(6.0D, 0.0D, 0.0D);
        var arrow = helper.spawn(EntityType.ARROW, new BlockPos(2, 8, 8));
        arrow.setPos(to);
        helper.assertTrue(
                SurfaceAnomalyEntity.consumeProjectile(arrow, from, to) && arrow.isRemoved(),
                "a fast arrow must disappear even with both endpoints outside the sphere");

        var fireball = helper.spawn(EntityType.FIREBALL, new BlockPos(2, 8, 8));
        fireball.setPos(from);
        Vec3 hit = to;
        var impact = new ProjectileImpactEvent(
                fireball, new BlockHitResult(hit, Direction.WEST, BlockPos.containing(hit), false));
        SurfaceAnomalyEntity.checkProjectileImpact(impact);
        helper.assertTrue(impact.isCanceled() && fireball.isRemoved(), "a fireball must disappear before impact");

        var missed = helper.spawn(EntityType.ARROW, new BlockPos(2, 8, 8));
        missed.setPos(to.add(0.0D, 0.0D, 6.0D));
        helper.assertTrue(
                !SurfaceAnomalyEntity.consumeProjectile(missed, from.add(0.0D, 0.0D, 6.0D), missed.position())
                        && !missed.isRemoved(),
                "an arrow passing outside the sphere must survive");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void turnsImmediatelyAtShore(GameTestHelper helper) {
        var anomaly = new SurfaceAnomalyEntity(SurfaceAnomaly.ENTITY.get(), helper.getLevel());
        anomaly.setPos(0.5D, 63.0D, 0.99D);
        anomaly.setDeltaMovement(0.0D, 0.0D, 0.8D);
        anomaly.advance(pos -> pos.getZ() < 1);
        helper.assertTrue(
                anomaly.getZ() < 1.0D
                        && !anomaly.isRemoved()
                        && anomaly.position().distanceToSqr(0.5D, 63.0D, 0.99D) > 0.1D,
                "anomaly must take a valid direction immediately, independent of previous velocity");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void displacedSurfaceRestoresWithoutController(GameTestHelper helper) {
        var block = AnomalySurface.BLOCK.get();
        BlockPos pos = new BlockPos(7, 3, 7);
        var level = helper.getLevel();
        level.setBlock(helper.absolutePos(pos), block.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertTrue(
                level.getFluidState(helper.absolutePos(pos)).isEmpty(), "displaced surface must have no fluid state");
        level.scheduleTick(helper.absolutePos(pos), block, 1);
        helper.succeedWhen(() -> helper.assertBlockPresent(UnstableLiquid.BLOCK.get(), pos));
    }

    @GameTest(template = "ddt_empty")
    public static void movingDisplacementUpdatesOnlyEnteringAndLeavingCells(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = new BlockPos(7, 3, 7);
        var liquid = UnstableLiquid.BLOCK.get();
        var displaced = AnomalySurface.BLOCK.get();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-4, -1, -4), origin.offset(4, 0, 4))) {
            helper.setBlock(pos, liquid);
        }
        var anomaly = new SurfaceAnomalyEntity(SurfaceAnomaly.ENTITY.get(), level);
        anomaly.updateSurface(level, helper.absolutePos(origin));
        helper.assertBlockPresent(displaced, origin);
        helper.assertBlockPresent(displaced, origin.west(3));
        helper.assertBlockPresent(liquid, origin.below());
        helper.assertBlockPresent(liquid, origin.offset(3, 0, 3));

        anomaly.updateSurface(level, helper.absolutePos(origin.east()));
        helper.assertBlockPresent(liquid, origin.west(3));
        helper.assertBlockPresent(displaced, origin);
        helper.assertBlockPresent(displaced, origin.east(4));
        helper.assertTrue(
                level.getFluidState(helper.absolutePos(origin.west(3))).isSource(),
                "the trailing edge must restore the original source");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void sphereSweepsWithoutUsingItsBoundingCube(GameTestHelper helper) {
        Vec3 start = new Vec3(0.0D, 4.0D, 0.0D);
        Vec3 end = start.add(0.9D, 0.0D, 0.0D);
        helper.assertTrue(
                SurfaceAnomalyEntity.intersects(start, end, new AABB(0.44D, 8.99D, 0.0D, 0.46D, 9.0D, 0.1D)),
                "an entity above the liquid must intersect the sphere");
        helper.assertFalse(
                SurfaceAnomalyEntity.intersects(start, end, new AABB(4.9D, 8.9D, 4.9D, 5.0D, 9.0D, 5.0D)),
                "the corner of the enclosing cube is outside the sphere");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void sphereKillsErasesItemsAndSparesCreatures(GameTestHelper helper) {
        var level = helper.getLevel();
        Vec3 center = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(7, 5, 7)));
        var anomaly = new SurfaceAnomalyEntity(SurfaceAnomaly.ENTITY.get(), level);
        var zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(7, 5, 7));
        zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        zombie.setDropChance(EquipmentSlot.MAINHAND, 2.0F);
        var string = helper.spawn(Strings.STRING.get(), new BlockPos(8, 5, 7));
        var image = helper.spawn(VirtualImage.VIRTUAL_IMAGE.get(), new BlockPos(6, 5, 7));
        ItemEntity item = new ItemEntity(level, center.x, center.y, center.z, new ItemStack(Items.DIAMOND));
        level.addFreshEntity(item);
        anomaly.affectEntities(level, center, center);
        helper.assertTrue(
                zombie.isDeadOrDying() && zombie.isRemoved(), "victim must die and disappear in the same tick");
        helper.assertTrue(string.isAlive() && image.isAlive(), "string and virtual image must survive");
        helper.assertTrue(item.isRemoved(), "items already present must disappear");
        helper.assertTrue(
                level.getEntitiesOfClass(ItemEntity.class, new AABB(center, center).inflate(5.0D))
                        .isEmpty(),
                "the dead mob must not drop its equipment");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void creativeTakesIntermittentDamage(GameTestHelper helper) {
        var level = helper.getLevel();
        var anomaly = new SurfaceAnomalyEntity(SurfaceAnomaly.ENTITY.get(), level);
        var player =
                new ServerPlayer(
                        level.getServer(),
                        level,
                        new GameProfile(UUID.randomUUID(), "anomaly-test"),
                        ClientInformation.createDefault()) {
                    @Override
                    public boolean isCreative() {
                        return true;
                    }
                };
        player.getAbilities().invulnerable = true;
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(7, 5, 7))));
        anomaly.applyDamage(level, player);
        helper.assertTrue(player.isAlive() && player.getHealth() == 16.0F, "creative must take four damage");
        anomaly.applyDamage(level, player);
        helper.assertTrue(player.getHealth() == 16.0F, "creative damage must respect its interval");
        helper.succeed();
    }
}
