package com.dawnduskterminal.modules.creature.mosquito;

import com.dawnduskterminal.modules.creature.entity.FriendlyFaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import twilightforest.init.TFSounds;

/** 蚊子在地面与水面上方巡飞，叮咬会使目标饥饿。 */
public final class MosquitoEntity extends Monster {
    public MosquitoEntity(EntityType<? extends MosquitoEntity> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl(this, 30, true);
        setNoGravity(true);
        setPathfindingMalus(PathType.WATER, -1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 4.0)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.35)
                .add(Attributes.FLYING_SPEED, 0.85);
    }

    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) {
        // 自然落点已由 MosquitoSpawns 验证。敌怪默认的寻路评分会再次按亮度排除发光的沼泽液面。
        return reason == MobSpawnType.NATURAL || super.checkSpawnRules(level, reason);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(2, new RandomStrollGoal(this, 1.0, 10, false) {
            @Nullable
            @Override
            protected Vec3 getPosition() {
                return chooseHoverPoint();
            }
        });
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        FriendlyFaction.addTargetGoal(this, 3);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new FlyingPathNavigation(this, level) {
            @Nullable
            @Override
            public Path createPath(Entity target, int accuracy) {
                BlockPos body = BlockPos.containing(target.getX(), target.getY(0.6), target.getZ());
                return createPath(body, accuracy);
            }
        };
    }

    @Nullable
    private Vec3 chooseHoverPoint() {
        for (int i = 0; i < 8; i++) {
            BlockPos start = blockPosition().offset(random.nextInt(13) - 6, 0, random.nextInt(13) - 6);
            if (!level().isLoaded(start) || !level().isEmptyBlock(start)) {
                continue;
            }
            // 从当前高度向下找地面，以免把头顶的树冠当作地面。
            BlockPos floor = findSurface(start.below(), 10);
            // 从悬崖边或高空下探时，分段下降，直至再次找到地面。
            BlockPos hover = floor == null ? start.below(6) : floor.above(2 + random.nextInt(2));
            if (!level().isOutsideBuildHeight(hover)
                    && level().isEmptyBlock(hover)
                    && level().isEmptyBlock(hover.below())) {
                return Vec3.atBottomCenterOf(hover);
            }
        }
        return null;
    }

    @Nullable
    private BlockPos findSurface(BlockPos start, int depth) {
        BlockPos.MutableBlockPos pos = start.mutable();
        for (int i = 0; i < depth && !level().isOutsideBuildHeight(pos); i++, pos.move(Direction.DOWN)) {
            BlockState state = level().getBlockState(pos);
            if (!state.getFluidState().isEmpty()
                    || !state.getCollisionShape(level(), pos).isEmpty()) {
                return pos.immutable();
            }
        }
        return null;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return super.canAttack(target) && findSurface(target.blockPosition().below(), 3) != null;
    }

    @Override
    public void travel(Vec3 input) {
        // 停止升降后收住垂直速度，使蚊子能够悬停在当前巡航高度。
        if (input.y == 0.0 && !onGround() && !isInLiquid()) {
            setDeltaMovement(getDeltaMovement().multiply(1.0, 0.7, 1.0));
        }
        super.travel(input);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!super.doHurtTarget(target)) {
            return false;
        }
        if (target instanceof LivingEntity victim) {
            int seconds = switch (level().getDifficulty()) {
                case PEACEFUL -> 0;
                case EASY -> 7;
                case NORMAL -> 15;
                case HARD -> 30;
            };
            if (seconds > 0) {
                victim.addEffect(new MobEffectInstance(MobEffects.HUNGER, seconds * 20), this);
            }
        }
        return true;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    protected SoundEvent getAmbientSound() {
        return TFSounds.MOSQUITO.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BEE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BEE_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.25F;
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() + 0.3F;
    }
}
