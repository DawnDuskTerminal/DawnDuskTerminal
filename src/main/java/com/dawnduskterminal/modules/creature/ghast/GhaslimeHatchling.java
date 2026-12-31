package com.dawnduskterminal.modules.creature.ghast;

import com.dawnduskterminal.modules.creature.entity.FriendlyFaction;
import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class GhaslimeHatchling extends Ghast {
    public GhaslimeHatchling(EntityType<? extends GhaslimeHatchling> type, Level level) {
        super(type, level);
        xpReward = 1;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // 原版恶魂的漂浮和转向分别占用 MOVE 与 LOOK，只有火球目标不占用控制标志。
        goalSelector.removeAllGoals(goal -> goal.getFlags().isEmpty());
        goalSelector.addGoal(3, new AvoidHazardousFluidGoal(this));
        goalSelector.addGoal(
                7,
                new GhastShootGoal<>(
                        this,
                        mob -> mob.getBoundingBox().getCenter(),
                        (target, muzzle) -> GhaslimeFireball.fire(this, target, muzzle)));
        FriendlyFaction.addTargetGoal(this, 2);
    }

    @Override
    public void travel(Vec3 input) {
        if (isEffectiveAi() && !isNoAi()) {
            var box = getBoundingBox().deflate(0.001);
            if (level().containsAnyLiquid(box)) setDeltaMovement(0, 0.22, 0);
            else if (level().containsAnyLiquid(
                            box.expandTowards(getDeltaMovement().scale(2)))) {
                setDeltaMovement(getDeltaMovement().scale(-0.5));
                moveControl.setWantedPosition(getX(), getY() + 2, getZ(), 1);
            }
        }
        super.travel(input);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundRegistry.GHAST_UNIVERSAL_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundRegistry.GHAST_UNIVERSAL_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundRegistry.GHAST_UNIVERSAL_DEATH.get();
    }

    /**
     * 常驻音、受伤、死亡这三声走 {@code LivingEntity#makeSound} / {@code hurt} / {@code die}，音量取这里。
     *
     * <p>{@code Ghast} 把它覆写成 5（80 格），史莱姆不是四格见方的恶魂，这里收到
     * {@link GhastVoice#SLIME_VOLUME}（24 格），与恶果的常驻音同值；蓄力与喷吐由
     * {@link GhastVoice#playVoice} 播，也按同一音量。
     */
    @Override
    public float getSoundVolume() {
        return GhastVoice.SLIME_VOLUME;
    }
}
