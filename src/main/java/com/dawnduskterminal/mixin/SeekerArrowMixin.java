package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.creature.entity.SeekerArrowAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import twilightforest.entity.projectile.SeekerArrow;
import twilightforest.entity.projectile.TFArrow;

import java.util.UUID;

@Mixin(SeekerArrow.class)
public abstract class SeekerArrowMixin extends TFArrow implements SeekerArrowAccess {
    @Unique
    private static final EntityDataAccessor<Integer> DDT_RANGER_POTION_COLOR =
            SynchedEntityData.defineId(SeekerArrow.class, EntityDataSerializers.INT);

    @Unique
    private UUID ddt$rangerTarget;

    protected SeekerArrowMixin(EntityType<? extends TFArrow> type, Level level) {
        super(type, level);
    }

    @Shadow
    private void setTarget(Entity target) {
        throw new AssertionError();
    }

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void ddt$defineRangerPotionColor(SynchedEntityData.Builder builder, CallbackInfo info) {
        builder.define(DDT_RANGER_POTION_COLOR, -1);
    }

    @Override
    public void ddt$setRangerTarget(LivingEntity target) {
        this.ddt$rangerTarget = target.getUUID();
        this.setTarget(target);
        this.ddt$syncPotionColor();
    }

    @Unique
    private void ddt$syncPotionColor() {
        var potion = this.getPickupItemStackOrigin().get(DataComponents.POTION_CONTENTS);
        if (potion != null) {
            this.entityData.set(DDT_RANGER_POTION_COLOR, potion.getColor());
        }
    }

    @Inject(method = "updateTarget", at = @At("HEAD"), cancellable = true)
    private void ddt$keepRangerTarget(CallbackInfo info) {
        if (this.ddt$rangerTarget != null && this.level() instanceof ServerLevel level) {
            Entity target = level.getEntity(this.ddt$rangerTarget);
            this.setTarget(target != null && target.isAlive() ? target : null);
            info.cancel();
        }
    }

    @Redirect(
            method = "tick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private void ddt$showPotionTrail(
            Level level, ParticleOptions particle, double x, double y, double z, double vx, double vy, double vz) {
        int color = this.entityData.get(DDT_RANGER_POTION_COLOR);
        if (color == -1) {
            level.addParticle(particle, x, y, z, vx, vy, vz);
        } else {
            level.addParticle(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, color), x, y, z, 0.0, 0.0, 0.0);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.ddt$rangerTarget != null) {
            tag.putUUID("DdtForestRangerTarget", this.ddt$rangerTarget);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("DdtForestRangerTarget")) {
            this.ddt$rangerTarget = tag.getUUID("DdtForestRangerTarget");
            this.ddt$syncPotionColor();
        }
    }

    @Override
    public void doPostHurtEffects(LivingEntity target) {
        super.doPostHurtEffects(target);
        // 暮色森林仅在内存中保留原始毒箭。重载后从保存的箭药恢复效果。
        var contents = this.getPickupItemStackOrigin().get(DataComponents.POTION_CONTENTS);
        if (this.ddt$rangerTarget != null && this.parentArrow == null && contents != null) {
            contents.potion().ifPresent(potion -> {
                for (MobEffectInstance effect : potion.value().getEffects()) {
                    target.addEffect(
                            new MobEffectInstance(
                                    effect.getEffect(),
                                    Math.max(effect.getDuration() / 8, 1),
                                    effect.getAmplifier(),
                                    effect.isAmbient(),
                                    effect.isVisible()),
                            this.getEffectSource());
                }
            });
        }
    }
}
