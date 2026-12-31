package com.dawnduskterminal.modules.experiment.upgrade;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.mixin.ProjectileAccess;
import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.e052.CarminiteShrapnelEntity;
import com.dawnduskterminal.modules.experiment.e052.Experiment052Block;
import com.dawnduskterminal.modules.experiment.entity.CarminiteBallEntity;
import com.dawnduskterminal.modules.experiment.item.FireJetProcess;
import com.dawnduskterminal.modules.experiment.item.GhastTrapProcess;
import com.dawnduskterminal.modules.material.entity.TransformationPowderEntity;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.registry.EffectRegistry;
import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.ThrownExperienceBottle;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.SweepAttackEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/** 高塔武器的近战强化。方块遮挡只对重现符文失效。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class UpgradeCombat {
    private static final double TRAP_MARGIN = 1.0;
    private static final double SMOKE_RADIUS = 3.0;
    private static final int SMOKE_TICKS = 5 * 20;
    private static final int SILENCE_TICKS = 9 * 20;
    // 主目标与横扫、火环共用同一个伤害来源，每次挥击只触发一次符文。
    private static final Set<DamageSource> TRIGGERED_SWINGS = Collections.newSetFromMap(new WeakHashMap<>());
    private static final ThreadLocal<TrapStrike> STRIKE = new ThreadLocal<>();

    private UpgradeCombat() {}

    /** 跨维度重建时，实体的刻数归零，但原版保留了首次发射标记。 */
    static boolean alreadyFired(Projectile shot) {
        return shot.tickCount != 0 || ((ProjectileAccess) shot).ddt$hasBeenShot();
    }

    /** 沉默和重现仅在主动发射时判定。派生弹体与已经飞行的射弹沿用原攻击。 */
    static boolean isNewAttack(Projectile shot) {
        if (alreadyFired(shot)
                || shot instanceof CarminiteShrapnelEntity
                || (shot instanceof CarminiteBallEntity ball && ball.isSplitBall())
                || shot instanceof TransformationPowderEntity
                || shot instanceof FishingHook
                || shot instanceof ThrownEnderpearl
                || shot instanceof ThrownExperienceBottle
                || (shot instanceof FireworkRocketEntity rocket && !rocket.isShotAtAngle())) return false;
        return !(shot instanceof ThrownPotion potion) || isOffensivePotion(potion.getItem());
    }

    static boolean isOffensivePotion(ItemStack stack) {
        var contents = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        for (var effect : contents.getAllEffects()) {
            if (!effect.getEffect().value().isBeneficial()) return true;
        }
        return false;
    }

    /** 仅记录本次攻击的实际命中结果，避免牵引免疫伤害或取消攻击的目标。 */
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
        if (!UpgradeSlot.isHandGear(stack)) return;
        switch (UpgradeSlot.get(stack)) {
            case GHAST_TRAP -> {
                if (stack.is(Experiment036.ITEM)) trap(player);
                else UpgradeTools.pullOnMiss(player);
            }
            case REAPPEARING_BLOCK -> {
                if (!stack.is(Experiment036.ITEM)) return;
                // 原版攻击处理首个目标，横扫事件在同一次蓄力下处理其余目标。
                var targets = inFront(player);
                if (!targets.isEmpty()) player.attack(targets.getFirst());
            }
            case ENCASED_FIRE_JET -> {
                if (SilenceEffect.blocksLaunch(player)) return;
                ArmorUpgrades.reveal(player);
                fireRing(player, null, player.damageSources().playerAttack(player));
            }
            case ENCASED_SMOKER -> {
                if (SilenceEffect.blocksLaunch(player)) return;
                ArmorUpgrades.reveal(player);
                smoke(player, player.getEyePosition().add(player.getLookAngle().scale(1.5)));
            }
            default -> {
                return;
            }
        }
        player.resetAttackStrengthTicker();
    }

    private static boolean canStrike(ServerPlayer player, LivingEntity target) {
        return target != player
                && target.isAlive()
                && !target.isSpectator()
                && target.isPickable()
                && target.isAttackable()
                && !player.isAlliedTo(target)
                && (!(target instanceof Player other) || player.canHarmPlayer(other));
    }

    /** 以视线为正前方，距离沿用原版从眼睛至目标碰撞箱的触及判定。重现不受方块遮挡。 */
    private static List<LivingEntity> inFront(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        var targets = player.serverLevel()
                .getEntitiesOfClass(
                        LivingEntity.class,
                        new AABB(eye, eye).inflate(player.entityInteractionRange()),
                        target -> canStrike(player, target)
                                && player.canInteractWithEntity(target, 0)
                                && target.getBoundingBox()
                                                .getCenter()
                                                .subtract(eye)
                                                .dot(look)
                                        > 1.0E-6);
        targets.sort(
                Comparator.comparingDouble(target -> target.getBoundingBox().distanceToSqr(eye)));
        return targets;
    }

    /** 优先选择准星直接指向的目标。仅在瞄偏时放宽命中箱，并单独检查目标方向的遮挡。 */
    @Nullable
    private static LivingEntity trapTarget(ServerPlayer player, Vec3 end) {
        Vec3 eye = player.getEyePosition();
        var candidates = player.serverLevel()
                .getEntitiesOfClass(
                        LivingEntity.class,
                        new AABB(eye, end).inflate(TRAP_MARGIN),
                        target -> canStrike(player, target));
        LivingEntity exact = null;
        LivingEntity nearby = null;
        double exactDistance = Double.POSITIVE_INFINITY;
        double nearbyDistance = Double.POSITIVE_INFINITY;
        for (var target : candidates) {
            AABB bounds = target.getBoundingBox();
            double distance = bounds.distanceToSqr(eye);
            if (distance > GhastTrapProcess.LENGTH * GhastTrapProcess.LENGTH) continue;
            AABB box = bounds.inflate(target.getPickRadius());
            var hit = box.clip(eye, end);
            if (hit.isPresent() || box.contains(eye)) {
                double at = hit.orElse(eye).distanceToSqr(eye);
                if (at < exactDistance) {
                    exact = target;
                    exactDistance = at;
                }
            } else if (exact == null
                    && distance < nearbyDistance
                    && !player.canInteractWithEntity(target, 0)
                    && box.inflate(TRAP_MARGIN).clip(eye, end).isPresent()
                    && player.hasLineOfSight(target)) {
                nearby = target;
                nearbyDistance = distance;
            }
        }
        return exact != null ? exact : nearby;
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
        LivingEntity target = trapTarget(player, end);
        boolean landed = false;
        if (target != null) {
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
        Vec3 drop = TrapItemPull.capture(player, end);
        if (landed || drop != null) {
            trapParticles(player, landed ? end : drop);
            player.serverLevel()
                    .playSound(null, player, SoundRegistry.TRAP_ON_3.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        }
    }

    /** 暮色森林粒子从中心加偏移处出发。每颗粒子各自在到达玩家之前结束。 */
    public static void trapParticles(ServerPlayer player, Vec3 target) {
        Vec3 eye = player.getEyePosition();
        var random = player.getRandom();
        for (int i = 0; i < 5; i++) {
            Vec3 start = target.offsetRandom(random, 0.85F);
            double distance = start.distanceTo(eye);
            if (distance <= GhastTrapProcess.TRAP_OFFSET) continue;
            double fraction = Math.min(0.45 + random.nextDouble() * 0.30, 1 - GhastTrapProcess.TRAP_OFFSET / distance);
            Vec3 end = start.lerp(eye, fraction);
            Vec3 offset = start.subtract(end);
            player.serverLevel()
                    .sendParticles(
                            GhastTrapProcess.TRAP_PARTICLE, end.x, end.y, end.z, 0, offset.x, offset.y, offset.z, 1.0);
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
        var source = player.damageSources().playerAttack(player);
        for (var target : inFront(player)) {
            if (target != event.getTarget()
                    && CommonHooks.onPlayerAttackTarget(player, target)
                    && target.hurt(source, meleeDamage(player, target, source))) {
                EnchantmentHelper.doPostAttackEffects(player.serverLevel(), target, source);
            }
        }
    }

    /** 沿用 Player.attack 的顺序，暴击倍率只作用于基础伤害，附魔按目标单独计算。 */
    private static float meleeDamage(ServerPlayer player, LivingEntity target, DamageSource source) {
        float strength = player.getAttackStrengthScale(0.5F);
        var weapon = player.getWeaponItem();
        float base = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float bonus = EnchantmentHelper.modifyDamage(player.serverLevel(), weapon, target, source, base) - base;
        base *= 0.2F + strength * strength * 0.8F;
        base += weapon.getItem().getAttackDamageBonus(target, base, source);
        boolean falling = strength > 0.9F
                && player.fallDistance > 0.0F
                && !player.onGround()
                && !player.onClimbable()
                && !player.isInWater()
                && !player.hasEffect(MobEffects.BLINDNESS)
                && !player.isPassenger()
                && !player.isSprinting();
        var critical = CommonHooks.fireCriticalHit(player, target, falling, falling ? 1.5F : 1.0F);
        if (critical.isCriticalHit()) base *= critical.getDamageMultiplier();
        return base + bonus * strength;
    }

    @SubscribeEvent
    public static void afterMelee(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0
                || !event.getSource().is(DamageTypes.PLAYER_ATTACK)
                || !(event.getSource().getDirectEntity() instanceof ServerPlayer player)) return;
        var stack = player.getMainHandItem();
        if (!UpgradeSlot.isHandGear(stack)) return;
        LivingEntity hit = event.getEntity();
        switch (UpgradeSlot.get(stack)) {
            case GHAST_TRAP -> {
                var strike = STRIKE.get();
                if (strike != null && player == strike.player && hit == strike.target) strike.landed = true;
            }
            case ENCASED_FIRE_JET -> fireRing(player, hit, event.getSource());
            case ENCASED_SMOKER -> {
                if (TRIGGERED_SWINGS.add(event.getSource()))
                    smoke(player, hit.getBoundingBox().getCenter());
            }
            case EXPERIMENT_052 -> {
                if (TRIGGERED_SWINGS.add(event.getSource()) && consumeExplosiveRune(player, stack)) {
                    Experiment052Block.detonateOnMeleeHit(player.serverLevel(), player, hit);
                }
            }
            case EXPERIMENT_065 -> {
                if (stack.is(Experiment036.ITEM)) silence(hit);
            }
            default -> {}
        }
    }

    /** 创造模式保留槽内的 052 符文，其他模式在引爆前消耗符文。 */
    private static boolean consumeExplosiveRune(Player player, ItemStack gear) {
        return player.hasInfiniteMaterials() || !UpgradeSlot.remove(gear).isEmpty();
    }

    static void detonate(Player player, ItemStack gear, Vec3 center) {
        if (player.level() instanceof ServerLevel level && consumeExplosiveRune(player, gear)) {
            Experiment052Block.detonateAt(level, center.x, center.y, center.z, player);
        }
    }

    /** 主目标已经承受直接攻击。范围点燃单独判定，抗火不会免除近战伤害。 */
    private static void fireRing(ServerPlayer player, @Nullable LivingEntity hit, DamageSource source) {
        if (!TRIGGERED_SWINGS.add(source)) return;
        var level = player.serverLevel();
        FireJetProcess.playRuneRing(level, player);
        if (hit != null) ignite(hit);
        for (var target : level.getEntitiesOfClass(
                LivingEntity.class,
                player.getBoundingBox().inflate(player.entityInteractionRange()),
                candidate -> candidate != hit
                        && canStrike(player, candidate)
                        && player.canInteractWithEntity(candidate, 0))) {
            if (!CommonHooks.onPlayerAttackTarget(player, target)
                    || target.skipAttackInteraction(player)
                    || target.isInvulnerableTo(source)
                    || (target instanceof Player other && other.getAbilities().invulnerable)) continue;
            if (target.hurt(source, meleeDamage(player, target, source))) {
                EnchantmentHelper.doPostAttackEffects(level, target, source);
            }
            ignite(target);
        }
    }

    private static void ignite(LivingEntity target) {
        if (!target.fireImmune()) target.igniteForTicks(FireJetProcess.FIRE_TICKS);
    }

    private static void smoke(ServerPlayer player, Vec3 center) {
        var level = player.serverLevel();
        SmokeEffect.burst(level, center);
        for (var target : level.getEntitiesOfClass(
                LivingEntity.class,
                new AABB(center, center).inflate(SMOKE_RADIUS),
                mob -> mob != player
                        && mob.isAlive()
                        && !mob.isSpectator()
                        && mob.getBoundingBox().distanceToSqr(center) <= SMOKE_RADIUS * SMOKE_RADIUS
                        && (!(mob instanceof Player other) || player.canHarmPlayer(other)))) {
            target.addEffect(new MobEffectInstance(EffectRegistry.SMOKE, SMOKE_TICKS), player);
        }
    }

    public static void silence(LivingEntity target) {
        target.addEffect(new MobEffectInstance(EffectRegistry.SILENCE, SILENCE_TICKS));
    }
}
