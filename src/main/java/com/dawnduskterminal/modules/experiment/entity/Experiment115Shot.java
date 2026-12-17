package com.dawnduskterminal.modules.experiment.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

public final class Experiment115Shot extends ThrowableProjectile {
    public static final double GRAVITY = 0.03;
    private static final EntityDataAccessor<Boolean> RED =
            SynchedEntityData.defineId(Experiment115Shot.class, EntityDataSerializers.BOOLEAN);

    public Experiment115Shot(EntityType<? extends Experiment115Shot> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(RED, false);
    }

    public void setRegenerating(boolean value) {
        entityData.set(RED, value);
    }

    public boolean regenerating() {
        return entityData.get(RED);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Regenerating", regenerating());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setRegenerating(tag.getBoolean("Regenerating"));
    }

    @Override
    protected double getDefaultGravity() {
        return GRAVITY;
    }

    @Override
    protected void onHit(HitResult hit) {
        if (!level().isClientSide) {
            var p = hit.getLocation();
            level().explode(this, p.x, p.y, p.z, 3, Level.ExplosionInteraction.MOB);
            discard();
        }
    }
}
