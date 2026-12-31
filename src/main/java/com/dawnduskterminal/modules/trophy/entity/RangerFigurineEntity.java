package com.dawnduskterminal.modules.trophy.entity;

import com.dawnduskterminal.modules.trophy.content.RangerFigurine;
import com.dawnduskterminal.modules.trophy.registry.TrophyRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/** 雕像沿预选弧线飞行，逐刻处理碰撞，并在实际着地处结算伤害。 */
public class RangerFigurineEntity extends Entity {
    /** 优先寻找最近活物的半径，单位格 */
    public static final double TARGET_RADIUS = 8.0D;

    /** 没有活物时随机落点的水平半径，单位格 */
    public static final double RANDOM_RADIUS = 4.0D;

    /** 与落体同一档的重力：每 tick 0.04 格 */
    public static final double LAUNCH_GRAVITY = 0.04D;

    /** 原版铁砧每格落下距离的伤害 */
    public static final float ANVIL_DAMAGE_PER_DISTANCE = 2.0F;

    /** 原版铁砧的伤害上限 */
    public static final int ANVIL_DAMAGE_MAX = 40;

    /** 碰撞箱宽度，与雕像方块 12/16 格的形状一致 */
    public static final float WIDTH = 0.75F;

    /** 碰撞箱高度，与雕像方块 15/16 格的形状一致 */
    public static final float HEIGHT = 0.9375F;

    /**
     * 脆弱方块的硬度上限
     *
     * <p>零碰撞且硬度不高于这个值的方块算脆弱：花草、树苗、火把、红石粉、压力板、按钮之类。
     * 有碰撞箱的方块（即使硬度为零，例如 TNT）不算，流体也不算
     */
    public static final float FRAGILE_MAX_HARDNESS = 0.5F;

    /** 候选拱顶相对起落两处较高者的高度，从高到低试；最低一个是 1 格，头顶只剩一格空也要跳 */
    private static final double[] ARC_CLEARANCES = {8.0D, 7.0D, 6.0D, 5.0D, 4.0D, 3.0D, 2.0D, 1.0D};

    /** 飞行时间的上限，防止病态参数下一直找不到落点 */
    private static final int MAX_FLIGHT_TICKS = 400;

    /** 随机落点寻找地面时在雕像上下各看这么多格 */
    private static final int RANDOM_SCAN = 8;

    /** 找不到可站地面时最多重摇几次随机点 */
    private static final int RANDOM_ATTEMPTS = 8;

    /** 出发时的方块状态，含 rotation，落地照原样放回 */
    private static final EntityDataAccessor<BlockState> DATA_BLOCK_STATE =
            SynchedEntityData.defineId(RangerFigurineEntity.class, EntityDataSerializers.BLOCK_STATE);

    /** 会被铁砧砸到的对象：活着的生物，排除创造模式与旁观者玩家（与原版落体的受害者判定一致） */
    private static final Predicate<Entity> VICTIMS =
            EntitySelector.NO_CREATIVE_OR_SPECTATOR.and(EntitySelector.LIVING_ENTITY_STILL_ALIVE);

    /** 水平运动的剩余刻数。 */
    private int remainingTicks;

    /** 飞行以来的最高点，用来按铁砧公式算落下高度 */
    private double peakY;

    public RangerFigurineEntity(EntityType<? extends RangerFigurineEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    /**
     * 一条能飞到落点的抛物线
     *
     * @param velocity 出发时的速度，每 tick 先加重力再移动
     * @param flightTicks 从出发到落点的 tick 数
     * @param apexY 按这条速度实际到达的最高点
     */
    public record Arc(Vec3 velocity, int flightTicks, double apexY) {}

    /**
     * 红石触发：移走方块并放出实体，发射一律成功
     *
     * <p>找不到落点时原地起跳；弧线连最低的 1 格都不通时按最低那条照飞。
     *
     * @param level 所在服务端世界
     * @param pos 雕像方块的位置
     * @param state 雕像当前的方块状态
     * @return 是否真的发射
     */
    public static boolean launch(ServerLevel level, BlockPos pos, BlockState state) {
        Vec3 start = Vec3.atBottomCenterOf(pos);
        BlockPos landing = findLanding(level, pos);
        if (landing == null) {
            landing = pos;
        }
        Arc arc = findArc(level, start, Vec3.atBottomCenterOf(landing));
        if (arc == null) {
            return false;
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        // 发射音效取石质音效组里的破坏声，与方块的石质音效同一套
        level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
        RangerFigurineEntity entity = new RangerFigurineEntity(TrophyRegistry.RANGER_FIGURINE.get(), level);
        entity.setBlockState(state);
        entity.setPos(start.x, start.y, start.z);
        entity.xo = start.x;
        entity.yo = start.y;
        entity.zo = start.z;
        entity.setDeltaMovement(arc.velocity());
        entity.remainingTicks = arc.flightTicks();
        entity.peakY = start.y;
        entity.hasImpulse = true;
        level.addFreshEntity(entity);
        return true;
    }

    /**
     * 原版落体的伤害公式：{@code i = ceil(落下高度 - 1)}，每格 {@value #ANVIL_DAMAGE_PER_DISTANCE} 点，
     * 上限 {@value #ANVIL_DAMAGE_MAX} 点；不够一格时为 0
     */
    public static int anvilDamage(double fallDistance) {
        int blocks = Mth.ceil(fallDistance - 1.0D);
        if (blocks < 0) {
            return 0;
        }
        return Math.min(Mth.floor(blocks * ANVIL_DAMAGE_PER_DISTANCE), ANVIL_DAMAGE_MAX);
    }

    /** 出发时的方块状态 */
    public BlockState blockState() {
        return this.entityData.get(DATA_BLOCK_STATE);
    }

    private void setBlockState(BlockState state) {
        this.entityData.set(DATA_BLOCK_STATE, state);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_BLOCK_STATE, Blocks.AIR.defaultBlockState());
    }

    @Override
    protected double getDefaultGravity() {
        return LAUNCH_GRAVITY;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    public void tick() {
        if (this.blockState().isAir()) {
            this.discard();
            return;
        }
        super.tick();
        if (this.isRemoved()) {
            return;
        }
        this.applyGravity();
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.peakY = Math.max(this.peakY, this.getY());
        if (this.horizontalCollision || this.verticalCollision) {
            this.hasImpulse = true;
        }
        if (!(this.level() instanceof ServerLevel server)) {
            return;
        }
        if (this.onGround()) {
            this.land(server);
            return;
        }
        // 目标下方可能已失去支撑。水平行程结束后继续竖直下落。
        // 归零时仅停止水平运动，之后以负值记录继续下落的刻数，用于判定飞行超时。
        if (--this.remainingTicks == 0) {
            this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
            this.hasImpulse = true;
        }
        if (this.remainingTicks <= -MAX_FLIGHT_TICKS) {
            this.dropFigurine(server);
            this.discard();
        }
    }

    private void dropFigurine(ServerLevel level) {
        if (level.getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            this.spawnAtLocation(this.blockState().getBlock());
        }
    }

    private void land(ServerLevel level) {
        BlockPos pos = this.blockPosition();
        double fallDistance = Math.max(0.0D, this.peakY - this.getY());
        int damage = anvilDamage(fallDistance);
        if (damage > 0) {
            DamageSource source = this.damageSources().anvil(this);
            AABB hitBox = new AABB(
                    pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0D, pos.getY() + 1.0D, pos.getZ() + 1.0D);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, hitBox, VICTIMS)) {
                victim.hurt(source, damage);
            }
        }
        BlockState state = this.blockState();
        if (!RangerFigurine.placeLanded(level, pos, state)) {
            this.dropFigurine(level);
        }
        // 落地音效取石质音效组里的放置声，与方块的石质音效同一套
        level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
        this.discard();
    }

    /**
     * 定落点：最近的活物所在的那一格，没有活物时在 4 格内随机找一处地面
     *
     * @return 落点方块，找不到时返回 {@code null}，由调用方退回原地起跳
     */
    @Nullable
    private static BlockPos findLanding(ServerLevel level, BlockPos origin) {
        Vec3 center = Vec3.atCenterOf(origin);
        LivingEntity nearest = nearestLiving(level, center);
        if (nearest != null) {
            return nearest.blockPosition();
        }
        RandomSource random = level.getRandom();
        for (int attempt = 0; attempt < RANDOM_ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double distance = RANDOM_RADIUS * Math.sqrt(random.nextDouble());
            int x = Mth.floor(origin.getX() + 0.5D + Math.cos(angle) * distance);
            int z = Mth.floor(origin.getZ() + 0.5D + Math.sin(angle) * distance);
            if (origin.distSqr(new BlockPos(x, origin.getY(), z)) > RANDOM_RADIUS * RANDOM_RADIUS) {
                continue;
            }
            BlockPos spot = groundSpot(level, origin, x, z);
            if (spot != null) {
                return spot;
            }
        }
        return null;
    }

    /** 最近的一只可被铁砧砸到的活物，距离按碰撞箱中心算，超过 {@value #TARGET_RADIUS} 格不算 */
    @Nullable
    private static LivingEntity nearestLiving(Level level, Vec3 center) {
        AABB search = AABB.ofSize(center, TARGET_RADIUS * 2.0D, TARGET_RADIUS * 2.0D, TARGET_RADIUS * 2.0D);
        double rangeSqr = TARGET_RADIUS * TARGET_RADIUS;
        LivingEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, search, VICTIMS)) {
            double distance = candidate.getBoundingBox().getCenter().distanceToSqr(center);
            if (distance <= rangeSqr && distance < best) {
                best = distance;
                nearest = candidate;
            }
        }
        return nearest;
    }

    /** 搜索本列最高的可落脚位置。发射时雕像将移除，故仅将其原位视为空气，仍要求下方有支撑。 */
    @Nullable
    private static BlockPos groundSpot(Level level, BlockPos origin, int x, int z) {
        int aroundY = origin.getY();
        for (int y = aroundY + RANDOM_SCAN; y >= aroundY - RANDOM_SCAN; y--) {
            BlockPos candidate = new BlockPos(x, y, z);
            if (!candidate.equals(origin) && !isSoft(level, candidate)) {
                continue;
            }
            BlockPos below = candidate.below();
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * 这一格能不能被雕像顶掉或放回去：碰撞箱为空，且方块可替换或者硬度不高于
     * {@value #FRAGILE_MAX_HARDNESS}
     *
     * <p>空气与流体走「可替换」那一边；花草、树苗、火把、红石粉、压力板这一类没有碰撞箱、
     * 硬度又低的依附性方块走硬度那一边。有碰撞箱的方块一律不算，哪怕硬度为零
     */
    public static boolean isSoft(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        return hardness >= 0.0F
                && state.getCollisionShape(level, pos).isEmpty()
                && (state.canBeReplaced() || hardness <= FRAGILE_MAX_HARDNESS);
    }

    /** 落地时会被顶掉的脆弱方块：软方块里既不是空气也不是流体的那一部分 */
    public static boolean isFragile(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && state.getFluidState().isEmpty() && isSoft(level, pos);
    }

    /**
     * 从高到低找一条不撞方块的抛物线
     *
     * <p>每个候选拱顶高度先算把雕像送到那个高度的初速，再按离散运动反解落到目标高度的 tick 数，
     * 最后用这个整数 tick 重新反解初速，保证落点正好落在计划的那一格。
     * 逐 tick 拿实体碰撞箱查有没有方块碰撞，再对每一段补一条方块射线；射线只验到计划落点之前，
     * 因为最后一步的落点就在地面方块顶面上。
     *
     * <p>找不到走通的弧线时返回最低的那条（1 格拱顶），发射仍然成功；
     * 只有连 1 格的弧线都算不出来时才返回 {@code null}，这一点在正常参数下不会发生。
     */
    @Nullable
    private static Arc findArc(Level level, Vec3 start, Vec3 end) {
        Arc fallback = null;
        for (double clearance : ARC_CLEARANCES) {
            Arc arc = arcFor(start, end, clearance);
            if (arc == null) {
                continue;
            }
            fallback = arc;
            if (clearPath(level, start, arc.velocity(), arc.flightTicks())) {
                return arc;
            }
        }
        return fallback;
    }

    /** 按指定的拱顶高度算一条弧线；算不出飞行时间时返回 {@code null} */
    @Nullable
    private static Arc arcFor(Vec3 start, Vec3 end, double clearance) {
        double higher = Math.max(start.y, end.y);
        double apexTarget = higher + clearance;
        double launchSpeed = Math.sqrt(2.0D * LAUNCH_GRAVITY * (apexTarget - start.y));
        int flightTicks = descendingFlight(launchSpeed, start.y, end.y);
        if (flightTicks <= 0 || flightTicks > MAX_FLIGHT_TICKS) {
            return null;
        }
        double vy = (end.y - start.y) / flightTicks + LAUNCH_GRAVITY * (flightTicks + 1) / 2.0D;
        double vx = (end.x - start.x) / flightTicks;
        double vz = (end.z - start.z) / flightTicks;
        Vec3 velocity = new Vec3(vx, vy, vz);
        return new Arc(velocity, flightTicks, apexY(start.y, vy, flightTicks));
    }

    /** 从初速出发，落到目标高度并在下降段时最短的 tick 数；找不到返回 -1 */
    private static int descendingFlight(double launchSpeed, double startY, double targetY) {
        for (int tick = 1; tick <= MAX_FLIGHT_TICKS; tick++) {
            double y = heightAt(startY, launchSpeed, tick);
            if (tick * LAUNCH_GRAVITY > launchSpeed && y <= targetY) {
                return tick;
            }
        }
        return -1;
    }

    /** 按这条初速飞完全程实际到达的最高点 */
    private static double apexY(double startY, double launchSpeed, int flightTicks) {
        double apex = startY;
        for (int tick = 1; tick <= flightTicks; tick++) {
            apex = Math.max(apex, heightAt(startY, launchSpeed, tick));
        }
        return apex;
    }

    /** 第 tick 步（每 tick 先加重力再移动）之后的高度 */
    private static double heightAt(double startY, double launchSpeed, int tick) {
        return startY + tick * launchSpeed - LAUNCH_GRAVITY * tick * (tick + 1) / 2.0D;
    }

    /** 第 tick 步之后的位置 */
    private static Vec3 positionAt(Vec3 start, Vec3 velocity, int tick) {
        double t = tick;
        return new Vec3(
                start.x + velocity.x * t,
                start.y + velocity.y * t - LAUNCH_GRAVITY * t * (t + 1) / 2.0D,
                start.z + velocity.z * t);
    }

    /** 预选路线时从第一刻开始检查碰撞箱。 */
    private static boolean clearPath(Level level, Vec3 start, Vec3 velocity, int flightTicks) {
        Vec3 previous = start;
        for (int tick = 1; tick <= flightTicks; tick++) {
            Vec3 next = positionAt(start, velocity, tick);
            if (!level.noCollision(sweepBox(next))) {
                return false;
            }
            if (tick < flightTicks) {
                ClipContext clip = new ClipContext(
                        previous, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty());
                if (level.clip(clip).getType() != HitResult.Type.MISS) {
                    return false;
                }
            }
            previous = next;
        }
        return true;
    }

    /** 实体在某一点（底面中心）的碰撞箱 */
    private static AABB sweepBox(Vec3 bottomCenter) {
        double half = WIDTH / 2.0D;
        return new AABB(
                bottomCenter.x - half,
                bottomCenter.y,
                bottomCenter.z - half,
                bottomCenter.x + half,
                bottomCenter.y + HEIGHT,
                bottomCenter.z + half);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        this.setBlockState(NbtUtils.readBlockState(
                this.registryAccess().lookupOrThrow(Registries.BLOCK), compound.getCompound("BlockState")));
        this.remainingTicks = compound.getInt("RemainingTicks");
        this.peakY = compound.getDouble("PeakY");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        compound.put("BlockState", NbtUtils.writeBlockState(this.blockState()));
        compound.putInt("RemainingTicks", this.remainingTicks);
        compound.putDouble("PeakY", this.peakY);
    }
}
