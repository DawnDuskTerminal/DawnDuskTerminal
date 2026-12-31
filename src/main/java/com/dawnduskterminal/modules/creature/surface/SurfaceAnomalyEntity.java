package com.dawnduskterminal.modules.creature.surface;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.surface.content.AnomalySurface;
import com.dawnduskterminal.modules.creature.surface.content.SurfaceAnomaly;
import com.dawnduskterminal.modules.creature.virtualimage.VirtualImageEntity;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import com.dawnduskterminal.registry.DamageTypeRegistry;
import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.world.LocalSpawnLimit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** 液面异常的控制实体。临时液面由各方块的计划刻负责在失去控制实体后恢复。 */
public final class SurfaceAnomalyEntity extends Entity {
    private static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, DawnDuskTerminal.id("surface_anomaly"));
    private static final int LOCAL_LIMIT = 2;
    private static final int OPENING_RADIUS = 3;
    private static final int SURFACE_UPDATE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final double RADIUS = 5.0D;
    private static final double CENTER_HEIGHT = 4.0D;
    private static final double MAX_DISTANCE = 128.0D;

    // 只记录本实体成功替换的液面方块，供移动时判定通行范围，并在移出开口或实体移除时恢复液面。
    private final Set<BlockPos> surface = new HashSet<>();
    private float heading;
    private float targetHeading;
    private int turnTime;
    private int speedTime;
    // 开口的覆盖范围由方块坐标决定，同一格内的位移无需重新替换液面。
    private BlockPos lastSurfaceOrigin;
    private double baseSpeed = SurfaceMovement.naturalMovementSpeed(false, 1.0F);
    private boolean fast;

    public SurfaceAnomalyEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static boolean spawnAt(ServerLevel level, double x, double z, boolean natural) {
        if (!level.dimension().equals(DimensionRegistry.CHRONO)) {
            return false;
        }
        BlockPos pos =
                BlockPos.containing(x, level.getChunkSource().getGenerator().getSeaLevel() - 1, z);
        if (!level.getWorldBorder().isWithinBounds(pos)
                || !level.isLoaded(pos)
                || !isSource(level, pos)
                || !level.getBiome(pos).is(BIOMES)) {
            return false;
        }
        if (natural && !LocalSpawnLimit.hasRoom(level, pos, SurfaceAnomalyEntity.class, LOCAL_LIMIT, anomaly -> true)) {
            return false;
        }
        if (!canOccupy(level, pos, Set.of())) {
            return false;
        }
        Vec3 center = sphereCenter(pos);
        if (natural
                && (!level.getEntitiesOfClass(
                                LivingEntity.class,
                                new AABB(center, center).inflate(RADIUS),
                                living -> living.isAlive()
                                        && !living.isSpectator()
                                        && !(living instanceof StringEntity)
                                        && !(living instanceof VirtualImageEntity)
                                        && living.getBoundingBox().distanceToSqr(center) <= RADIUS * RADIUS)
                        .isEmpty())) {
            return false;
        }
        SurfaceAnomalyEntity anomaly = SurfaceAnomaly.ENTITY.get().create(level);
        if (anomaly == null) {
            return false;
        }
        anomaly.setPos(center.x, center.y - CENTER_HEIGHT, center.z);
        anomaly.baseSpeed = SurfaceMovement.naturalMovementSpeed(
                level.random.nextBoolean(), SurfaceMovement.randomSizeScale(level.random));
        anomaly.heading = level.random.nextFloat() * 360.0F;
        anomaly.targetHeading = anomaly.heading;
        if (!level.addFreshEntity(anomaly)) {
            return false;
        }
        anomaly.updateSurface(level, pos);
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (level.players().stream().noneMatch(player -> player.distanceToSqr(this) < MAX_DISTANCE * MAX_DISTANCE)) {
            this.discard();
            return;
        }
        if (--this.turnTime <= 0) {
            this.targetHeading = this.heading + this.random.nextFloat() * 100.0F - 50.0F;
            this.turnTime = 8 + this.random.nextInt(10);
        }
        if (--this.speedTime <= 0) {
            this.fast = this.random.nextBoolean();
            this.speedTime = 30 + this.random.nextInt(51);
        }

        Vec3 previousCenter = this.position().add(0.0D, CENTER_HEIGHT, 0.0D);
        this.advance(pos -> canOccupy(level, pos, this.surface));
        this.updateSurface(level, this.blockPosition());
        this.affectEntities(level, previousCenter, this.position().add(0.0D, CENTER_HEIGHT, 0.0D));
    }

    public void advance(Predicate<BlockPos> passable) {
        Map<BlockPos, Boolean> tested = new HashMap<>();
        Predicate<BlockPos> canMoveTo = pos -> tested.computeIfAbsent(pos, passable::test);
        float nextHeading = SurfaceMovement.turnOnSurface(this.heading, this.targetHeading);
        if (this.tryAdvance(canMoveTo, nextHeading, true)) {
            return;
        }
        for (boolean lookAhead : new boolean[] {true, false}) {
            for (int angle : SurfaceMovement.SHORE_TURNS) {
                float alternative = this.heading + angle;
                if (this.tryAdvance(canMoveTo, alternative, lookAhead)) {
                    this.turnToward(alternative);
                    return;
                }
            }
        }
        this.setDeltaMovement(Vec3.ZERO);
        this.turnToward(this.heading + 180.0F);
    }

    private void turnToward(float heading) {
        this.targetHeading = heading;
        this.turnTime = 8;
    }

    private boolean tryAdvance(Predicate<BlockPos> passable, float nextHeading, boolean lookAhead) {
        Vec3 direction = Vec3.directionFromRotation(0.0F, nextHeading);
        double speed = this.baseSpeed * SurfaceMovement.surfaceSpeedMultiplier(this.fast);
        Vec3 movement = direction.scale(SurfaceMovement.surfaceStep(speed) * 0.98D);
        Vec3 destination = this.position().add(movement);
        BlockPos next = BlockPos.containing(destination);
        BlockPos ahead = BlockPos.containing(destination.add(movement).add(direction));
        if (movement.horizontalDistanceSqr() <= 1.0E-6D
                || !passable.test(next)
                || (lookAhead && !passable.test(ahead))) {
            return false;
        }
        this.setPos(destination);
        this.setDeltaMovement(movement);
        this.heading = nextHeading;
        return true;
    }

    private static boolean canOccupy(ServerLevel level, BlockPos origin, Set<BlockPos> ownedSurface) {
        if (!level.isLoaded(origin) || !level.getBiome(origin).is(BIOMES)) {
            return false;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (dx * dx + dz * dz > 25) {
                    continue;
                }
                pos.setWithOffset(origin, dx, 0, dz);
                if (!level.isLoaded(pos)
                        || !level.isPositionEntityTicking(pos)
                        || (!isSource(level, pos)
                                && !(ownedSurface.contains(pos)
                                        && level.getBlockState(pos).is(AnomalySurface.BLOCK.get())))
                        || !level.isEmptyBlock(pos.above())
                        || !isSource(level, pos.below())) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isSource(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(UnstableLiquid.BLOCK.get()) && state.getFluidState().isSource();
    }

    public void updateSurface(ServerLevel level, BlockPos origin) {
        if (origin.equals(this.lastSurfaceOrigin)) {
            return;
        }
        this.lastSurfaceOrigin = origin.immutable();
        this.surface.removeIf(pos -> {
            if (inOpening(pos.getX() - origin.getX(), pos.getZ() - origin.getZ())) {
                return false;
            }
            restore(level, pos);
            return true;
        });
        BlockState displaced = AnomalySurface.BLOCK.get().defaultBlockState();
        for (int dx = -OPENING_RADIUS; dx <= OPENING_RADIUS; dx++) {
            for (int dz = -OPENING_RADIUS; dz <= OPENING_RADIUS; dz++) {
                if (!inOpening(dx, dz)) {
                    continue;
                }
                BlockPos pos = origin.offset(dx, 0, dz);
                if (isSource(level, pos) && level.setBlock(pos, displaced, SURFACE_UPDATE_FLAGS)) {
                    this.surface.add(pos);
                    level.scheduleTick(pos, displaced.getBlock(), 20);
                }
            }
        }
    }

    private static boolean inOpening(int dx, int dz) {
        return dx * dx + dz * dz <= OPENING_RADIUS * OPENING_RADIUS;
    }

    public static boolean ownsSurface(ServerLevel level, BlockPos pos) {
        return !level.getEntitiesOfClass(
                        SurfaceAnomalyEntity.class,
                        new AABB(pos).inflate(4.0D),
                        anomaly -> anomaly.surface.contains(pos))
                .isEmpty();
    }

    private static void restore(ServerLevel level, BlockPos pos) {
        if (level.isLoaded(pos) && level.getBlockState(pos).is(AnomalySurface.BLOCK.get())) {
            level.setBlock(pos, UnstableLiquid.BLOCK.get().defaultBlockState(), SURFACE_UPDATE_FLAGS);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.level() instanceof ServerLevel level) {
            this.surface.forEach(pos -> restore(level, pos));
            this.surface.clear();
        }
        super.remove(reason);
    }

    private static Vec3 sphereCenter(BlockPos origin) {
        return Vec3.atBottomCenterOf(origin).add(0.0D, 8.0D / 9.0D + CENTER_HEIGHT, 0.0D);
    }

    public void affectEntities(ServerLevel level, Vec3 from, Vec3 to) {
        AABB bounds = new AABB(from, to).inflate(RADIUS);
        for (Entity entity : level.getEntities(
                this,
                bounds,
                candidate -> candidate instanceof ItemEntity
                        || candidate instanceof Projectile
                        || candidate instanceof LivingEntity
                                && candidate.isAlive()
                                && !candidate.isSpectator()
                                && !(candidate instanceof StringEntity)
                                && !(candidate instanceof VirtualImageEntity))) {
            if (!intersects(from, to, entity.getBoundingBox())) {
                continue;
            }
            if (entity instanceof ItemEntity || entity instanceof Projectile) {
                entity.discard();
            } else if (entity instanceof EnderDragon dragon) {
                dragon.kill();
            } else if (entity instanceof LivingEntity living) {
                this.applyDamage(level, living);
            }
        }
    }

    public static void onProjectileImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (projectile.level().dimension().equals(DimensionRegistry.CHRONO)) {
            checkProjectileImpact(event);
        }
    }

    public static void checkProjectileImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (consumeProjectile(
                projectile, projectile.position(), event.getRayTraceResult().getLocation())) {
            event.setCanceled(true);
        }
    }

    public static void onProjectileTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Projectile projectile
                && projectile.level().dimension().equals(DimensionRegistry.CHRONO)) {
            consumeProjectile(projectile, new Vec3(projectile.xo, projectile.yo, projectile.zo), projectile.position());
        }
    }

    public static boolean consumeProjectile(Projectile projectile, Vec3 from, Vec3 to) {
        if (projectile.isRemoved() || !(projectile.level() instanceof ServerLevel level)) {
            return false;
        }
        Vec3 travel = to.subtract(from);
        AABB initialBox = projectile.getBoundingBox().move(from.subtract(projectile.position()));
        AABB search = initialBox
                .expandTowards(travel)
                .move(0.0D, -CENTER_HEIGHT, 0.0D)
                .inflate(RADIUS);
        for (SurfaceAnomalyEntity anomaly : level.getEntitiesOfClass(SurfaceAnomalyEntity.class, search)) {
            Vec3 center = anomaly.position().add(0.0D, CENTER_HEIGHT, 0.0D);
            // 固定射弹的起点包围盒，沿弹道反方向移动球心，等价于扫掠射弹。
            if (intersects(center, center.subtract(travel), initialBox)) {
                projectile.discard();
                return true;
            }
        }
        return false;
    }

    public void applyDamage(ServerLevel level, LivingEntity living) {
        boolean creative = living instanceof ServerPlayer player && player.isCreative();
        if (!creative || living.invulnerableTime <= 10) {
            living.hurt(damage(level), creative ? 4.0F : Float.MAX_VALUE);
            if (!(living instanceof ServerPlayer) && living.isDeadOrDying()) {
                living.remove(RemovalReason.KILLED);
            }
        }
    }

    public static boolean intersects(Vec3 from, Vec3 to, AABB box) {
        if (box.distanceToSqr(from) <= RADIUS * RADIUS || box.distanceToSqr(to) <= RADIUS * RADIUS) {
            return true;
        }
        if (from.equals(to)) {
            return false;
        }
        double start = 0.0D;
        double end = 1.0D;
        // 点到包围盒的距离平方沿线段为凸函数。
        for (int iteration = 0; iteration < 24; iteration++) {
            double left = (start * 2.0D + end) / 3.0D;
            double right = (start + end * 2.0D) / 3.0D;
            if (box.distanceToSqr(from.lerp(to, left)) <= box.distanceToSqr(from.lerp(to, right))) {
                end = right;
            } else {
                start = left;
            }
        }
        return box.distanceToSqr(from.lerp(to, (start + end) * 0.5D)) <= RADIUS * RADIUS;
    }

    private DamageSource damage(ServerLevel level) {
        int message = this.random.nextInt(3);
        String worldName = level.getServer().getWorldData().getLevelName();
        return new DamageSource(
                level.damageSources().source(DamageTypeRegistry.SURFACE_ANOMALY).typeHolder()) {
            @Override
            public Component getLocalizedDeathMessage(LivingEntity victim) {
                return switch (message) {
                    case 1 ->
                        Component.translatable(
                                "death.attack.surface_anomaly.world", victim.getDisplayName(), worldName);
                    case 2 ->
                        Component.translatable(
                                "death.attack.surface_anomaly.higher_dimension", victim.getDisplayName());
                    default -> Component.translatable("death.attack.surface_anomaly", victim.getDisplayName());
                };
            }
        };
    }

    public static void suppressExperience(LivingDeathEvent event) {
        if (event.getSource().is(DamageTypeRegistry.SURFACE_ANOMALY)) {
            event.getEntity().skipDropExperience();
        }
    }

    public static void suppressDrops(LivingDropsEvent event) {
        if (event.getSource().is(DamageTypeRegistry.SURFACE_ANOMALY)) {
            event.setCanceled(true);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
