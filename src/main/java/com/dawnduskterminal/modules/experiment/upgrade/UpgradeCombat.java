package com.dawnduskterminal.modules.experiment.upgrade;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.item.FireJetProcess;
import com.dawnduskterminal.modules.experiment.item.GhastTrapProcess;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.registry.ModEffects;
import com.dawnduskterminal.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.SweepAttackEvent;

import java.util.Comparator;
import java.util.List;

/** 高塔武器的近战强化。方块遮挡只对重现符文失效。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class UpgradeCombat {
    private static final int SMOKE_TICKS = 5 * 20;
    private static final int SILENCE_TICKS = 9 * 20;
    private static final ThreadLocal<TrapStrike> STRIKE = new ThreadLocal<>();

    private UpgradeCombat() {}

    /** 只缩放本次特定目标的伤害，且仅在实际扣血后施加牵引。 */
    private static final class TrapStrike {
        final ServerPlayer player;
        final LivingEntity target;
        boolean landed;

        TrapStrike(ServerPlayer player, LivingEntity target) {
            this.player = player;
            this.target = target;
        }
    }

    /** 此入口处理挥空及对墙挥剑。直接命中实体时由原版发起攻击。 */
    public static void swing(ServerPlayer player) {
        if (!player.isAlive()
                || player.isSpectator()
                || player.isUsingItem()
                || STRIKE.get() != null
                || player.getAttackStrengthScale(0) == 0) return;
        var stack = player.getMainHandItem();
        TowerRune rune = UpgradeSlot.get(stack);
        if (!stack.is(Experiment036.ITEM)) {
            if (rune == TowerRune.GHAST_TRAP) {
                UpgradeTools.pullOnMiss(player);
                player.resetAttackStrengthTicker();
            }
            return;
        }
        if (rune == TowerRune.GHAST_TRAP) {
            trap(player);
        } else if (rune == TowerRune.REAPPEARING_BLOCK) {
            var targets = alongRay(
                    player, player.getEyePosition().add(player.getLookAngle().scale(player.entityInteractionRange())));
            if (!targets.isEmpty()) player.attack(targets.getFirst());
        } else {
            return;
        }
        player.resetAttackStrengthTicker();
    }

    private static List<LivingEntity> alongRay(ServerPlayer player, Vec3 end) {
        Vec3 eye = player.getEyePosition();
        var targets = player.serverLevel()
                .getEntitiesOfClass(
                        LivingEntity.class,
                        new AABB(eye, end).inflate(1.0),
                        candidate -> candidate != player
                                && candidate.isAlive()
                                && !candidate.isSpectator()
                                && candidate.isPickable()
                                && candidate.isAttackable()
                                && !player.isAlliedTo(candidate)
                                && (!(candidate instanceof Player other) || player.canHarmPlayer(other)));
        targets.removeIf(target -> {
            var box = target.getBoundingBox().inflate(target.getPickRadius());
            return !box.contains(eye) && box.clip(eye, end).isEmpty();
        });
        targets.sort(
                Comparator.comparingDouble(target -> target.getBoundingBox().distanceToSqr(eye)));
        return targets;
    }

    public static Vec3 trapEndpoint(ServerPlayer player) {
        // 原版 pick 采用生物的头部朝向。服务端收到移动封包后，头部朝向可能仍滞后一刻。
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(GhastTrapProcess.LENGTH));
        return player.serverLevel()
                .clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player))
                .getLocation();
    }

    private static void trap(ServerPlayer player) {
        Vec3 end = trapEndpoint(player);
        var targets = alongRay(player, end);
        boolean landed = false;
        if (!targets.isEmpty()) {
            LivingEntity target = targets.getFirst();
            if (player.canInteractWithEntity(target, 0)) return;
            end = target.getBoundingBox().getCenter();
            // 沿用原版攻击流程，以保留附魔、耐久、攻击蓄力与命中事件。
            TrapStrike strike = new TrapStrike(player, target);
            STRIKE.set(strike);
            try {
                player.attack(target);
            } finally {
                STRIKE.remove();
            }
            if (strike.landed) {
                double resistance = target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
                Vec3 pull = player.position().subtract(target.position()).scale(GhastTrapProcess.PULL);
                target.setDeltaMovement(target.getDeltaMovement().lerp(pull.add(0, 0.22, 0), 1 - resistance));
                target.hurtMarked = true;
                landed = true;
            }
        }
        if (attract(player, end) || landed) {
            trapParticles(player, end);
            player.serverLevel().playSound(null, player, ModSounds.TRAP_ON_3.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        }
    }

    /** 在护甲结算之前缩放包含附魔和蓄力的本次近战伤害。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void scaleTrapDamage(LivingIncomingDamageEvent event) {
        var strike = STRIKE.get();
        if (strike != null
                && event.getSource().is(DamageTypes.PLAYER_ATTACK)
                && event.getSource().getDirectEntity() == strike.player
                && event.getEntity() == strike.target) {
            event.setAmount(event.getAmount() * 0.4F);
        }
    }

    /** 掉落物只参与牵引，不进入近战伤害判定。 */
    public static boolean attract(ServerPlayer player, Vec3 target) {
        Vec3 eye = player.getEyePosition();
        Vec3 center = player.position().add(0, 0.75, 0);
        boolean attracted = false;
        for (var item :
                player.serverLevel().getEntitiesOfClass(ItemEntity.class, new AABB(eye, target).inflate(1.25))) {
            AABB box = item.getBoundingBox().inflate(1.0);
            if ((!box.contains(target) && box.clip(eye, target).isEmpty())
                    || eye.distanceToSqr(item.position()) > GhastTrapProcess.LENGTH * GhastTrapProcess.LENGTH
                    || !player.hasLineOfSight(item)) continue;
            item.setDeltaMovement(center.subtract(item.position()).scale(GhastTrapProcess.PULL));
            item.hasImpulse = true;
            attracted = true;
        }
        return attracted;
    }

    /** 暮色森林的陷阱粒子从中心加偏移量处向中心收束。 */
    public static void trapParticles(ServerPlayer player, Vec3 target) {
        Vec3 center = player.getEyePosition().add(player.getLookAngle().scale(GhastTrapProcess.TRAP_OFFSET));
        var random = player.getRandom();
        for (int i = 0; i < 5; i++) {
            Vec3 offset = target.subtract(center).offsetRandom(random, 0.85F);
            player.serverLevel()
                    .sendParticles(
                            GhastTrapProcess.TRAP_PARTICLE,
                            center.x,
                            center.y,
                            center.z,
                            0,
                            offset.x,
                            offset.y,
                            offset.z,
                            1.0);
        }
    }

    /** 普通命中与穿墙命中共用一次横扫判定及攻击蓄力。 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSweep(SweepAttackEvent event) {
        var stack = event.getEntity().getMainHandItem();
        TowerRune rune = UpgradeSlot.get(stack);
        if (rune == TowerRune.ENCASED_FIRE_JET) {
            event.setSweeping(false);
            return;
        }
        if (!stack.is(Experiment036.ITEM)) return;
        if (rune == TowerRune.GHAST_TRAP && STRIKE.get() != null) {
            event.setSweeping(false);
        }
        if (rune != TowerRune.REAPPEARING_BLOCK) return;
        event.setSweeping(false);
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Vec3 end = player.getEyePosition().add(player.getLookAngle().scale(player.entityInteractionRange()));
        var source = player.damageSources().playerAttack(player);
        for (var target : alongRay(player, end)) {
            if (target != event.getTarget()
                    && CommonHooks.onPlayerAttackTarget(player, target)
                    && target.hurt(source, meleeDamage(player, target))) {
                EnchantmentHelper.doPostAttackEffects(player.serverLevel(), target, source);
            }
        }
    }

    private static float meleeDamage(ServerPlayer player, LivingEntity target) {
        var source = player.damageSources().playerAttack(player);
        float strength = player.getAttackStrengthScale(0.5F);
        float base = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float bonus = EnchantmentHelper.modifyDamage(player.serverLevel(), player.getWeaponItem(), target, source, base)
                - base;
        return base * (0.2F + strength * strength * 0.8F) + bonus * strength;
    }

    @SubscribeEvent
    public static void afterMelee(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0
                || !event.getSource().is(DamageTypes.PLAYER_ATTACK)
                || !(event.getSource().getDirectEntity() instanceof ServerPlayer player)) return;
        var stack = player.getMainHandItem();
        LivingEntity hit = event.getEntity();
        switch (UpgradeSlot.get(stack)) {
            case GHAST_TRAP -> {
                var strike = STRIKE.get();
                if (strike != null && player == strike.player && hit == strike.target) strike.landed = true;
            }
            // 本次近战已结算直接命中的目标。对其他敌怪分别计算攻击蓄力与附魔加成。
            case ENCASED_FIRE_JET ->
                FireJetProcess.fireReactRing(
                        player.serverLevel(), player, target -> target == hit ? 0.0F : meleeDamage(player, target));
            case ENCASED_SMOKER -> smoke(player, hit);
            case EXPERIMENT_065 -> {
                if (stack.is(Experiment036.ITEM)) silence(hit);
            }
            default -> {}
        }
    }

    private static void smoke(ServerPlayer player, LivingEntity hit) {
        Vec3 center = hit.getBoundingBox().getCenter();
        var level = player.serverLevel();
        level.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y, center.z, 48, 0.85, 0.6, 0.85, 0.03);
        for (var target : level.getEntitiesOfClass(
                LivingEntity.class,
                AABB.ofSize(center, 4, 4, 4),
                mob -> mob != player
                        && mob.isAlive()
                        && !mob.isSpectator()
                        && !player.isAlliedTo(mob)
                        && (!(mob instanceof Player other) || player.canHarmPlayer(other)))) {
            target.addEffect(new MobEffectInstance(ModEffects.SMOKE, SMOKE_TICKS), player);
        }
    }

    public static void silence(LivingEntity target) {
        target.addEffect(new MobEffectInstance(ModEffects.SILENCE, SILENCE_TICKS));
    }
}
