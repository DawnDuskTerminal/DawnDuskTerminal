package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.creature.ghast.GhastEliteTear;
import com.dawnduskterminal.modules.creature.ghast.GhastFruityEntity;
import com.dawnduskterminal.modules.creature.ghast.GhastKin;
import com.dawnduskterminal.modules.creature.ghast.GhastVoice;
import com.dawnduskterminal.modules.creature.ghast.content.Ghasbigail;
import com.dawnduskterminal.modules.creature.ghast.content.Ghaslime;
import com.dawnduskterminal.modules.creature.ghast.content.GhastElite;
import com.dawnduskterminal.modules.creature.ghast.content.GhastFruity;
import com.dawnduskterminal.modules.creature.ghast.content.Ghayelliupiter;
import com.dawnduskterminal.modules.creature.ghast.content.TestGhast592;
import com.dawnduskterminal.modules.creature.ghast.content.TowerGhast;
import com.dawnduskterminal.modules.experiment.e052.CarminiteShrapnelEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFEntities;

import java.util.List;
import java.util.UUID;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class GhastKinTests {
    private GhastKinTests() {}

    @GameTest(template = "ddt_large", batch = "ghast_kin")
    public static void sharedDamageAndReflection(GameTestHelper h) {
        var level = h.getLevel();
        List<Mob> members = List.of(
                GhastElite.GHAST_ELITE.get().create(level),
                GhastFruity.GHASTFRUITY.get().create(level),
                Ghasbigail.DRONE.get().create(level),
                Ghayelliupiter.MOTHER.get().create(level),
                Ghaslime.ENTITY.get().create(level),
                Ghaslime.HATCHLING.get().create(level),
                TowerGhast.TOWER_GHAST.get().create(level),
                TestGhast592.ENTITY.get().create(level),
                TFEntities.CARMINITE_GHASTLING.get().create(level),
                EntityType.GHAST.create(level));
        for (Mob victim : members) {
            for (Mob attacker : members) {
                h.assertTrue(GhastKin.isKin(attacker, victim), "所有恶魂都应当属于同族。");
                float health = victim.getHealth();
                h.assertFalse(victim.hurt(level.damageSources().mobAttack(attacker), 2), "同族近战不应当生效。");
                var shot = Ghaslime.FIREBALL.get().create(level);
                shot.setOwner(attacker);
                shot.setDeltaMovement(1, 0, 0);
                h.assertFalse(victim.hurt(level.damageSources().explosion(shot, attacker), 2), "同族爆炸不应当生效。");
                h.assertTrue(victim.getHealth() == health, "同族攻击不得扣除生命值。");
                if (victim == attacker) continue;
                var event = new ProjectileImpactEvent(shot, new EntityHitResult(victim));
                NeoForge.EVENT_BUS.post(event);
                h.assertTrue(
                        event.isCanceled()
                                && shot.getOwner() == victim
                                && shot.getDeltaMovement().x < 0
                                && !shot.getBoundingBox().intersects(victim.getBoundingBox()),
                        "每种恶魂都应当能够反射同族的非大型火球。");
            }
        }
        var pig = EntityType.PIG.create(level);
        var target = members.getFirst();
        h.assertTrue(target.hurt(level.damageSources().mobAttack(pig), 1), "非同族攻击仍应当生效。");
        var projectile = new Snowball(level, pig);
        var hit = new ProjectileImpactEvent(projectile, new EntityHitResult(target));
        NeoForge.EVENT_BUS.post(hit);
        h.assertFalse(hit.isCanceled(), "非同族普通射弹不应当被反射。");
        projectile.setOwner(members.getLast());
        var second = new ProjectileImpactEvent(projectile, new EntityHitResult(target));
        NeoForge.EVENT_BUS.post(second);
        h.assertTrue(second.isCanceled() && projectile.getOwner() == target, "新增射弹无需逐类注册反射事件。");
        h.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "ghast_kin")
    public static void shrapnelKeepsFamilyAfterOwnerRemoval(GameTestHelper h) {
        var level = h.getLevel();
        var owner = h.spawnWithNoFreeWill(GhastFruity.GHASTFRUITY.get(), 6, 6, 6);
        var target = h.spawnWithNoFreeWill(Ghasbigail.DRONE.get(), 10, 6, 6);
        owner.discard();
        CarminiteShrapnelEntity.launch(level, owner.getX(), owner.getY(), owner.getZ(), owner);
        var shot = level.getEntitiesOfClass(
                        CarminiteShrapnelEntity.class, owner.getBoundingBox().inflate(2))
                .getFirst();
        h.assertFalse(target.hurt(level.damageSources().explosion(shot, null), 4), "自爆后的碎片仍应当保留同族身份。");
        var event = new ProjectileImpactEvent(shot, new EntityHitResult(target));
        NeoForge.EVENT_BUS.post(event);
        h.assertTrue(event.isCanceled() && shot.getOwner() == target, "自爆恶果的碎片应当可以反射。");
        shot.discard();
        h.succeed();
    }

    /**
     * 恶魂史莱姆两个形态的那一声按恶果的常驻音收窄到 24 格（音量 1.5），其余恶魂系仍按原版恶魂的 5（80 格）。
     *
     * <p>客户端按 {@code max(音量, 1) × 衰减距离} 算可听半径，{@code sounds.json} 未写
     * {@code attenuation_distance} 的事件衰减距离为 16，于是一个音量对应 16 格。
     * 史莱姆本体的常驻音、受伤、死亡走 {@code Slime#getSoundVolume()}（0.4 × 体型），不在本条之列。
     */
    @GameTest(template = "ddt_empty", batch = "ghast_kin")
    public static void ownerlessPlayerTearIsNotFamily(GameTestHelper h) {
        var level = h.getLevel();
        var playerTear = new GhastEliteTear(GhastElite.GHAST_ELITE_TEAR.get(), level);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        playerTear.setOwner(player);
        CompoundTag saved = playerTear.saveWithoutId(new CompoundTag());
        saved.putUUID("Owner", UUID.randomUUID());
        playerTear.load(saved);
        h.assertTrue(playerTear.getOwner() == null, "加载后发射者应不可解析");
        h.assertFalse(GhastKin.isFamilyShot(playerTear), "玩家射出的泪滴在发射者消失后不得被当作同族射弹");
        var weatherTear = new GhastEliteTear(GhastElite.GHAST_ELITE_TEAR.get(), level);
        weatherTear.setPos(h.absolutePos(new BlockPos(4, 4, 4)).getCenter());
        h.assertTrue(level.addFreshEntity(weatherTear), "白地泪雨应当能生成");
        h.assertTrue(GhastKin.isFamilyShot(weatherTear), "白地泪雨生成的无主泪滴应当标记为同族射弹");
        weatherTear.discard();
        playerTear.discard();
        player.discard();
        h.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "ghast_kin")
    public static void slimeVoiceMatchesGhastFruity(GameTestHelper h) {
        var level = h.getLevel();
        var slime = Ghaslime.ENTITY.get().create(level);
        var hatchling = Ghaslime.HATCHLING.get().create(level);
        var fruity = GhastFruity.GHASTFRUITY.get().create(level);
        var vanilla = EntityType.GHAST.create(level);
        h.assertTrue(
                GhastVoice.SLIME_VOLUME == GhastFruityEntity.VOICE_VOLUME,
                "恶魂史莱姆的音量应当就是恶果常驻音的值，实测 " + GhastVoice.SLIME_VOLUME);
        h.assertTrue(
                Math.abs(GhastVoice.SLIME_VOLUME * 16.0F - 24.0F) < 1.0E-6F,
                "恶魂史莱姆的那一声应当只传 24 格，实测 " + GhastVoice.SLIME_VOLUME * 16.0F);
        h.assertTrue(
                GhastVoice.volumeFor(slime) == GhastVoice.SLIME_VOLUME
                        && GhastVoice.volumeFor(hatchling) == GhastVoice.SLIME_VOLUME,
                "恶魂史莱姆两个形态的蓄力、喷吐与反弹都应当收窄。");
        h.assertTrue(
                Math.abs(hatchling.getSoundVolume() - GhastVoice.SLIME_VOLUME) < 1.0E-6F,
                "小形态的常驻音、受伤、死亡应当收窄，实测 " + hatchling.getSoundVolume());
        h.assertTrue(
                GhastVoice.VOLUME == 5.0F
                        && GhastVoice.volumeFor(fruity) == GhastVoice.VOLUME
                        && GhastVoice.volumeFor(vanilla) == GhastVoice.VOLUME,
                "其余恶魂系的那一声应当仍是原版恶魂的 5（80 格）。");
        slime.discard();
        hatchling.discard();
        fruity.discard();
        vanilla.discard();
        h.succeed();
    }
}
