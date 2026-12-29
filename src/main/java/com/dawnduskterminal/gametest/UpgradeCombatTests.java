package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.equipment.item.EnchantableWeaponItem;
import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.content.Experiment041;
import com.dawnduskterminal.modules.experiment.content.Experiment043;
import com.dawnduskterminal.modules.experiment.item.FireJetProcess;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeCombat;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeSlot;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.modules.terrain.content.TowerRunes;
import com.dawnduskterminal.registry.ModDamageTypes;
import com.dawnduskterminal.registry.ModEffects;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** 高塔装备的普通近战命中与额外挥击均经过服务端实际伤害流程。 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class UpgradeCombatTests {
    private UpgradeCombatTests() {}

    private static final class Fighter extends FakePlayer {
        Fighter(GameTestHelper helper, ItemStack gear, TowerRune rune) {
            super(helper.getLevel(), new GameProfile(UUID.randomUUID(), "ddt_fighter"));
            helper.assertTrue(UpgradeSlot.install(gear, new ItemStack(TowerRunes.block(rune))), "rune rejected");
            setItemInHand(InteractionHand.MAIN_HAND, gear);
            setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(8, 1, 2))));
            setYRot(0);
            // 模拟本刻的准星方向已经改变，而头部姿态尚未更新。
            setYHeadRot(90);
            setXRot(0);
            setOldPosAndRot();
            // FakePlayer 不执行装备属性更新和攻击蓄力计时。
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(7.0);
            attackStrengthTicker = 40;
        }
    }

    @GameTest(template = "ddt_empty")
    public static void trapUsesCurrentAimAndIgnoresRejectedHits(GameTestHelper helper) {
        var player = new Fighter(helper, new ItemStack(Experiment036.ITEM.get()), TowerRune.GHAST_TRAP);
        helper.setBlock(8, 2, 7, Blocks.STONE);
        var pig = helper.spawn(EntityType.PIG, 8, 2, 6);
        pig.setInvulnerable(true);
        player.setLastHurtMob(pig);
        UpgradeCombat.swing(player);
        helper.assertTrue(
                pig.getHealth() == 10 && pig.getDeltaMovement().lengthSqr() == 0,
                "a rejected attack must not pull even if the last target matches");
        pig.setInvulnerable(false);
        player = new Fighter(helper, new ItemStack(Experiment036.ITEM.get()), TowerRune.GHAST_TRAP);
        UpgradeCombat.swing(player);
        helper.assertTrue(
                Math.abs(pig.getHealth() - 7.2F) < 0.001F && pig.getDeltaMovement().z < 0,
                "an enemy in front of a clickable block must still be pulled");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void trapPullsWithoutDestroyingDrops(GameTestHelper helper) {
        var sword = new ItemStack(Experiment036.ITEM.get());
        var player = new Fighter(helper, sword, TowerRune.GHAST_TRAP);
        var enchantments = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        sword.enchant(enchantments.getHolderOrThrow(Enchantments.SHARPNESS), 3);
        var first = helper.spawn(EntityType.PIG, 8, 2, 9);
        var behind = helper.spawn(EntityType.PIG, 8, 2, 12);
        var drop = new ItemEntity(
                helper.getLevel(), first.getX(), first.getY(), first.getZ() - 1, new ItemStack(Items.DIAMOND));
        helper.getLevel().addFreshEntity(drop);
        UpgradeCombat.swing(player);
        helper.assertTrue(
                Math.abs(first.getHealth() - 6.4F) < 0.001F, "expected (7 + 2) * 40%, health " + first.getHealth());
        helper.assertTrue(first.getDeltaMovement().z < 0, "melee knockback must be reversed");
        helper.assertTrue(
                drop.isAlive()
                        && drop.getDeltaMovement().z < 0
                        && drop.getItem().is(Items.DIAMOND),
                "lost drop");
        helper.assertTrue(behind.getHealth() == 10, "the trap must only strike the first target");
        helper.assertTrue(
                player.getAttackStrengthScale(0) == 0 && sword.getDamageValue() == 1,
                "one swing must consume one charge");
        first.discard();
        UpgradeCombat.swing(player);
        helper.assertTrue(behind.getHealth() == 10, "a duplicate swing must not strike another target");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void trapCannotStrikeThroughWallsOrReplaceMelee(GameTestHelper helper) {
        var player = new Fighter(helper, new ItemStack(Experiment036.ITEM.get()), TowerRune.GHAST_TRAP);
        var far = helper.spawn(EntityType.PIG, 8, 2, 8);
        helper.setBlock(8, 2, 5, Blocks.STONE);
        UpgradeCombat.swing(player);
        helper.assertTrue(far.getHealth() == 10, "the wall must stop a trap swing");
        player = new Fighter(helper, new ItemStack(Experiment036.ITEM.get()), TowerRune.GHAST_TRAP);
        var near = helper.spawn(EntityType.PIG, 8, 2, 4);
        player.attack(near);
        helper.assertTrue(
                near.getHealth() == 3 && near.getDeltaMovement().z > 0, "in-range melee must remain unchanged");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void reappearingPiercesOnlyWithinReach(GameTestHelper helper) {
        var sword = new ItemStack(Experiment036.ITEM.get());
        var player = new Fighter(helper, sword, TowerRune.REAPPEARING_BLOCK);
        helper.setBlock(8, 2, 3, Blocks.STONE);
        var first = helper.spawn(EntityType.PIG, 8, 2, 4);
        var second = helper.spawn(EntityType.PIG, 8, 2, 5);
        var beyond = helper.spawn(EntityType.PIG, 8, 2, 6);
        var aside = helper.spawn(EntityType.PIG, 9, 2, 4);
        UpgradeCombat.swing(player);
        helper.assertTrue(
                first.getHealth() == 3 && second.getHealth() == 3, "both targets behind stone must take a full strike");
        helper.assertTrue(beyond.getHealth() == 10 && aside.getHealth() == 10, "the attack must follow a finite line");
        helper.assertTrue(sword.getDamageValue() == 1, "piercing must not charge the weapon once per target");
        helper.assertBlockPresent(Blocks.STONE, 8, 2, 3);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void fireJetUsesMeleeDamageAndTargetsEnemies(GameTestHelper helper) {
        var axe = new ItemStack(Experiment041.ITEM.get());
        var enchantments = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        axe.enchant(enchantments.getHolderOrThrow(Enchantments.SMITE), 1);
        var player = new Fighter(helper, axe, TowerRune.ENCASED_FIRE_JET);
        var primary = helper.spawn(EntityType.PIG, 8, 2, 4);
        var bystander = helper.spawn(EntityType.PIG, 9, 2, 2);
        var enemy = helper.spawn(EntityType.ZOMBIE, 6, 1, 2);
        enemy.getAttribute(Attributes.ARMOR).setBaseValue(0);
        player.attack(primary);
        helper.assertTrue(
                primary.getHealth() == 3 && bystander.getHealth() == 10, "strike and hostile ring must be distinct");
        helper.assertTrue(
                !enemy.isOnFire()
                        && enemy.getHealth() == 10.5F
                        && enemy.getLastDamageSource() != null
                        && enemy.getLastDamageSource().is(ModDamageTypes.FIRE_REACT),
                "炽焰反制应对僵尸计入亡灵杀手的额外伤害，且不附加持续燃烧。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void fireReactRingOccursOnlyOnTheThreeWarmupPulses(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(8, 1, 2))));
        var book = Experiment043.ITEM.toStack();
        var enchantments = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        book.enchant(enchantments.getHolderOrThrow(EnchantableWeaponItem.FIRE_REACT), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        var process = FireJetProcess.detached(helper.getLevel(), player);
        for (int tick = 20; tick <= 80; tick += 20) {
            var enemy = helper.spawn(EntityType.ZOMBIE, 6, 1, 2);
            enemy.getAttribute(Attributes.ARMOR).setBaseValue(0);
            for (int elapsed = 1; elapsed < 20; elapsed++) process.tick();
            helper.assertTrue(enemy.getHealth() == 20, "预热间隔内不得额外触发炽焰反制。");
            process.tick();
            helper.assertTrue(
                    process.age() == tick && !enemy.isOnFire() && enemy.getHealth() == (tick < 80 ? 16 : 20),
                    "炽焰反制二级只应在第 20、40、60 刻各造成 4 点火焰伤害。");
            enemy.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void smokeWeakensAndScattersProjectiles(GameTestHelper helper) {
        var player = new Fighter(helper, new ItemStack(Experiment041.ITEM.get()), TowerRune.ENCASED_SMOKER);
        var hit = helper.spawn(EntityType.PIG, 8, 2, 4);
        var shooter = helper.spawn(EntityType.ZOMBIE, 9, 1, 4);
        shooter.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(9.0);
        player.attack(hit);
        var smoke = shooter.getEffect(ModEffects.SMOKE);
        helper.assertTrue(
                smoke != null && smoke.getDuration() == 100 && hit.hasEffect(ModEffects.SMOKE), "five-second cloud");
        helper.assertTrue(
                shooter.getAttributeValue(Attributes.ATTACK_DAMAGE) == 5 && !player.hasEffect(ModEffects.SMOKE),
                "weakness");
        var arrow = new Arrow(helper.getLevel(), shooter, new ItemStack(Items.ARROW), null);
        arrow.setDeltaMovement(0, 0, 2);
        arrow.getRandom().setSeed(11);
        helper.getLevel().addFreshEntity(arrow);
        Vec3 scattered = arrow.getDeltaMovement();
        helper.assertTrue(
                scattered.horizontalDistanceSqr() > 0
                        && Math.abs(scattered.z) < 1.9999
                        && Math.abs(scattered.length() - 2.0) < 0.001,
                "the direction must change without a speed penalty");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void silenceFollowsMeleeAndProjectileOwners(GameTestHelper helper) {
        var player = new Fighter(helper, new ItemStack(Experiment036.ITEM.get()), TowerRune.EXPERIMENT_065);
        var attacker = helper.spawn(EntityType.ZOMBIE, 8, 1, 4);
        var victim = helper.spawn(EntityType.PIG, 6, 1, 4);
        player.attack(attacker);
        var silence = attacker.getEffect(ModEffects.SILENCE);
        helper.assertTrue(silence != null && silence.getDuration() == 180, "silence must last nine seconds");
        var arrow = new Arrow(helper.getLevel(), attacker, new ItemStack(Items.ARROW), null);
        helper.assertFalse(victim.hurt(attacker.damageSources().mobAttack(attacker), 2), "silenced melee");
        helper.assertFalse(victim.hurt(attacker.damageSources().arrow(arrow, attacker), 2), "silenced projectile");
        attacker.removeEffect(ModEffects.SILENCE);
        helper.assertTrue(
                victim.hurt(attacker.damageSources().mobAttack(attacker), 2), "damage must resume after silence");
        helper.succeed();
    }
}
