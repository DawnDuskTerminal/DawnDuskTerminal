package com.dawnduskterminal.modules.equipment.entity;

import com.dawnduskterminal.modules.equipment.client.FeatherFanTrail;
import com.dawnduskterminal.modules.equipment.content.Weapons;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/** 羽扇射弹仅显示粒子轨迹。服务端确定粒子种类和尘粒色组，客户端为每颗尘粒分别选色。 */
public final class FeatherFanProjectile extends Projectile {
    private static final EntityDataAccessor<ParticleOptions> TRAIL =
            SynchedEntityData.defineId(FeatherFanProjectile.class, EntityDataSerializers.PARTICLE);
    private static final int MIN_LIFETIME = 10;
    private static final int MAX_LIFETIME = 60;
    private static final DustParticleOptions[] BLUE_VIOLET = {dust(0x5386FF), dust(0x7452FF), dust(0xB880FF)};
    private static final DustParticleOptions[] RED_VIOLET = {dust(0xDB55FF), dust(0xFF77BF), dust(0xF83C71)};
    private int remainingTicks;

    public FeatherFanProjectile(EntityType<? extends FeatherFanProjectile> type, Level level) {
        super(type, level);
        setNoGravity(true);
        if (!level.isClientSide) {
            remainingTicks = Mth.randomBetweenInclusive(random, MIN_LIFETIME, MAX_LIFETIME);
            entityData.set(
                    TRAIL,
                    switch (random.nextInt(10)) {
                        case 0 -> ParticleTypes.CHERRY_LEAVES;
                        case 1 -> BLUE_VIOLET[0];
                        case 2 -> RED_VIOLET[0];
                        case 3 -> ParticleTypes.ENCHANTED_HIT;
                        case 4 -> ParticleTypes.WITCH;
                        default ->
                            new ItemParticleOption(
                                    ParticleTypes.ITEM, new ItemStack(Weapons.DEAD_MANS_FEATHER_FAN.get()));
                    });
        }
    }

    private static DustParticleOptions dust(int rgb) {
        return new DustParticleOptions(Vec3.fromRGB24(rgb).toVector3f(), 1.0F);
    }

    public static DustParticleOptions randomDust(DustParticleOptions trail, RandomSource random) {
        // 新射弹以首色标识色组。旧存档中蓝紫色的红色分量最高为 0.67，紫红色最低为 0.86。
        var palette = trail.getColor().x() < 0.75F ? BLUE_VIOLET : RED_VIOLET;
        return palette[random.nextInt(palette.length)];
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(TRAIL, ParticleTypes.CHERRY_LEAVES);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            FeatherFanTrail.emit(this, entityData.get(TRAIL));
        } else {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS && !EventHooks.onProjectileImpact(this, hit)) {
                hitTargetOrDeflectSelf(hit);
            }
            if (isRemoved()) return;
            if (--remainingTicks <= 0) {
                discard();
                return;
            }
        }
        setPos(position().add(getDeltaMovement()));
        checkInsideBlocks();
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (hit instanceof EntityHitResult entityHit) {
            entityHit.getEntity().hurt(damageSources().thrown(this, getOwner()), 8.0F);
        }
        discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("RemainingTicks", remainingTicks);
        var ops = registryAccess().createSerializationContext(NbtOps.INSTANCE);
        tag.put(
                "Trail",
                ParticleTypes.CODEC.encodeStart(ops, entityData.get(TRAIL)).getOrThrow());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        remainingTicks = Mth.clamp(tag.getInt("RemainingTicks"), 1, MAX_LIFETIME);
        if (tag.contains("Trail")) {
            var ops = registryAccess().createSerializationContext(NbtOps.INSTANCE);
            ParticleTypes.CODEC.parse(ops, tag.get("Trail")).result().ifPresent(trail -> entityData.set(TRAIL, trail));
        }
    }
}
