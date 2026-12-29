package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.equipment.entity.FeatherFanProjectile;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3f;
import twilightforest.init.TFDataAttachments;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class FeatherFanTests {
    @GameTest(template = "ddt_empty", batch = "feather_fan")
    public static void fanBlowsTargetAndFiresOneVolley(GameTestHelper helper) {
        var level = helper.getLevel();
        var target = helper.spawnWithNoFreeWill(EntityType.COW, 8, 4, 8);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(target.position().add(0, 0, -3), 0, 0);
        player.setOnGround(true);
        ItemStack fan = new ItemStack(Weapons.DEAD_MANS_FEATHER_FAN.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, fan);
        // 以固定种子覆盖最小批量，同时验证四颗射弹也能覆盖扇面两侧。
        player.getRandom().setSeed(9L);
        fan.use(level, player, InteractionHand.MAIN_HAND);

        helper.assertTrue(target.getDeltaMovement().z > 1.9, "死人羽扇应当保留孔雀羽扇的击退效果。");
        helper.assertTrue(fan.getDamageValue() > 0, "使用死人羽扇应当消耗耐久度。");
        var shots = level.getEntitiesOfClass(
                FeatherFanProjectile.class, player.getBoundingBox().inflate(1), shot -> shot.getOwner() == player);
        helper.assertTrue(shots.size() == 4, "最小批量应当发射四颗射弹，并记录发射者。");
        boolean left = false;
        boolean right = false;
        for (FeatherFanProjectile shot : shots) {
            Vec3 velocity = shot.getDeltaMovement();
            helper.assertTrue(velocity.z > 0 && shot.isNoGravity(), "射弹应当向前飞行且不受重力影响。");
            left |= velocity.x > 0.5;
            right |= velocity.x < -0.5;
            shot.discard();
        }
        helper.assertTrue(left && right, "射弹应当向视线两侧散开。");

        player.releaseUsingItem();
        int damage = fan.getDamageValue();
        target.setDeltaMovement(Vec3.ZERO);
        var spare = Weapons.DEAD_MANS_FEATHER_FAN.toStack();
        player.setItemInHand(InteractionHand.OFF_HAND, spare);
        for (int tick = 0; tick < 20; tick++) {
            helper.assertTrue(player.getCooldowns().isOnCooldown(fan.getItem()), "提前松手后仍应保持 20 刻冷却。");
            fan.use(level, player, InteractionHand.MAIN_HAND);
            spare.use(level, player, InteractionHand.OFF_HAND);
            player.getCooldowns().tick();
        }
        helper.assertTrue(target.getDeltaMovement().equals(Vec3.ZERO), "冷却期间连续扇动不得再次击退目标。");
        helper.assertTrue(fan.getDamageValue() == damage && spare.getDamageValue() == 0, "冷却期间两把羽扇均不得消耗耐久。");
        helper.assertTrue(
                helper.getEntities(Weapons.FEATHER_FAN_PROJECTILE.get()).isEmpty(), "换手不得绕过冷却发射射弹。");
        helper.assertFalse(player.getCooldowns().isOnCooldown(fan.getItem()), "连续点击不得延长冷却时间。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "feather_fan")
    public static void onlyLiftOffFiresDownward(GameTestHelper helper) {
        var level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(helper.absoluteVec(new Vec3(8, 8, 8)), 0, 0);
        player.setOnGround(false);
        ItemStack fan = new ItemStack(Weapons.DEAD_MANS_FEATHER_FAN.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, fan);
        player.getRandom().setSeed(12L);
        fan.use(level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getData(TFDataAttachments.FEATHER_FAN), "首次在空中扇动应触发孔雀羽扇的腾空效果。");

        var shots = level.getEntitiesOfClass(
                FeatherFanProjectile.class, player.getBoundingBox().inflate(1), shot -> shot.getOwner() == player);
        helper.assertTrue(shots.size() == 16, "腾空时最大批量应当向下发射十六颗射弹。");
        boolean left = false;
        boolean right = false;
        for (var shot : shots) {
            Vec3 velocity = shot.getDeltaMovement();
            helper.assertTrue(velocity.y < -1.0 && shot.getY() == player.getY(), "腾空时射弹应从脚下向下飞行。");
            left |= velocity.x > 0.5;
            right |= velocity.x < -0.5;
            shot.discard();
        }
        helper.assertTrue(left && right, "向下发射的射弹仍应向两侧散开。");

        player.stopUsingItem();
        for (int tick = 0; tick < 20; tick++) player.getCooldowns().tick();
        player.getRandom().setSeed(0L);
        fan.use(level, player, InteractionHand.MAIN_HAND);
        var second = level.getEntitiesOfClass(
                FeatherFanProjectile.class, player.getBoundingBox().inflate(1), shot -> shot.getOwner() == player);
        helper.assertTrue(second.size() == 9, "空中再次扇动应当重新随机决定射弹数量，此次应为九颗。");
        for (var shot : second) {
            helper.assertTrue(shot.getDeltaMovement().z > 1.0, "未再次腾空时应沿视线发射。");
            shot.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "feather_fan")
    public static void hitDealsEightDamageAndPreservesOwner(GameTestHelper helper) {
        var target = helper.spawnWithNoFreeWill(EntityType.COW, 8, 4, 8);
        Player owner = helper.makeMockPlayer(GameType.SURVIVAL);
        owner.moveTo(target.position().add(0, 0, -4));
        var shot = new FeatherFanProjectile(Weapons.FEATHER_FAN_PROJECTILE.get(), helper.getLevel());
        shot.setOwner(owner);
        shot.setPos(target.position().add(0, 0.5, -1));
        shot.setDeltaMovement(0, 0, 1.3);
        helper.getLevel().addFreshEntity(shot);
        float before = target.getHealth();
        shot.tick();
        helper.assertTrue(shot.isRemoved(), "命中目标的射弹应当消失。");
        helper.assertTrue(before - target.getHealth() == 8.0F, "每颗射弹应当造成八点伤害。");
        DamageSource damage = target.getLastDamageSource();
        helper.assertTrue(
                damage != null && damage.getEntity() == owner && damage.getDirectEntity() == shot, "伤害来源应当保留射弹及其发射者。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "feather_fan")
    public static void dustColorsVaryWithinEachTrail(GameTestHelper helper) {
        var blueViolet = sampleDust(0x5386FF);
        var redViolet = sampleDust(0xDB55FF);
        helper.assertTrue(blueViolet.size() == 3 && redViolet.size() == 3, "同一条尘粒轨迹应当在三种颜色之间随机取色。");
        helper.assertTrue(Collections.disjoint(blueViolet, redViolet), "蓝紫色与紫红色轨迹不应混用颜色。");
        helper.assertTrue(
                blueViolet.equals(sampleDust(0xAA33FF)) && redViolet.equals(sampleDust(0xDD33FF)), "旧版射弹应当沿用原来的色组。");
        helper.succeed();
    }

    private static Set<Vector3f> sampleDust(int rgb) {
        var trail = new DustParticleOptions(Vec3.fromRGB24(rgb).toVector3f(), 1.0F);
        var random = RandomSource.create(8024L);
        var colors = new HashSet<Vector3f>();
        for (int i = 0; i < 24; i++) {
            colors.add(FeatherFanProjectile.randomDust(trail, random).getColor());
        }
        return colors;
    }

    @GameTest(template = "ddt_empty", batch = "feather_fan")
    public static void trailAndLifetimeSurviveReload(GameTestHelper helper) {
        var type = Weapons.FEATHER_FAN_PROJECTILE.get();
        var shot = new FeatherFanProjectile(type, helper.getLevel());
        shot.setPos(helper.absoluteVec(new Vec3(4, 6, 8)));
        shot.setDeltaMovement(0.1, 0, 0);
        CompoundTag initial = shot.saveWithoutId(new CompoundTag());
        int lifetime = initial.getInt("RemainingTicks");
        helper.assertTrue(lifetime >= 10 && lifetime <= 60, "射弹的寿命应当在十至六十刻之间。");
        for (int i = 0; i < 5; i++) shot.tick();
        var restored = new FeatherFanProjectile(type, helper.getLevel());
        restored.load(shot.saveWithoutId(new CompoundTag()));
        CompoundTag saved = restored.saveWithoutId(new CompoundTag());
        helper.assertTrue(
                initial.contains("Trail") && initial.get("Trail").equals(saved.get("Trail")),
                "重新加载射弹后，其粒子种类与参数应当保持不变。");
        for (int i = 5; i < lifetime - 1; i++) restored.tick();
        helper.assertTrue(!restored.isRemoved() && restored.getDeltaMovement().y == 0, "射弹到期前应当保持水平飞行。");
        restored.tick();
        helper.assertTrue(restored.isRemoved(), "重新加载射弹不应延长其寿命。");
        helper.succeed();
    }
}
