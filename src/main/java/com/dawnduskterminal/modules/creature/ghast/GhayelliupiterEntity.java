package com.dawnduskterminal.modules.creature.ghast;

import com.dawnduskterminal.modules.creature.entity.FriendlyFaction;
import com.dawnduskterminal.modules.creature.ghast.content.Ghasbigail;
import com.dawnduskterminal.modules.creature.ghast.content.GhastFruity;
import com.dawnduskterminal.modules.creature.ghast.content.Ghayelliupiter;
import com.dawnduskterminal.modules.experiment.upgrade.SilenceEffect;
import com.dawnduskterminal.modules.ysm.GhayelliupiterYsm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.dawnduskterminal.modules.ysm.YsmPackUser;
import com.dawnduskterminal.world.LocalSpawnLimit;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import twilightforest.init.TFSounds;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class GhayelliupiterEntity extends Ghast implements YsmPackUser {
    private static final EntityDataAccessor<CompoundTag> DATA_YSM =
            SynchedEntityData.defineId(GhayelliupiterEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> ARMS =
            SynchedEntityData.defineId(GhayelliupiterEntity.class, EntityDataSerializers.INT);
    private static final int CAPACITY = 6;
    private static final int ANIMATION_TICKS = 80;
    private static final int DRAW = ANIMATION_TICKS - 36;
    private static final int FIRE_INTERVAL = 80;
    private static final int RANGE = 100;
    private final int[] arms = new int[4];
    private final List<UUID> drones = new ArrayList<>();
    // 无人机暂时无法查到时，若其最后所在区块尚未加载实体，母体仍为其保留名额。
    private final Map<UUID, Long> droneChunks = new HashMap<>();
    // 触须开始动作时即扣除库存，释放前的无人机单独计入容量，取消或释放失败时退回库存。
    private int reserves = CAPACITY;
    private int production;
    private int launchDelay;
    private int fireDelay = 60;

    public GhayelliupiterEntity(EntityType<? extends Ghast> type, Level level) {
        super(type, level);
        launchDelay = random.nextIntBetweenInclusive(20, 120);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return null;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Ghast.createAttributes()
                .add(Attributes.MAX_HEALTH, 300)
                .add(Attributes.ARMOR, 10)
                .add(Attributes.FOLLOW_RANGE, RANGE);
    }

    public static final int NATURAL_CAP = 1;

    public static boolean checkGhayelliupiterSpawnRules(
            EntityType<GhayelliupiterEntity> type,
            ServerLevelAccessor level,
            MobSpawnType reason,
            BlockPos pos,
            RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL
                && (reason != MobSpawnType.NATURAL
                        || random.nextInt(8) == 0 && hasNaturalSpawnRoom(level.getLevel(), pos));
    }

    public static boolean hasNaturalSpawnRoom(ServerLevel level, BlockPos pos) {
        return LocalSpawnLimit.hasRoom(level, pos, GhayelliupiterEntity.class, NATURAL_CAP, mother -> true);
    }

    /** 交战中不按距离消失：玩家离开之后亦不会消失 */
    @Override
    public boolean requiresCustomPersistence() {
        return this.getTarget() != null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ARMS, 0);
        builder.define(DATA_YSM, new CompoundTag());
    }

    @Override
    public EntityDataAccessor<CompoundTag> ysmData() {
        return DATA_YSM;
    }

    @Override
    public YsmModel defaultYsmModel() {
        return GhayelliupiterYsm.MAIN;
    }

    public boolean animating(int arm) {
        return (entityData.get(ARMS) & (1 << arm)) != 0;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // 原版恶魂的飞行与转向目标分别占用 MOVE 和 LOOK，射击目标不占用控制标志。
        goalSelector.removeAllGoals(goal -> goal.getFlags().isEmpty());
        targetSelector.removeAllGoals(goal -> true);
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
        FriendlyFaction.addTargetGoal(this, 2);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server) || !isAlive() || isNoAi()) return;
        GhastEliteTear.spawn(
                server,
                this,
                position()
                        .add(
                                (random.nextDouble() - .5) * 6,
                                random.nextDouble() * 3.5,
                                (random.nextDouble() - .5) * 6));
        LivingEntity target = getTarget();
        boolean engaged = target != null && target.isAlive() && distanceToSqr(target) <= RANGE * RANGE;
        if (engaged) {
            Vec3 delta = target.position().subtract(position());
            setYRot((float) -Math.toDegrees(Math.atan2(delta.x, delta.z)));
            yBodyRot = getYRot();
        }
        boolean canFire = engaged && !SilenceEffect.blocksLaunch(this);
        if (canFire && hasLineOfSight(target)) {
            if (--fireDelay <= 0) {
                Vec3 muzzle = local(1.75, 1.5, 4).add(position());
                CarminiteFireball shot = Ghayelliupiter.FIREBALL.get().create(server);
                if (shot != null) {
                    shot.setOwner(this);
                    shot.setPos(muzzle);
                    shot.setDeltaMovement(target.getBoundingBox()
                            .getCenter()
                            .subtract(muzzle)
                            .normalize()
                            .scale(.8));
                    server.addFreshEntity(shot);
                    playSound(
                            TFSounds.UR_GHAST_SHOOT.get(), 10F, .5F + (random.nextFloat() - random.nextFloat()) * .2F);
                }
                fireDelay = FIRE_INTERVAL;
            }
        }
        setCharging(canFire && (fireDelay <= 10 || fireDelay > FIRE_INTERVAL - 6));
        updateDrones(server, engaged);
    }

    private Vec3 local(double x, double y, double z) {
        return new Vec3(x, y, z).yRot((float) -Math.toRadians(yBodyRot));
    }

    void rememberDrone(UUID id, BlockPos pos) {
        droneChunks.put(id, ChunkPos.asLong(pos));
    }

    private void updateDrones(ServerLevel level, boolean engaged) {
        if (tickCount % 20 == 0) {
            Iterator<UUID> iterator = drones.iterator();
            while (iterator.hasNext()) {
                UUID id = iterator.next();
                if (level.getEntity(id) instanceof GhastFruityEntity drone) {
                    if (!drone.isAlive()) {
                        iterator.remove();
                        droneChunks.remove(id);
                    } else {
                        droneChunks.put(id, ChunkPos.asLong(drone.blockPosition()));
                    }
                } else {
                    Long chunk = droneChunks.get(id);
                    if (chunk == null || level.areEntitiesLoaded(chunk)) {
                        iterator.remove();
                        droneChunks.remove(id);
                    }
                }
            }
            if (engaged && !drones.isEmpty()) distribute(level);
        }
        int pending = 0;
        int mask = 0;
        for (int i = 0; i < 4; i++) {
            if (!engaged && arms[i] > DRAW) {
                arms[i] = 0;
                reserves++;
            }
            if (arms[i] > 0 && --arms[i] == DRAW && !launch(level, i)) reserves++;
            if (arms[i] > DRAW) pending++;
            if (arms[i] > 0) mask |= 1 << i;
        }
        if (drones.size() + pending + reserves < CAPACITY) {
            if (production <= 0) production = random.nextIntBetweenInclusive(400, 600);
            if (--production == 0) reserves++;
        }
        if (engaged && launchDelay > 0) launchDelay--;
        int free = ~mask & 0b1111;
        if (engaged && reserves > 0 && launchDelay <= 0 && free != 0) {
            // 每次清除最低置位，按触须编号从小到大跳过未选中的空闲位置。
            int skip = random.nextInt(Integer.bitCount(free));
            while (skip-- > 0) free &= free - 1;
            int arm = Integer.numberOfTrailingZeros(free);
            arms[arm] = ANIMATION_TICKS;
            mask |= 1 << arm;
            reserves--;
            launchDelay = random.nextIntBetweenInclusive(20, 120);
        }
        entityData.set(ARMS, mask);
    }

    private void distribute(ServerLevel level) {
        if (drones.size() == 1) {
            if (level.getEntity(drones.getFirst()) instanceof GhastFruityEntity drone && !drone.drawing())
                drone.setTarget(getTarget());
            return;
        }
        List<LivingEntity> targets = new ArrayList<>();
        targets.add(getTarget());
        for (LivingEntity e : level.getEntitiesOfClass(
                LivingEntity.class,
                getBoundingBox().inflate(RANGE),
                e -> (e instanceof Player || FriendlyFaction.isMember(e))
                        && e != getTarget()
                        && canAttack(e)
                        && distanceToSqr(e) <= RANGE * RANGE
                        && hasLineOfSight(e))) {
            if (targets.size() >= drones.size()) break;
            targets.add(e);
        }
        for (int i = targets.size() - 1; i > 0; i--) java.util.Collections.swap(targets, i, random.nextInt(i + 1));
        int offset = 0;
        for (UUID id : drones) {
            if (level.getEntity(id) instanceof GhastFruityEntity drone && !drone.drawing())
                drone.setTarget(targets.get(offset++ % targets.size()));
        }
    }

    // 按 spawns1 至 spawns4 的三级触须枢轴采样。第 36 至 52 刻每两刻取一个末端位置。
    private static final Vec3[] DRAW_PATH = {
        new Vec3(.92, -2.74, .96), new Vec3(.98, -3.10, .98), new Vec3(1.08, -3.48, 1.01),
        new Vec3(1.33, -3.97, 1.21), new Vec3(1.66, -4.42, 1.45), new Vec3(1.99, -5.40, 2.01),
        new Vec3(2.80, -6.71, 3.19), new Vec3(4.19, -7.39, 4.70), new Vec3(5.75, -7.26, 6.19)
    };
    static final int DRAW_TICKS = 2 * (DRAW_PATH.length - 1);

    Vec3 armPoint(int arm, int elapsed) {
        int i = elapsed / 2;
        Vec3 p = elapsed % 2 == 0 ? DRAW_PATH[i] : DRAW_PATH[i].lerp(DRAW_PATH[i + 1], .5);
        return position().add(local(arm % 2 == 0 ? -p.x : p.x, p.y, arm < 2 ? -p.z : p.z));
    }

    private boolean launch(ServerLevel level, int arm) {
        GhastFruityEntity drone = random.nextBoolean()
                ? Ghasbigail.DRONE.get().create(level)
                : GhastFruity.GHASTFRUITY.get().create(level);
        if (drone == null) return false;
        if (!(drone instanceof GhasbigailEntity)) {
            var pool = GhastFruityEntity.HeldBlock.values();
            drone.setHeldBlock(pool[1 + random.nextInt(pool.length - 1)]);
        }
        Vec3 point = armPoint(arm, 0);
        drone.moveTo(point.x, point.y - drone.getBbHeight() / 2, point.z, getYRot(), 0);
        if (!level.noCollision(drone)
                || !level.noCollision(
                        drone,
                        drone.getBoundingBox().move(armPoint(arm, DRAW_TICKS).subtract(point)))) {
            // 低空释放遇到地形时先爬升，再尝试释放。此次尝试不消耗库存。
            moveControl.setWantedPosition(getX(), getY() + 12, getZ(), 1);
            return false;
        }
        drone.bindCarrier(this, arm);
        if (!level.addFreshEntity(drone)) return false;
        drones.add(drone.getUUID());
        droneChunks.put(drone.getUUID(), ChunkPos.asLong(drone.blockPosition()));
        return true;
    }

    public boolean owns(UUID id) {
        return drones.contains(id);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Reserves", reserves);
        tag.putInt("Production", production);
        tag.putInt("LaunchDelay", launchDelay);
        tag.putInt("FireDelay", fireDelay);
        tag.putIntArray("Arms", arms);
        long[] chunks = new long[drones.size()];
        for (int i = 0; i < drones.size(); i++) {
            UUID id = drones.get(i);
            tag.putUUID("Drone" + i, id);
            chunks[i] = droneChunks.getOrDefault(id, ChunkPos.INVALID_CHUNK_POS);
        }
        tag.putLongArray("DroneChunks", chunks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!tag.contains("Reserves")) return;
        reserves = tag.getInt("Reserves");
        production = tag.getInt("Production");
        launchDelay = tag.getInt("LaunchDelay");
        fireDelay = tag.getInt("FireDelay");
        int[] saved = tag.getIntArray("Arms");
        if (saved.length == 4) System.arraycopy(saved, 0, arms, 0, 4);
        drones.clear();
        droneChunks.clear();
        long[] chunks = tag.getLongArray("DroneChunks");
        for (int i = 0; i < CAPACITY; i++) {
            if (!tag.hasUUID("Drone" + i)) continue;
            UUID id = tag.getUUID("Drone" + i);
            drones.add(id);
            if (i < chunks.length && chunks[i] != ChunkPos.INVALID_CHUNK_POS) droneChunks.put(id, chunks[i]);
        }
    }
}
