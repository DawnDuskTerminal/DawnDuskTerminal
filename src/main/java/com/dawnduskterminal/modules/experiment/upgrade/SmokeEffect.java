package com.dawnduskterminal.modules.experiment.upgrade;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.EffectRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import twilightforest.init.TFParticleType;
import twilightforest.init.TFSounds;

/** 烟雾具有虚弱一级的攻击力减益，并干扰移动选点与射弹的初始方向。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class SmokeEffect extends MobEffect {
    private static final float INACCURACY = 96.0F;

    public SmokeEffect() {
        super(MobEffectCategory.HARMFUL, 0x656172);
        addAttributeModifier(
                Attributes.ATTACK_DAMAGE, DawnDuskTerminal.id("smoke"), -4, AttributeModifier.Operation.ADD_VALUE);
    }

    /** 命中处沿用暮色森林封装烟雾方块的启动音与大烟雾粒子。 */
    public static void burst(ServerLevel level, Vec3 center) {
        level.playSound(
                null, center.x, center.y, center.z, TFSounds.SMOKER_START.get(), SoundSource.BLOCKS, 0.3F, 0.6F);
        level.sendParticles(TFParticleType.HUGE_SMOKE.get(), center.x, center.y, center.z, 48, 0.85, 0.6, 0.85, 0.03);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 10 == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide || !(entity instanceof Mob mob) || mob.isNoAi()) return true;
        Vec3 next = mob instanceof PathfinderMob walker ? DefaultRandomPos.getPos(walker, 6, 2) : null;
        if (next != null && mob.getNavigation().moveTo(next.x, next.y, next.z, 1.0)) return true;
        // 选出坐标后仍可能无法建立路径，例如生物悬空时。此时直接干扰移动控制器。
        var random = mob.getRandom();
        mob.getNavigation().stop();
        mob.getMoveControl()
                .setWantedPosition(
                        mob.getX() + random.nextIntBetweenInclusive(-5, 5),
                        mob.getY(),
                        mob.getZ() + random.nextIntBetweenInclusive(-5, 5),
                        1.0);
        return true;
    }

    /** 同时覆盖经由 shoot 发射的箭与直接设置初速度的火球。区块重载时保留原来的弹道。 */
    @SubscribeEvent
    public static void onLaunch(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide
                || event.loadedFromDisk()
                || !(event.getEntity() instanceof Projectile shot)
                || UpgradeCombat.alreadyFired(shot)
                || !(shot.getOwner() instanceof LivingEntity owner)
                || !owner.hasEffect(EffectRegistry.SMOKE)) return;
        Vec3 motion = shot.getDeltaMovement();
        if (motion.lengthSqr() < 1.0E-8) return;
        Vec3 scattered = shot.getMovementToShoot(motion.x, motion.y, motion.z, 1.0F, INACCURACY);
        shot.setDeltaMovement(scattered.normalize().scale(motion.length()));
        shot.hasImpulse = true;
    }
}
