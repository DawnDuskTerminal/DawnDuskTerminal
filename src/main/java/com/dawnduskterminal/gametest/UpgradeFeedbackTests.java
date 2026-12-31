package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.content.Experiment041;
import com.dawnduskterminal.modules.experiment.entity.CarminiteBallEntity;
import com.dawnduskterminal.modules.experiment.entity.CarminiteFieldEntity;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeCombat;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeSlot;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.modules.terrain.content.TowerRunes;
import com.dawnduskterminal.registry.EffectRegistry;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFParticleType;
import twilightforest.init.TFSounds;

import java.util.ArrayList;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UpgradeFeedbackTests {
    private UpgradeFeedbackTests() {}

    @GameTest(template = "ddt_empty")
    public static void silencePreservesCarminiteImpactAndField(GameTestHelper helper) {
        var level = helper.getLevel();
        var shooter = helper.spawn(EntityType.ZOMBIE, 7, 3, 2);
        var victim = helper.spawn(EntityType.IRON_GOLEM, 7, 3, 10);
        var shot = new CarminiteBallEntity(level, shooter, null);
        shot.setPos(victim.getX(), victim.getY(0.5), victim.getZ() - 1.5);
        shot.setDeltaMovement(0, 0, 2);
        helper.assertTrue(level.addFreshEntity(shot), "沉默前应能发射砷铅铁弹。");
        UpgradeCombat.silence(shooter);
        helper.assertFalse(level.addFreshEntity(new CarminiteBallEntity(level, shooter, null)), "沉默期间不得发射新的砷铅铁弹。");
        shot.tick();
        float afterImpact = victim.getHealth();
        helper.assertTrue(afterImpact < victim.getMaxHealth(), "沉默前发射的砷铅铁弹仍应造成直击伤害。");
        var fields = level.getEntitiesOfClass(
                CarminiteFieldEntity.class, victim.getBoundingBox().inflate(3));
        helper.assertTrue(shot.isRemoved() && fields.size() == 1, "砷铅铁弹应命中目标并生成反应场。");
        var field = fields.getFirst();
        victim.invulnerableTime = 0;
        field.tick();
        helper.assertTrue(
                shooter.hasEffect(EffectRegistry.SILENCE) && victim.getHealth() < afterImpact,
                "发射者仍被沉默时，先前射弹产生的反应场也应造成伤害。");
        var damage = victim.getLastDamageSource();
        helper.assertTrue(
                damage != null && damage.getEntity() == shooter && damage.getDirectEntity() == field,
                "反应场应保留施放者与直接伤害来源。");
        helper.succeed();
    }

    /** 从实际近战入口记录服务端发出的音效，未造成伤害的攻击不应提前播放。 */
    @GameTest(template = "ddt_empty")
    public static void fireJetAndSmokerPlayAtTheirSource(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "tower_feedback"));
        player.moveTo(helper.absoluteVec(new Vec3(7.5, 3, 5.5)), 0, 0);
        var sword = Experiment036.ITEM.toStack();
        var axe = Experiment041.ITEM.toStack();
        UpgradeSlot.install(sword, new ItemStack(TowerRunes.block(TowerRune.ENCASED_FIRE_JET)));
        UpgradeSlot.install(axe, new ItemStack(TowerRunes.block(TowerRune.ENCASED_SMOKER)));
        var first = helper.spawn(EntityType.PIG, 7, 3, 7);
        var played = new ArrayList<PlayLevelSoundEvent.AtPosition>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getLevel() != level || event.getSound() == null) return;
            var sound = event.getSound().value();
            if (sound == SoundEvents.LAVA_POP
                    || sound == SoundEvents.GHAST_SHOOT
                    || sound == TFSounds.SMOKER_START.get()) {
                played.add(event);
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listener);
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, sword);
            first.setInvulnerable(true);
            player.attack(first);
            helper.assertTrue(played.isEmpty(), "未造成伤害时不得播放预热音。");
            first.setInvulnerable(false);
            Vec3 muzzle = player.getEyePosition().add(player.getLookAngle());
            var fire = UpgradePacketProbe.capture(player, () -> player.attack(first));
            helper.assertTrue(
                    fire.stream()
                            .anyMatch(packet -> packet instanceof ClientboundLevelParticlesPacket lava
                                    && lava.getParticle() == ParticleTypes.LAVA
                                    && lava.getCount() == 8
                                    && new Vec3(lava.getX(), lava.getY(), lava.getZ()).distanceToSqr(muzzle) < 1.0E-8),
                    "射焰符文应在枪口发出八颗熔岩粒子。");
            helper.assertTrue(
                    fire.stream()
                                    .filter(packet -> packet instanceof ClientboundLevelParticlesPacket flame
                                            && flame.getParticle() == ParticleTypes.FLAME
                                            && flame.getCount() == 0)
                                    .count()
                            == 24,
                    "射焰符文应沿圆周发出二十四颗定向火焰粒子。");
            helper.assertTrue(played.size() == 2, "一次射焰符文攻击应各播放一次预热音与喷射音。");
            var pop = played.getFirst();
            helper.assertTrue(
                    pop.getSound().value() == SoundEvents.LAVA_POP
                            && pop.getSource() == SoundSource.BLOCKS
                            && pop.getPosition().distanceToSqr(muzzle) < 1.0E-8
                            && pop.getNewVolume() >= 0.2F
                            && pop.getNewVolume() <= 0.4F
                            && pop.getNewPitch() >= 0.9F
                            && pop.getNewPitch() <= 1.05F,
                    "射焰符文的预热音应与 043 的位置、音量和音高一致。");
            var jet = played.getLast();
            helper.assertTrue(
                    jet.getSound().value() == SoundEvents.GHAST_SHOOT
                            && jet.getSource() == SoundSource.PLAYERS
                            && jet.getPosition().distanceToSqr(muzzle) < 1.0E-8
                            && jet.getNewVolume() == 0.55F
                            && jet.getNewPitch() >= 0.9F
                            && jet.getNewPitch() <= 1.0F
                            && jet.getSound().value().getRange(jet.getNewVolume()) == 16.0F,
                    "喷射音应从枪口按玩家音量播放，传播范围应为十六格。");
            player.setItemInHand(InteractionHand.MAIN_HAND, axe);
            var second = helper.spawn(EntityType.PIG, 8, 3, 7);
            Vec3 center = second.getBoundingBox().getCenter();
            var cloud = UpgradePacketProbe.capture(player, () -> player.attack(second));
            helper.assertTrue(
                    cloud.stream()
                            .anyMatch(packet -> packet instanceof ClientboundLevelParticlesPacket particles
                                    && particles.getParticle() == TFParticleType.HUGE_SMOKE.get()
                                    && particles.getCount() > 0
                                    && new Vec3(particles.getX(), particles.getY(), particles.getZ())
                                                    .distanceToSqr(center)
                                            < 1.0E-8),
                    "命中处应发出暮色森林烟雾方块的大烟雾粒子。");
            helper.assertTrue(played.size() == 3, "一次烟雾符文攻击应仅播放一次启动音。");
            var smoke = played.getLast();
            helper.assertTrue(
                    smoke.getSound().value() == TFSounds.SMOKER_START.get()
                            && smoke.getSource() == SoundSource.BLOCKS
                            && smoke.getPosition().distanceToSqr(center) < 1.0E-8
                            && smoke.getNewVolume() == 0.3F
                            && smoke.getNewPitch() == 0.6F,
                    "烟雾方块的启动音应在命中处按原音量和音高播放。");
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        helper.succeed();
    }
}
