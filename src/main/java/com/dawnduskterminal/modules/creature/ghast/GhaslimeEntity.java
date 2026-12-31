package com.dawnduskterminal.modules.creature.ghast;

import com.dawnduskterminal.modules.creature.ghast.content.Ghaslime;
import com.dawnduskterminal.modules.experiment.upgrade.SilenceEffect;
import com.dawnduskterminal.modules.material.content.LeatherBlocks;
import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.MobSplitEvent;

public final class GhaslimeEntity extends Slime implements GhastKin.Member {
    // 负值表示射击冷却，归零后才开始累计连续满足射击条件的游戏刻数。
    private int charge;
    private int fluidScan;
    // 两次流体探测之间沿用上次选定的撤离点，下一次未发现威胁时清除。
    private Vec3 retreat;

    public GhaslimeEntity(EntityType<? extends GhaslimeEntity> type, Level level) {
        super(type, level);
        setSize(2, true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.ATTACK_DAMAGE).add(Attributes.FOLLOW_RANGE, 24);
    }

    public static boolean checkGhaslimeSpawnRules(
            EntityType<GhaslimeEntity> type,
            ServerLevelAccessor level,
            MobSpawnType reason,
            BlockPos pos,
            RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (MobSpawnType.isSpawner(reason)) return true;
        var chunkRandom = WorldgenRandom.seedSlimeChunk(
                pos.getX() >> 4, pos.getZ() >> 4, level.getLevel().getSeed(), 987234911L);
        return chunkRandom.nextInt(10) == 0
                && random.nextInt(12) == 0
                && checkMobSpawnRules(type, level, reason, pos, random);
    }

    @Override
    public SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
        var result = super.finalizeSpawn(level, difficulty, reason, data);
        if (isTiny()) setSize(2, true);
        return result;
    }

    @Override
    public void setSize(int size, boolean heal) {
        super.setSize(size, false);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(3.0 * getSize() * getSize());
        if (heal) setHealth(getMaxHealth());
    }

    public static void onSplit(MobSplitEvent event) {
        if (!(event.getParent() instanceof GhaslimeEntity parent) || parent.getSize() != 2) return;
        event.getChildren().replaceAll(child -> {
            if (!(child instanceof GhaslimeEntity slime) || !slime.isTiny()) return child;
            var hatchling = Ghaslime.HATCHLING.get().create(child.level());
            if (hatchling == null) return child;
            hatchling.copyPosition(child);
            hatchling.setCustomName(child.getCustomName());
            hatchling.setNoAi(child.isNoAi());
            hatchling.setInvulnerable(child.isInvulnerable());
            if (child.isPersistenceRequired()) hatchling.setPersistenceRequired();
            return hatchling;
        });
    }

    // 旧存档中的一号史莱姆在首次服务端更新时转换。
    @Override
    public void tick() {
        if (!level().isClientSide && isTiny() && isAlive()) {
            float health = getHealth();
            var hatchling = convertTo(Ghaslime.HATCHLING.get(), false);
            if (hatchling != null) {
                hatchling.setHealth(health);
                return;
            }
        }
        super.tick();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        var target = getTarget();
        if (charge < 0) {
            charge++;
            return;
        }
        if (target == null
                || distanceToSqr(target) > 24 * 24
                || SilenceEffect.blocksLaunch(this)
                || !hasLineOfSight(target)) {
            charge = 0;
            return;
        }
        if (++charge == 10) GhastVoice.playVoice(this, SoundRegistry.GHAST_UNIVERSAL_CHARGE.get());
        if (charge < 20) return;
        GhaslimeFireball.fire(this, target, getBoundingBox().getCenter());
        GhastVoice.playVoice(this, SoundRegistry.GHAST_UNIVERSAL_SHOOT.get());
        charge = -60;
    }

    @Override
    public BlockParticleOption getParticleType() {
        return new BlockParticleOption(
                ParticleTypes.BLOCK, LeatherBlocks.CARMINITE_GHAST_LEATHER.get().defaultBlockState());
    }

    // 史莱姆的跳跃控制器不使用地面寻路，移动前须检查预计经过的空间和落脚点。
    @Override
    public void travel(Vec3 input) {
        if (isEffectiveAi() && !isNoAi()) {
            var box = getBoundingBox().deflate(0.001);
            if (fluidScan-- <= 0) {
                fluidScan = AvoidHazardousFluidGoal.SCAN_INTERVAL - 1;
                var threat = AvoidHazardousFluidGoal.nearest(this);
                retreat = threat == null ? null : AvoidHazardousFluidGoal.retreatFrom(this, threat);
            }
            if (retreat != null && distanceToSqr(retreat) > 1) {
                var away = retreat.subtract(position()).normalize();
                input = Vec3.ZERO;

                setYRot((float) Math.toDegrees(Math.atan2(-away.x, away.z)));
                if (onGround()) jumpFromGround();
                setDeltaMovement(away.x * 0.23, getDeltaMovement().y, away.z * 0.23);
            }
            var velocity = getDeltaMovement();
            if (level().containsAnyLiquid(box)) {
                setDeltaMovement(velocity.x, Math.max(velocity.y, 0.22), velocity.z);
            } else {
                var heading = velocity.add(
                        input.yRot(-getYRot() * ((float) Math.PI / 180)).scale(getSpeed()));
                var ahead = box.expandTowards(heading.scale(2));
                ahead = ahead.expandTowards(0, -1, 0);
                if (level().containsAnyLiquid(ahead)) {
                    setDeltaMovement(-velocity.x * 0.35, velocity.y, -velocity.z * 0.35);
                    input = Vec3.ZERO;
                    setYRot(getYRot() + 180);
                }
            }
        }
        super.travel(input);
    }

    @Override
    protected SoundEvent getJumpSound() {
        return SoundEvents.WOOL_BREAK;
    }

    @Override
    protected SoundEvent getSquishSound() {
        return SoundEvents.WOOL_BREAK;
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
}
