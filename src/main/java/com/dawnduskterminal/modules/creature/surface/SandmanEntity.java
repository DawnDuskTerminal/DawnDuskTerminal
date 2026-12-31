package com.dawnduskterminal.modules.creature.surface;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.entity.FriendlyFaction;
import com.dawnduskterminal.modules.terrain.content.Sands;
import com.dawnduskterminal.world.LocalSpawnLimit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

/** 沙人的碰撞箱始终位于地表，出土期间暂停寻路与攻击。 */
public final class SandmanEntity extends Monster {
    public static final int NATURAL_CAP = 8;
    private static final int RISE_TICKS = 20;
    private static final EntityDataAccessor<Long> BIRTH_TICK =
            SynchedEntityData.defineId(SandmanEntity.class, EntityDataSerializers.LONG);

    public SandmanEntity(EntityType<? extends SandmanEntity> type, Level level) {
        super(type, level);
        entityData.set(BIRTH_TICK, level.getGameTime());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 60)
                .add(Attributes.ATTACK_DAMAGE, 10)
                .add(Attributes.MOVEMENT_SPEED, 0.25);
    }

    public static boolean checkSandmanSpawnRules(
            EntityType<SandmanEntity> type,
            ServerLevelAccessor level,
            MobSpawnType reason,
            BlockPos pos,
            RandomSource random) {
        if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) {
            return false;
        }
        return reason != MobSpawnType.NATURAL
                || level.getBlockState(pos.below()).is(Sands.ROAD_SAND.get())
                        && level.getBiome(pos).is(DawnDuskTerminal.id("blue_desert"))
                        && LocalSpawnLimit.hasRoom(
                                level.getLevel(), pos, SandmanEntity.class, NATURAL_CAP, mob -> true);
    }

    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) {
        if (reason != MobSpawnType.NATURAL) {
            return super.checkSpawnRules(level, reason);
        }
        // 注册的落点谓词已按晨昏线坐标检查亮度。原版寻路评分使用全维度的压暗量，会误拒夜侧地表。
        // 自然生成会在整列中抽取高度，因此还须核对沙人脚部是否恰好位于地表。
        BlockPos pos = blockPosition();
        return pos.getY() == level.getHeight(SpawnPlacements.getHeightmapType(getType()), pos.getX(), pos.getZ());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        FriendlyFaction.addTargetGoal(this, 3);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BIRTH_TICK, -1L);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("BirthTick", entityData.get(BIRTH_TICK));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BirthTick")) {
            entityData.set(BIRTH_TICK, tag.getLong("BirthTick"));
        }
    }

    private long ageTicks() {
        return level().getGameTime() - entityData.get(BIRTH_TICK);
    }

    /** 以世界游戏刻同步出土进度，重新进入追踪范围时不会重播。若提前死亡，则从当前高度下沉。 */
    public float exposedFraction(float partialTick) {
        float sinking = isDeadOrDying() ? deathTime + partialTick : 0;
        float rise = Mth.clamp((ageTicks() + partialTick - sinking) / RISE_TICKS, 0, 1);
        return rise * (1 - Mth.clamp(sinking / RISE_TICKS, 0, 1));
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || ageTicks() < RISE_TICKS;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            if (isDeadOrDying() || ageTicks() < RISE_TICKS) {
                scatterSand(4);
            }
        } else if (tickCount == 1 && ageTicks() <= 1 && isAlive()) {
            playSound(SoundEvents.SAND_PLACE, 1.0F, 0.75F);
        }
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == EntityEvent.POOF) {
            scatterSand(12);
        } else {
            super.handleEntityEvent(event);
        }
    }

    private void scatterSand(int count) {
        var sand = new BlockParticleOption(
                ParticleTypes.BLOCK, Sands.ROAD_SAND.get().defaultBlockState());
        double direction = isDeadOrDying() ? -0.3 : 0.3;
        for (int i = 0; i < count; i++) {
            double x = (random.nextDouble() - 0.5) * getBbWidth();
            double z = (random.nextDouble() - 0.5) * getBbWidth();
            level().addParticle(sand, getX() + x, getY() + 0.1, getZ() + z, x * direction, 0.12, z * direction);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SAND_FALL;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SAND_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SAND_BREAK;
    }

    @Override
    protected void playAttackSound() {
        playSound(SoundEvents.SAND_BREAK, 0.8F, 1.25F);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.SAND_STEP, 0.2F, 1.0F);
    }

    @Override
    public Fallsounds getFallSounds() {
        return new Fallsounds(SoundEvents.SAND_FALL, SoundEvents.SAND_BREAK);
    }

    @Override
    protected SoundEvent getSwimSound() {
        return SoundEvents.SAND_STEP;
    }

    @Override
    protected SoundEvent getSwimSplashSound() {
        return SoundEvents.SAND_FALL;
    }

    @Override
    protected SoundEvent getSwimHighSpeedSplashSound() {
        return SoundEvents.SAND_BREAK;
    }
}
