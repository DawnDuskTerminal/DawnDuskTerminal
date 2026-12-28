package com.dawnduskterminal.modules.equipment.entity;

import com.dawnduskterminal.modules.creature.entity.GhastKin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFSounds;

/** 小飞蛾在短暂的存活时间内追逐可见的敌对生物，贴近目标后反复攻击。 */
public final class NightMothEntity extends FlyingMob implements TraceableEntity {
    private static final int LIFETIME = 100;
    private static final int ATTACK_INTERVAL = 10;
    private static final double RANGE = 16.0;
    private static final double SPEED = 0.55;
    private static final double REACH = 0.15;
    private static final double SPREAD_RADIUS = Math.tan(Math.toRadians(10));
    private static final int STRAIGHT_TICKS = 4;
    private static final double STEERING = 0.22;

    @Nullable
    private LivingEntity owner;

    private final TargetingConditions enemies =
            TargetingConditions.forCombat().range(RANGE).selector(this::isEnemy);
    private Vec3 flightVelocity = Vec3.ZERO;

    @Nullable
    private NightMothDefenseGoal defense;

    private int nextAttack;

    public NightMothEntity(EntityType<? extends NightMothEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes()
                .add(Attributes.MAX_HEALTH, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.FOLLOW_RANGE, RANGE);
    }

    public void launch(LivingEntity user) {
        owner = user;
        moveTo(user.getX(), user.getEyeY() - getBbHeight() / 2, user.getZ(), user.getYRot(), user.getXRot());
        // 在垂直于视线的圆盘上均匀取点，向正上方或正下方发射时也保持十度半角。
        Vec3 forward = user.getLookAngle();
        Vec3 right = Vec3.directionFromRotation(0, user.getYRot() + 90.0F);
        Vec3 up = right.cross(forward);
        double angle = user.getRandom().nextDouble() * Math.TAU;
        double radius = Math.sqrt(user.getRandom().nextDouble()) * SPREAD_RADIUS;
        Vec3 direction = forward.add(right.scale(radius * Math.cos(angle))).add(up.scale(radius * Math.sin(angle)));
        fly(direction.normalize().scale(SPEED));
    }

    private void fly(Vec3 velocity) {
        flightVelocity = velocity;
        setDeltaMovement(velocity);
        setYRot((float) Math.toDegrees(Math.atan2(-velocity.x, velocity.z)));
        setXRot((float) Math.toDegrees(Math.atan2(-velocity.y, velocity.horizontalDistance())));
        yBodyRot = yHeadRot = getYRot();
    }

    @Nullable
    @Override
    public LivingEntity getOwner() {
        return owner;
    }

    private boolean isEnemy(LivingEntity target) {
        return target instanceof Enemy
                && !GhastKin.isKin(owner, target)
                && (owner == null || !owner.isAlliedTo(target));
    }

    @Override
    public boolean canAttackType(EntityType<?> type) {
        // 原版生物默认忽略恶魂，小飞蛾也能追击这类空中目标。
        return type == EntityType.GHAST || super.canAttackType(type);
    }

    @Override
    public void tick() {
        Vec3 start = position();
        super.tick();
        if (level().isClientSide) {
            if (isAlive() && start.distanceToSqr(position()) > 0.0004) {
                Vec3 point = start.lerp(position(), random.nextDouble());
                level().addParticle(ParticleTypes.GLOW, point.x, point.y + getBbHeight() / 2, point.z, 0, 0, 0);
            }
        } else if (isAlive()
                && (horizontalCollision || verticalCollision)
                && getTarget() == null
                && findPrey(true) == null) {
            tryPlaceMoonworm(start);
        }
        if (!level().isClientSide && tickCount >= LIFETIME && !isRemoved()) {
            discard();
        }
    }

    /** 根据实际受阻的运动分量确定接触面，碰撞箱边缘擦到方块时也能找到支撑方块。 */
    private void tryPlaceMoonworm(Vec3 start) {
        Direction face = Direction.getNearest(position().subtract(start.add(flightVelocity)));
        AABB contact = getBoundingBox()
                .deflate(1.0E-6)
                .move(Vec3.atLowerCornerOf(face.getNormal()).scale(-1.0E-4));
        var supports = new BlockCollisions<>(level(), this, contact, false, (pos, shape) -> pos.immutable());
        while (supports.hasNext()) {
            BlockPos support = supports.next();
            if (placeMoonworm(support.relative(face), face)) {
                level().playSound(null, support, TFSounds.MOONWORM_SQUISH.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                gameEvent(GameEvent.PROJECTILE_LAND, owner);
                discard();
                return;
            }
        }
    }

    private boolean placeMoonworm(BlockPos pos, Direction face) {
        Level level = level();
        if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        var existing = level.getBlockState(pos);
        var fluid = existing.getFluidState();
        if (!existing.canBeReplaced() || existing.is(BlockTags.FIRE) || (!fluid.isEmpty() && !fluid.is(Fluids.WATER)))
            return false;

        var worm = TFBlocks.MOONWORM
                .get()
                .defaultBlockState()
                .setValue(BlockStateProperties.FACING, face)
                .setValue(BlockStateProperties.WATERLOGGED, fluid.is(Fluids.WATER));
        if (!worm.canSurvive(level, pos) || !level.isUnobstructed(worm, pos, CollisionContext.of(this))) return false;
        if (owner instanceof Player player) {
            if (!player.mayBuild() || !level.mayInteract(player, pos)) return false;
        } else if (!EventHooks.canEntityGrief(level, this)) {
            return false;
        }
        if (EventHooks.onBlockPlace(this, BlockSnapshot.create(level.dimension(), level, pos), face)) return false;
        return level.setBlockAndUpdate(pos, worm) && level.getBlockState(pos).is(TFBlocks.MOONWORM.get());
    }

    @Override
    protected void customServerAiStep() {
        LivingEntity target = findPrey(false);
        updateDefense(target);
        if (flightVelocity.lengthSqr() < 1.0E-8) flightVelocity = getLookAngle().scale(SPEED);
        if (target == null) {
            fly(flightVelocity.normalize().scale(SPEED));
            return;
        }

        if (!getBoundingBox().inflate(REACH).intersects(target.getBoundingBox())) {
            // 发射初期保持原速度，此后每刻只修正一部分速度差，改变目标时也保留惯性。
            if (tickCount <= STRAIGHT_TICKS) {
                fly(flightVelocity);
            } else {
                Vec3 offset = target.getBoundingBox()
                        .getCenter()
                        .subtract(getBoundingBox().getCenter());
                Vec3 desired = offset.normalize().scale(Math.min(SPEED, offset.length()));
                fly(flightVelocity.lerp(desired, STEERING));
            }
            return;
        }

        setDeltaMovement(Vec3.ZERO);
        if (tickCount < nextAttack) return;
        nextAttack = tickCount + ATTACK_INTERVAL;
        target.hurt(new Bite(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }

    @Nullable
    private LivingEntity findPrey(boolean onCollision) {
        LivingEntity target = getTarget();
        if (target != null && enemies.test(this, target)) return target;
        if (!onCollision && target == null && tickCount > 1 && tickCount % 4 != 0) return null;
        setTarget(level().getNearestEntity(
                        LivingEntity.class,
                        enemies,
                        this,
                        getX(),
                        getY(),
                        getZ(),
                        getBoundingBox().inflate(RANGE)));
        target = getTarget();
        return target != null && enemies.test(this, target) ? target : null;
    }

    private void updateDefense(@Nullable LivingEntity target) {
        if (defense != null) {
            if (defense.defender() == target) return;
            defense.detach(this);
            defense = null;
        }
        if (target instanceof Mob mob) {
            defense = NightMothDefenseGoal.attach(mob, this);
        }
    }

    @Override
    public void onRemovedFromLevel() {
        updateDefense(null);
        super.onRemovedFromLevel();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {
        // 小飞蛾与目标接触时不应推动目标或挤开其他小飞蛾。
    }

    /** 每只小飞蛾独立计时，仅本次近战伤害绕过受击冷却。 */
    private static final class Bite extends DamageSource {
        Bite(NightMothEntity moth) {
            super(moth.damageSources().mobAttack(moth).typeHolder(), moth, moth.owner == null ? moth : moth.owner);
        }

        @Override
        public boolean is(TagKey<DamageType> tag) {
            // 保留使用者的伤害归属，避免原版的高优先级复仇任务因虫咬而转向使用者。
            return tag == DamageTypeTags.BYPASSES_COOLDOWN || tag == DamageTypeTags.NO_ANGER || super.is(tag);
        }
    }
}
