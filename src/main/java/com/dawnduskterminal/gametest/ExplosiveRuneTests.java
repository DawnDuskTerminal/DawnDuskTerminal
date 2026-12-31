package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.ghast.content.GhastFruity;
import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.content.Experiment041;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeSlot;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.modules.terrain.content.TowerRunes;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** 使用高生命值生物核对 052 符文的实际扣血，避免仅检查爆炸事件而遗漏受击冷却。 */
@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ExplosiveRuneTests {
    private ExplosiveRuneTests() {}

    private static final class Fighter extends FakePlayer {
        Fighter(GameTestHelper helper, ItemStack weapon, float damage) {
            super(helper.getLevel(), new GameProfile(UUID.randomUUID(), "ddt_blast"));
            helper.assertTrue(
                    UpgradeSlot.install(weapon, new ItemStack(TowerRunes.block(TowerRune.EXPERIMENT_052))),
                    "测试武器应能安装 052 符文。");
            setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(16, 16, 14))));
            setOldPosAndRot();
            setOnGround(true);
            setSpeed(0.1F);
            setItemInHand(InteractionHand.MAIN_HAND, weapon);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage);
            attackStrengthTicker = 40;
        }
    }

    private static LivingEntity target(GameTestHelper helper, int x) {
        var mob = helper.spawn(EntityType.COW, x, 16, 16);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        mob.setHealth(mob.getMaxHealth());
        return mob;
    }

    @GameTest(template = "ddt_large")
    public static void runeBlastAddsFullDamageAfterMelee(GameTestHelper helper) {
        checkDamage(helper, Experiment036.ITEM.toStack(), 7);
    }

    @GameTest(template = "ddt_large")
    public static void runeBlastSurvivesStrongerMeleeHit(GameTestHelper helper) {
        checkDamage(helper, Experiment041.ITEM.toStack(), 96);
    }

    private static void checkDamage(GameTestHelper helper, ItemStack weapon, float melee) {
        var player = new Fighter(helper, weapon, melee);
        var primary = target(helper, 16);
        var nearby = target(helper, 19);
        var recovering = target(helper, 13);
        recovering.hurt(recovering.damageSources().generic(), 96);
        float before = recovering.getHealth();
        var blasts = new ArrayList<Explosion>();
        Consumer<ExplosionEvent.Detonate> record = event -> blasts.add(event.getExplosion());
        NeoForge.EVENT_BUS.addListener(ExplosionEvent.Detonate.class, record);
        try {
            player.attack(primary);
        } finally {
            NeoForge.EVENT_BUS.unregister(record);
        }
        helper.assertTrue(blasts.size() == 1 && UpgradeSlot.ingredient(weapon).isEmpty(), "近战应引爆并消耗一枚符文。");
        var explosion = blasts.getFirst();
        var calculator = new ExplosionDamageCalculator();
        float blast = calculator.getEntityDamageAmount(explosion, primary);
        helper.assertTrue(
                Math.abs(primary.getMaxHealth() - primary.getHealth() - melee - blast) < 0.001F,
                "直接命中目标应分别承受完整的近战与爆炸伤害。");
        helper.assertTrue(
                Math.abs(nearby.getMaxHealth()
                                - nearby.getHealth()
                                - calculator.getEntityDamageAmount(explosion, nearby))
                        < 0.001F,
                "周围生物应只承受正常的爆炸伤害。");
        helper.assertTrue(recovering.getHealth() == before, "周围生物原有的受击冷却应继续生效。");
        helper.assertFalse(primary.hurt(primary.damageSources().generic(), 1), "爆炸后应保留受击冷却。");
        helper.succeed();
    }

    @GameTest(template = "ddt_large")
    public static void swordBlastHitsBeeAtEyeLevel(GameTestHelper helper) {
        checkCenteredEyes(helper, Experiment036.ITEM.toStack(), 7, helper.spawn(EntityType.BEE, 16, 16, 16));
    }

    @GameTest(template = "ddt_large")
    public static void axeBlastHitsGhastFruityAtEyeLevel(GameTestHelper helper) {
        checkCenteredEyes(
                helper, Experiment041.ITEM.toStack(), 9, helper.spawn(GhastFruity.GHASTFRUITY.get(), 16, 16, 16));
    }

    /** 保留实际眼高与生命值，核对直接命中后由原版爆炸造成的第二次扣血。 */
    private static void checkCenteredEyes(GameTestHelper helper, ItemStack weapon, float melee, LivingEntity target) {
        var player = new Fighter(helper, weapon, melee);
        Vec3 center = target.getBoundingBox().getCenter();
        helper.assertTrue(target.getEyePosition().distanceToSqr(center) == 0, "测试目标的眼位必须与身体中心重合。");
        float initial = target.getHealth();
        var attacks = new ArrayList<Float>();
        var blasts = new ArrayList<Float>();
        Consumer<LivingDamageEvent.Post> record = event -> {
            if (event.getEntity() != target || event.getSource().getEntity() != player) return;
            if (event.getSource().is(DamageTypeTags.IS_EXPLOSION)) blasts.add(event.getNewDamage());
            else attacks.add(event.getNewDamage());
        };
        NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, record);
        try {
            player.attack(target);
        } finally {
            NeoForge.EVENT_BUS.unregister(record);
        }
        helper.assertTrue(initial > melee && attacks.equals(List.of(melee)), "近战本身不应杀死目标。");
        helper.assertTrue(
                blasts.size() == 1 && blasts.getFirst() >= initial - melee && target.getHealth() == 0,
                "眼位与身体中心重合时，主目标仍应承受一次爆炸伤害。");
        helper.succeed();
    }

    @GameTest(template = "ddt_large")
    public static void creativeSweepDetonatesOnceAndHonorsBlastProtection(GameTestHelper helper) {
        var weapon = Experiment036.ITEM.toStack();
        var player = new Fighter(helper, weapon, 7);
        player.setGameMode(GameType.CREATIVE);
        var primary = target(helper, 16);
        var secondary = target(helper, 17);
        var blasts = new ArrayList<Explosion>();
        Consumer<ExplosionEvent.Detonate> protect = event -> {
            blasts.add(event.getExplosion());
            event.getAffectedEntities().remove(primary);
            event.getAffectedEntities().remove(secondary);
        };
        NeoForge.EVENT_BUS.addListener(ExplosionEvent.Detonate.class, protect);
        try {
            player.attack(primary);
        } finally {
            NeoForge.EVENT_BUS.unregister(protect);
        }
        helper.assertTrue(primary.getHealth() == 393 && secondary.getHealth() == 399, "爆炸保护应保留原版近战与横扫伤害。");
        helper.assertTrue(
                blasts.size() == 1 && UpgradeSlot.get(weapon) == TowerRune.EXPERIMENT_052, "创造模式的一次横扫只应引爆一次，并保留符文。");
        helper.assertFalse(primary.hurt(primary.damageSources().generic(), 1), "被排除在爆炸之外的目标应保留近战受击冷却。");
        helper.succeed();
    }
}
