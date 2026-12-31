package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeCombat;
import com.dawnduskterminal.registry.EffectRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VanillaSilenceTests {
    private VanillaSilenceTests() {}

    @GameTest(template = "ddt_empty")
    public static void silencePreventsBowAndCrossbowShotsBeforeSound(GameTestHelper helper) {
        var skeleton = helper.spawn(EntityType.SKELETON, 4, 4, 4);
        var pillager = helper.spawn(EntityType.PILLAGER, 8, 4, 4);
        var target = helper.spawn(EntityType.PIG, 6, 4, 10);
        skeleton.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        var crossbow = new ItemStack(Items.CROSSBOW);
        crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(new ItemStack(Items.ARROW)));
        pillager.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
        pillager.setTarget(target);
        var played = new ArrayList<PlayLevelSoundEvent.AtPosition>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getLevel() != helper.getLevel() || event.getSound() == null) return;
            var sound = event.getSound().value();
            if (sound == SoundEvents.SKELETON_SHOOT || sound == SoundEvents.CROSSBOW_SHOOT) played.add(event);
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listener);
        try {
            UpgradeCombat.silence(skeleton);
            UpgradeCombat.silence(pillager);
            skeleton.performRangedAttack(target, 1);
            pillager.performRangedAttack(target, 1);
            helper.assertTrue(played.isEmpty(), "沉默期间不应播放射击音效。");
            helper.assertTrue(shots(skeleton).isEmpty() && shots(pillager).isEmpty(), "沉默期间不应射出箭矢。");
            helper.assertTrue(CrossbowItem.isCharged(crossbow), "沉默期间应保留弩中的箭矢。");
            skeleton.removeEffect(EffectRegistry.SILENCE);
            pillager.removeEffect(EffectRegistry.SILENCE);
            skeleton.performRangedAttack(target, 1);
            pillager.performRangedAttack(target, 1);
            helper.assertTrue(played.size() == 2, "解除沉默后应恢复两种射击音效。");
            helper.assertTrue(shots(skeleton).size() == 1 && shots(pillager).size() == 1, "解除沉默后应各射出一支箭。");
            helper.assertFalse(CrossbowItem.isCharged(crossbow), "射击后应消耗弩中的箭矢。");
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
            shots(skeleton).forEach(Projectile::discard);
            shots(pillager).forEach(Projectile::discard);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void silenceInterruptsFireballsAtRelease(GameTestHelper helper) {
        checkFireball(helper, helper.spawn(EntityType.GHAST, 4, 5, 4), "GhastShootFireballGoal", 20);
        checkFireball(helper, helper.spawn(EntityType.BLAZE, 4, 5, 4), "BlazeAttackGoal", 61);
        helper.succeed();
    }

    private static void checkFireball(GameTestHelper helper, Mob shooter, String name, int releaseTick) {
        var target = helper.spawn(EntityType.PIG, 4, 5, 12);
        shooter.setTarget(target);
        var goal = shooter.goalSelector.getAvailableGoals().stream()
                .map(wrapped -> wrapped.getGoal())
                .filter(candidate -> candidate.getClass().getSimpleName().equals(name))
                .findFirst()
                .orElseThrow();
        helper.assertTrue(goal.canUse(), "火球攻击应能开始蓄力。");
        goal.start();
        for (int i = 1; i < releaseTick; i++) goal.tick();
        UpgradeCombat.silence(shooter);
        goal.tick();
        helper.assertTrue(shots(shooter).isEmpty(), "发射前受到沉默应中断火球攻击。");
        helper.assertFalse(goal.canContinueToUse(), "沉默期间应结束蓄力。");
        goal.stop();
        helper.assertTrue(shooter.getTarget() == target, "中断火球攻击应保留原有目标。");
        shooter.removeEffect(EffectRegistry.SILENCE);
        helper.assertTrue(goal.canUse(), "解除沉默后应能重新蓄力。");
        goal.start();
        for (int i = 0; i < releaseTick; i++) goal.tick();
        helper.assertTrue(shots(shooter).size() == 1, "重新蓄力后应能发射火球。");
        shots(shooter).forEach(Projectile::discard);
        target.discard();
        shooter.discard();
    }

    private static List<Projectile> shots(Mob shooter) {
        return shooter.level()
                .getEntitiesOfClass(
                        Projectile.class, shooter.getBoundingBox().inflate(8), shot -> shot.getOwner() == shooter);
    }
}
