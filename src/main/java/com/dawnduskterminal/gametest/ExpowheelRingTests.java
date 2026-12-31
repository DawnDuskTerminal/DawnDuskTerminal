package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;
import com.dawnduskterminal.modules.experiment.entity.ExpowheelRingEntity;
import com.dawnduskterminal.modules.experiment.item.ExpowheelRingItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(ExpowheelTests.TEMPLATE_NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ExpowheelRingTests {
    @GameTest(template = "ddt_empty", batch = "expowheel_ring")
    public static void orbitTiltsWithLaunchPitch(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(7, 7, 7))));
        player.setYRot(37);
        player.setYHeadRot(37);
        for (int pitch : new int[] {-90, -60, 30, 90}) {
            player.setXRot(pitch);
            var forward = player.getLookAngle();
            var up = player.getUpVector(1);
            var ring = ExpowheelRingEntity.launch(player, InteractionHand.MAIN_HAND);
            ring.lerpMotion(0, 0, 0);
            helper.assertTrue(ring.getXRot() == pitch && ring.getYRot() == 37, "初始速度包不得覆盖投掷角度。");
            var normal = up.scale(Math.cos(Math.toRadians(ring.roll())))
                    .add(forward.cross(up).scale(Math.sin(Math.toRadians(ring.roll()))));
            player.setXRot(0);
            for (int age = 1; age <= 10; age++) {
                ring.tick();
                var offset = ring.getBoundingBox().getCenter().subtract(player.getEyePosition());
                if (age >= 2 && age <= 8)
                    helper.assertTrue(Math.abs(offset.dot(normal)) < 0.01, "环绕时轮心应当位于随视线滚转的椭圆平面。");
                if (age == 3) helper.assertTrue(offset.distanceTo(forward.scale(3.15)) < 0.01, "飞轮最远处应对准准星。");
                if (age == 8) helper.assertTrue(Math.abs(offset.dot(forward) + 1.05) < 0.02, "回程应当沿相反方向贴近投掷者。");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "expowheel_ring")
    public static void meleeEnchantmentsFollowTheThrownRing(GameTestHelper helper) {
        var stack = new ItemStack(ExpowheelFleshbook.RING.get());
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        helper.assertTrue(stack.isEnchantable() && stack.getEnchantmentValue() > 0, "博览之环应当能够使用附魔台。");
        for (var key : List.of(
                Enchantments.SHARPNESS,
                Enchantments.SMITE,
                Enchantments.BANE_OF_ARTHROPODS,
                Enchantments.KNOCKBACK,
                Enchantments.FIRE_ASPECT,
                Enchantments.LOOTING,
                Enchantments.SWEEPING_EDGE)) {
            var enchantment = registry.getHolderOrThrow(key);
            helper.assertTrue(
                    stack.supportsEnchantment(enchantment) && stack.isPrimaryItemFor(enchantment),
                    "博览之环缺少近战附魔。" + key.location());
        }
        helper.assertFalse(
                stack.is(ItemTags.SWORDS) || stack.supportsEnchantment(registry.getHolderOrThrow(Enchantments.POWER)),
                "博览之环不应成为剑类配方原料或接受力量附魔。");
        helper.assertFalse(
                EnchantmentHelper.getAvailableEnchantmentResults(
                                30, stack, registry.holders().map(holder -> holder))
                        .isEmpty(),
                "附魔台应当提供近战附魔。");
        stack.enchant(registry.getHolderOrThrow(Enchantments.SHARPNESS), 1);
        stack.enchant(registry.getHolderOrThrow(Enchantments.FIRE_ASPECT), 1);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(7, 4, 7))));
        player.setItemInHand(InteractionHand.OFF_HAND, stack);
        player.setXRot(-90);
        var ring = ExpowheelRingEntity.launch(player, InteractionHand.OFF_HAND);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        var target = helper.spawn(EntityType.COW, 7, 7, 7);
        target.setNoAi(true);
        target.setPos(player.position().add(0, 3.6, 0));
        float health = target.getHealth();
        for (int age = 1; age <= 8 && target.getHealth() == health; age++) ring.tick();
        helper.assertTrue(target.getHealth() == health - 5, "副手仰投后换手，锋利一级应使飞环造成五点伤害。");
        var source = target.getLastDamageSource();
        helper.assertTrue(source.getDirectEntity() == ring, "飞环应为直接伤害实体。");
        helper.assertTrue(source.getEntity() == player, "投掷者应为伤害责任方。");
        var weapon = source.getWeaponItem();
        helper.assertTrue(weapon != stack && ItemStack.isSameItemSameComponents(weapon, stack), "近战来源应当保留投出时的附魔飞环副本。");
        helper.assertTrue(target.isOnFire(), "副手仰投后换手，火焰附加仍应点燃目标。");
        target.discard();
        ring.discard();
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "expowheel_ring")
    public static void bothHandsFollowTheLaunchDirection(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(7, 3, 7))));
        player.setYRot(90);
        var main = ExpowheelRingEntity.launch(player, InteractionHand.MAIN_HAND);
        var off = ExpowheelRingEntity.launch(player, InteractionHand.OFF_HAND);
        player.setYRot(180);
        for (int age = 1; age <= 10; age++) {
            main.tick();
            off.tick();
            var a = main.position().subtract(player.position());
            var b = off.position().subtract(player.position());
            if (age == 10) helper.assertTrue(Math.abs(a.z + b.z) < 0.01 && Math.abs(a.z) > 0.39, "回收位置应与出手的手臂一致。");
            if (age == 3) helper.assertTrue(a.x < -3.1 && a.distanceTo(b) < 0.01, "投掷后转身不应改变本圈的轨道朝向。");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "expowheel_ring")
    public static void holdingRepeatsUntilRelease(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(7, 7, 7))));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ExpowheelFleshbook.RING.get()));
        ExpowheelRingItem.attack(player, false);
        var ring = ExpowheelRingEntity.active(player);
        helper.assertTrue(ring != null && !ring.beginSound(), "音效应当等待按键状态确定后再播放。");
        float firstRoll = ring.roll();
        double firstWidth = 0;
        boolean changedRoll = false;
        boolean changedWidth = false;
        for (int tick = 1; tick <= 40; tick++) {
            ring.tickCount++;
            if (tick % 4 == 0 && tick <= 32) ExpowheelRingItem.attack(player, true);
            if (tick == 33) ring.setHeld(false);
            if (tick == 6) player.setXRot(-45);
            ring.tick();
            helper.assertTrue(ring.beginSound() == (tick == 4), "连续环绕期间只应启动一次循环音效。");
            helper.assertTrue(Math.abs(ring.roll()) <= 15, "每圈的滚转角均不得超过十五度。");
            helper.assertTrue(ring.isRemoved() == (tick == 40), "松开后应在本圈结束时回收飞轮。");
            if (tick % 10 == 3) {
                var axis = tick == 3 ? Vec3.directionFromRotation(0, player.getYRot()) : player.getLookAngle();
                var offset = ring.getBoundingBox().getCenter().subtract(player.getEyePosition());
                helper.assertTrue(offset.distanceTo(axis.scale(3.15)) < 0.01, "每圈均应经过对应方向的准星射线。");
            }
            if (tick % 10 == 5) {
                var offset = ring.getBoundingBox().getCenter().subtract(player.getEyePosition());
                double width = offset.cross(ring.getLookAngle()).length();
                helper.assertTrue(width > 0.89 && width < 1.09, "第五刻的横向偏移应与扁椭圆的短半轴相符。");
                if (tick == 5) firstWidth = width;
                changedWidth |= Math.abs(firstWidth - width) > 0.001;
                changedRoll |= firstRoll != ring.roll();
            }
        }
        helper.assertTrue(changedWidth && changedRoll, "连续环绕应当重新选择短半轴与滚转角。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "expowheel_ring")
    public static void blockingStopsAttacksAndGuardsTheFront(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(7, 5, 7))));
        var stack = new ItemStack(ExpowheelFleshbook.RING.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ExpowheelRingItem.attack(player, false);
        var ring = ExpowheelRingEntity.active(player);
        stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(ring != null && ring.isRemoved() && player.isUsingItem(), "举盾应当立即收回飞轮。");
        helper.assertTrue(
                stack.getUseAnimation() == UseAnim.BLOCK && stack.canPerformAction(ItemAbilities.SHIELD_BLOCK),
                "博览之环应当支持原版盾牌格挡。");
        ExpowheelRingItem.attack(player, false);
        helper.assertTrue(ExpowheelRingEntity.active(player) == null, "格挡时不能继续攻击。");
        for (int tick = 0; tick < 5; tick++) player.tick();
        player.setYHeadRot(0);
        var mob = helper.spawn(EntityType.COW, 7, 5, 9);
        var hit = player.damageSources().mobAttack(mob);
        mob.setPos(player.position().add(0, 0, 2));
        helper.assertTrue(player.isBlocking() && player.isDamageSourceBlocked(hit), "举盾五刻后应能阻挡正面攻击。");
        mob.setPos(player.position().add(0, 0, -2));
        helper.assertFalse(player.isDamageSourceBlocked(hit), "格挡不应保护背部。");
        player.stopUsingItem();
        helper.assertFalse(player.isBlocking(), "松开使用键应当解除格挡。");
        mob.discard();
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "expowheel_ring")
    public static void orbitFollowsThePlayerAndReturnsOnce(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(7, 3, 7))));
        player.setYRot(0);
        var stack = new ItemStack(ExpowheelFleshbook.RING.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ExpowheelRingItem.attack(player, false);
        ExpowheelRingItem.attack(player, false);
        var rings = level.getEntitiesOfClass(
                ExpowheelRingEntity.class, player.getBoundingBox().inflate(4));
        helper.assertTrue(rings.size() == 1, "每次只能投出一枚博览之环。");
        var ring = rings.getFirst();
        ring.setHeld(false);
        helper.assertTrue(!ring.continuous() && ring.beginSound() && !ring.beginSound(), "单击只应启动一次短音效。");
        helper.assertTrue(ring.getOwner() == player, "博览之环必须记录投掷者。");
        var start = ring.position().subtract(player.position());
        var victim = helper.spawn(EntityType.COW, 7, 3, 7);
        victim.setNoAi(true);
        float health = victim.getHealth();
        for (int age = 1; age <= 10; age++) {
            if (age == 8) player.setPos(player.position().add(0.5, 0, 0));
            if (age <= 2)
                victim.setPos(ring.getX(), ring.getBoundingBox().getCenter().y - victim.getBbHeight() / 2, ring.getZ());
            else victim.setPos(player.position().add(0, 5, 0));
            ring.tick();
            var relative = ring.position().subtract(player.position());
            if (age <= 2) {
                helper.assertTrue(victim.getHealth() == health - 4 * age, "每刻应对接触的生物造成 4 点伤害。");
                var damage = victim.getLastDamageSource();
                helper.assertTrue(
                        damage != null
                                && damage.is(DamageTypes.PLAYER_ATTACK)
                                && damage.getEntity() == player
                                && !damage.is(DamageTypeTags.IS_PROJECTILE),
                        "伤害应当归属于玩家的近战攻击。");
            }
            if (age == 3) {
                helper.assertTrue(relative.z > 3.1 && Math.abs(relative.x) < 0.2, "飞轮应当伸至身前三格以外。");
            }
            if (age == 5) {
                var offset = ring.getBoundingBox().getCenter().subtract(player.getEyePosition());
                double span = Math.hypot(offset.x, offset.y);
                helper.assertTrue(span > 0.89 && span < 1.09, "横向偏移应当由短半轴与当前相位决定。");
            }
            if (age == 8) {
                double clearance = -relative.z - (player.getBbWidth() + ring.getBbWidth()) / 2;
                helper.assertTrue(Math.abs(clearance) < 0.03 && Math.abs(relative.x) < 0.2, "轮缘应当贴近投掷者的背部。");
            }
            helper.assertTrue(ring.isRemoved() == (age == 10), "投出后十刻应当回收。");
        }
        helper.assertTrue(ring.position().subtract(player.position()).distanceTo(start) < 0.01, "飞轮未回到手中。");
        helper.assertTrue(
                player.getMainHandItem() == stack
                        && stack.getCount() == 1
                        && player.getHealth() == player.getMaxHealth(),
                "投掷不得消耗物品或伤及投掷者。");
        victim.discard();
        helper.succeed();
    }
}
