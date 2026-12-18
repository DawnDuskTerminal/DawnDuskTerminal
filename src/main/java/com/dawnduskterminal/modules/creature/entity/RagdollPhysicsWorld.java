package com.dawnduskterminal.modules.creature.entity;

import static org.ode4j.ode.DJoint.PARAM_N.dParamHiStop1;
import static org.ode4j.ode.DJoint.PARAM_N.dParamHiStop2;
import static org.ode4j.ode.DJoint.PARAM_N.dParamLoStop1;
import static org.ode4j.ode.DJoint.PARAM_N.dParamLoStop2;
import static org.ode4j.ode.OdeConstants.dContactApprox1;
import static org.ode4j.ode.OdeConstants.dContactMotionN;
import static org.ode4j.ode.OdeConstants.dContactSlip1;
import static org.ode4j.ode.OdeConstants.dContactSlip2;
import static org.ode4j.ode.OdeConstants.dContactSoftCFM;
import static org.ode4j.ode.OdeConstants.dContactSoftERP;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.content.GhastElite;
import com.dawnduskterminal.modules.creature.content.GhastEliteCorpse;
import com.dawnduskterminal.modules.creature.content.LivingArmor;
import com.dawnduskterminal.modules.creature.content.LivingArmorCorpse;
import com.dawnduskterminal.modules.creature.content.RangerCorpse;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.Bone;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.Joint;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.JointKind;
import com.dawnduskterminal.modules.creature.network.DeathMotionPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.ode4j.math.DMatrix3;
import org.ode4j.math.DQuaternion;
import org.ode4j.math.DQuaternionC;
import org.ode4j.math.DVector3;
import org.ode4j.math.DVector3C;
import org.ode4j.ode.DAABB;
import org.ode4j.ode.DAABBC;
import org.ode4j.ode.DBody;
import org.ode4j.ode.DBox;
import org.ode4j.ode.DCapsule;
import org.ode4j.ode.DContact;
import org.ode4j.ode.DContactBuffer;
import org.ode4j.ode.DContactGeom;
import org.ode4j.ode.DContactJoint;
import org.ode4j.ode.DGeom;
import org.ode4j.ode.DHingeJoint;
import org.ode4j.ode.DJointGroup;
import org.ode4j.ode.DMass;
import org.ode4j.ode.DRotation;
import org.ode4j.ode.DSpace;
import org.ode4j.ode.DUniversalJoint;
import org.ode4j.ode.DWorld;
import org.ode4j.ode.OdeHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 每个服务端维度维护一个独立的刚体世界。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class RagdollPhysicsWorld {
    private static final int LIMIT = 8;
    private static final int SUBSTEPS = 3;
    private static final int QUIET_SAMPLES = 10;
    private static final int CONTACT_LIMIT = 8;
    private static final double STEP = 1.0 / (20 * SUBSTEPS);
    private static final double CONTACT_LAYER = 0.002;
    private static final double MAX_CONTACT_SPEED = 1.5;
    private static final double MAX_PUSH_SPEED = 3.2;
    private static final double WAKE_MARGIN = 0.02;
    private static final double PLAYER_CONTACT_MARGIN = 0.08;
    private static final double REST_LINEAR = 0.05;
    private static final double REST_ANGULAR = 0.15;
    /** 整具协同休眠的持续子步数，与 {@code world.setAutoDisableSteps(10)} 取同一时长。 */
    private static final int GROUP_SLEEP_STEPS = 10;
    /** 默认寿命 25 秒，与 {@link RagdollCorpseEntity#LIFE_TICKS} 一致。 */
    public static final int DEFAULT_LIFETIME_SECONDS = 25;

    public static final int MIN_LIFETIME_SECONDS = 1;
    /** 秒数上限取 int 最大值，换算刻数时使用 long，避免溢出。 */
    public static final int MAX_LIFETIME_SECONDS = Integer.MAX_VALUE;

    public static final int NO_EXPIRY_SECONDS = -1;
    private static volatile int lifetimeSeconds = DEFAULT_LIFETIME_SECONDS;

    private static final Map<ServerLevel, RagdollPhysicsWorld> WORLDS = new IdentityHashMap<>();

    public enum SpawnOutcome {
        SPAWNED,
        UNLOADED,
        PLACEMENT_BLOCKED,
        CREATE_FAILED,
        ADD_FAILED
    }

    public static int lifetimeSeconds() {
        return lifetimeSeconds;
    }

    public static void setLifetimeSeconds(int seconds) {
        if (seconds != NO_EXPIRY_SECONDS && (seconds < MIN_LIFETIME_SECONDS || seconds > MAX_LIFETIME_SECONDS)) {
            throw new IllegalArgumentException("Lifetime seconds must be -1 or within 1.." + MAX_LIFETIME_SECONDS);
        }
        lifetimeSeconds = seconds;
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        lifetimeSeconds = DEFAULT_LIFETIME_SECONDS;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        lifetimeSeconds = DEFAULT_LIFETIME_SECONDS;
    }

    public static boolean supported(Mob mob) {
        return skeletonOf(mob) != null
                || mob instanceof StringEntity
                || mob instanceof GhayelliupiterEntity
                || mob instanceof GhastFruityEntity
                || mob instanceof VirtualImageEntity
                || mob instanceof TowerGhastEntity;
    }

    @SubscribeEvent
    public static void observeRanger(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof ForestRangerEntity ranger
                && ranger.level() instanceof ServerLevel level
                && RagdollSettings.get(level.getServer()).mode() == Mode.SERVER) {
            RangerRagdollPose.observe(ranger);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob source)
                || !(source.level() instanceof ServerLevel level)
                || !supported(source)) return;
        // 同一次死亡仅进入一个队列。后续切换模式或尸体数量达到上限均不重新选择路径。
        Mode route = RagdollSettings.get(level.getServer()).route(skeletonOf(source) != null);
        if (!DeathMotionPayload.Pending.capture(source, event, route)) return;
        var existing = WORLDS.get(level);
        if (existing != null) existing.pending.remove(source);
        if (route != Mode.SERVER) return;
        if (WORLDS.isEmpty()) {
            OdeHelper.initODE2(0);
        }
        RagdollPhysicsWorld scene = WORLDS.computeIfAbsent(level, RagdollPhysicsWorld::new);
        if (scene.pending.size() < LIMIT - scene.corpses.size()) {
            float turn = Mth.wrapDegrees(source.yBodyRot - source.yBodyRotO);
            float yawRate = source.tickCount > 0 ? RangerRagdollPose.angularRate(-turn * Mth.DEG_TO_RAD) : 0;
            // 只有森林游侠的主动作能换算成初始四肢角速度；其余体型的曲线没有对应资产，从绑定姿势起落。
            RangerRagdollPose pose = source instanceof ForestRangerEntity ranger
                    ? RangerRagdollPose.capture(ranger)
                    : RangerRagdollPose.BIND;
            int appearance = source instanceof ForestRangerEntity ranger
                    ? ranger.getAppearance().ordinal()
                    : 0;
            ItemStack mainHand = source.getMainHandItem().copy();
            ItemStack offhand = source.getOffhandItem().copy();
            scene.pending.put(source, new Death(event, pose, yawRate, appearance, mainHand, offhand));
        }
    }

    /** 只有登记过尸体类型的生物才进入布娃娃路径，其余死亡保持原版表现。 */
    private static RagdollSkeleton skeletonOf(LivingEntity source) {
        if (source instanceof ForestRangerEntity) {
            return RagdollSkeleton.FOREST_RANGER;
        }
        if (source instanceof LivingArmorEntity) {
            return RagdollSkeleton.LIVING_ARMOR;
        }
        if (source instanceof GhastEliteEntity) {
            return RagdollSkeleton.GHAST_ELITE;
        }
        return null;
    }

    /** 按实体类型查找对应的布娃娃骨架；不受支持的类型返回 {@code null}。 */
    public static RagdollSkeleton skeletonOfType(EntityType<?> type) {
        if (type == ForestRanger.FOREST_RANGER.get()) {
            return RagdollSkeleton.FOREST_RANGER;
        }
        if (type == LivingArmor.LIVING_ARMOR.get()) {
            return RagdollSkeleton.LIVING_ARMOR;
        }
        if (type == GhastElite.GHAST_ELITE.get()) {
            return RagdollSkeleton.GHAST_ELITE;
        }
        return null;
    }

    public static EntityType<? extends RagdollCorpseEntity> corpseType(RagdollSkeleton skeleton) {
        if (skeleton == RagdollSkeleton.LIVING_ARMOR) {
            return LivingArmorCorpse.TYPE.get();
        }
        if (skeleton == RagdollSkeleton.GHAST_ELITE) {
            return GhastEliteCorpse.TYPE.get();
        }
        return RangerCorpse.TYPE.get();
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        RagdollPhysicsWorld scene = WORLDS.get(event.getLevel());
        if (scene != null) {
            scene.tick();
        }
    }

    /** 直接按指定体型投放一具尸体；不经过生物死亡事件，也不受每维度 8 具的普通上限约束。 */
    public static SpawnOutcome spawnDirect(
            ServerLevel level, RagdollSkeleton skeleton, Vec3 origin, float bodyRot, List<ItemStack> armor) {
        if (WORLDS.isEmpty()) {
            OdeHelper.initODE2(0);
        }
        RagdollPhysicsWorld scene = WORLDS.computeIfAbsent(level, RagdollPhysicsWorld::new);
        return scene.addDirect(skeleton, origin, bodyRot, armor);
    }

    /** 所有维度当前的实际尸体数量。 */
    public static int countAll() {
        int total = 0;
        for (RagdollPhysicsWorld scene : WORLDS.values()) {
            total += scene.corpses.size();
        }
        return total;
    }

    public static int count(ServerLevel level) {
        RagdollPhysicsWorld scene = WORLDS.get(level);
        return scene == null ? 0 : scene.corpses.size();
    }

    /** 清除所有维度的尸体、待结算死亡与缓存的刚体资源。 */
    public static int clearAll() {
        int removed = 0;
        for (RagdollPhysicsWorld scene : new ArrayList<>(WORLDS.values())) {
            removed += scene.clear();
        }
        return removed;
    }

    /** 只有全部分段均被 ODE 禁用，尸体才算物理休眠。 */
    public static boolean isSleeping(RagdollCorpseEntity entity) {
        Doll doll = findDoll(entity);
        return doll != null && doll.isSleeping();
    }

    /** 返回 ODE 碰撞几何的实际边界，而非用于追踪实体的包围盒。 */
    public static AABB physicsBounds(RagdollCorpseEntity entity) {
        Doll doll = findDoll(entity);
        if (doll == null) {
            throw new IllegalArgumentException("实体不在布娃娃物理世界内");
        }
        DAABB box = doll.bounds();
        return new AABB(box.getMin0(), box.getMin1(), box.getMin2(), box.getMax0(), box.getMax1(), box.getMax2());
    }

    private static Doll findDoll(RagdollCorpseEntity entity) {
        RagdollPhysicsWorld scene = WORLDS.get(entity.level());
        if (scene != null && !entity.isRemoved()) {
            for (Doll doll : scene.corpses) {
                if (doll.entity == entity) {
                    return doll;
                }
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onTeleport(EntityTeleportEvent event) {
        Entity actor = event.getEntity();
        RagdollPhysicsWorld scene = WORLDS.get(actor.level());
        if (scene != null) scene.origins.remove(actor);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        RagdollPhysicsWorld scene = WORLDS.remove(event.getLevel());
        if (scene != null) {
            scene.corpses.forEach(Doll::destroyPhysics);
            scene.playerBox.destroy();
            scene.contacts.destroy();
            scene.space.destroy();
            scene.world.destroy();
            if (WORLDS.isEmpty()) {
                OdeHelper.closeODE();
            }
        }
    }

    private final ServerLevel level;
    private final LoadedBlocks loadedBlocks;
    private final DWorld world = OdeHelper.createWorld();
    private final DSpace space = OdeHelper.createHashSpace();
    private final DJointGroup contacts = OdeHelper.createJointGroup();
    private final DContactBuffer buffer = new DContactBuffer(CONTACT_LIMIT);
    private final DGeom.DNearCallback collide = this::collide;
    private final DGeom.DNearCallback checkSpawnContact = this::checkSpawnContact;
    private final List<Doll> corpses = new ArrayList<>();
    private final DBox playerBox = OdeHelper.createBox(1, 1, 1);
    private final Map<Entity, Vec3> origins = new IdentityHashMap<>();
    private final Map<Mob, Vec3> mobPushes = new IdentityHashMap<>();
    private final List<PlayerMove> moves = new ArrayList<>();
    private boolean pushingFast;
    private final Map<Entity, PlannedMove> planned = new IdentityHashMap<>();
    private final Map<UUID, PlayerInput> inputs = new HashMap<>();

    private record PlayerMove(AABB box, Vec3 delta) {}

    private record PlannedMove(AABB box, Vec3 delta, long tick) {}

    private record PlayerInput(float xxa, float zza, long tick) {}

    private record Death(
            LivingDeathEvent event,
            RangerRagdollPose pose,
            float yawRate,
            int appearance,
            ItemStack mainHand,
            ItemStack offhand) {}

    private final Map<LivingEntity, Death> pending = new LinkedHashMap<>();
    private final Map<BlockPos, Terrain> terrain = new HashMap<>();
    private Set<BlockPos> nearby = new HashSet<>();

    private RagdollPhysicsWorld(ServerLevel level) {
        this.level = level;
        this.loadedBlocks = new LoadedBlocks(level);
        world.setGravity(0, -9.81, 0);
        world.setCFM(1e-5);
        world.setDamping(0.02, 0.065);
        world.setContactSurfaceLayer(CONTACT_LAYER);
        world.setContactMaxCorrectingVel(MAX_CONTACT_SPEED);
        world.setAutoDisableFlag(true);
        world.setAutoDisableLinearThreshold(REST_LINEAR);
        world.setAutoDisableAngularThreshold(REST_ANGULAR);
        world.setAutoDisableSteps(10);
        world.setAutoDisableAverageSamplesCount(3);
    }

    private void tick() {
        Iterator<Doll> iterator = corpses.iterator();
        while (iterator.hasNext()) {
            Doll doll = iterator.next();
            if (doll.expired()) {
                iterator.remove();
                wakeTouching(doll.bounds());
                doll.destroy();
            }
        }
        Set<BlockPos> reuse = previous;
        previous = nearby;
        nearby = reuse;
        nearby.clear();
        pending.forEach((source, death) -> {
            if (!death.event.isCanceled() && source.isDeadOrDying() && !source.isRemoved()) {
                add(source, death);
            }
        });
        pending.clear();
        updateTerrain();
        moves.clear();
        if (corpses.isEmpty()) {
            origins.clear();
            planned.clear();
            inputs.clear();
            return;
        }
        collectMoves();
        int steps = corpses.stream().allMatch(Doll::isSleeping) && !touchesPlayer() ? 0 : SUBSTEPS;
        for (int i = 0; i < steps; i++) {
            try {
                pushingFast = false;
                if (!moves.isEmpty()) playerContacts(i, false);
                for (Doll doll : corpses) {
                    // 玩家可能在同一刻内唤醒刚体，随后求解器又将其禁用。
                    if (doll.sleepPosePublished && !doll.isSleeping()) doll.sleepPosePublished = false;
                    doll.dampLimbs();
                }
                // 迭代次数属于整个物理世界，每个子步都从常规预算开始。
                world.setQuickStepNumIterations(48);
                space.collide(null, collide);
                world.setContactMaxCorrectingVel(pushingFast ? MAX_PUSH_SPEED : MAX_CONTACT_SPEED);
                if (!world.quickStep(STEP)) {
                    for (Doll doll : corpses) {
                        doll.entity.discard();
                    }
                    return;
                }
                for (Doll doll : corpses) doll.updateGroupSleep();
            } finally {
                world.setContactMaxCorrectingVel(MAX_CONTACT_SPEED);
                contacts.empty();
            }
        }
        if (steps > 0) pushMobs();
        for (Doll doll : corpses) {
            doll.updateCollisionShapes();
            doll.publish();
        }
    }

    static boolean hasCorpses(Level level) {
        RagdollPhysicsWorld scene = WORLDS.get(level);
        return scene != null && !scene.corpses.isEmpty();
    }

    static void recordMove(Entity actor) {
        WORLDS.get(actor.level()).origins.putIfAbsent(actor, actor.position());
    }

    public static void recordPlannedMove(Entity actor, Vec3 movement) {
        if (!(actor.level() instanceof ServerLevel level)) return;
        RagdollPhysicsWorld scene = WORLDS.get(level);
        if (scene == null || scene.corpses.isEmpty() || !eligible(actor)) return;
        if (!(movement.lengthSqr() > 1e-8) || !finite(movement)) return;
        long now = level.getGameTime();
        PlannedMove existing = scene.planned.get(actor);
        if (existing != null && existing.tick == now) {
            scene.planned.put(actor, new PlannedMove(existing.box, existing.delta.add(movement), now));
        } else {
            scene.planned.put(actor, new PlannedMove(actor.getBoundingBox(), movement, now));
        }
    }

    public static void recordInput(ServerPlayer player, float xxa, float zza, boolean jumping, boolean shiftKeyDown) {
        if (player == null || !(player.level() instanceof ServerLevel level)) return;
        RagdollPhysicsWorld scene = WORLDS.get(level);
        if (scene == null) return;
        if (!Float.isFinite(xxa) || !Float.isFinite(zza) || xxa < -1.0F || xxa > 1.0F || zza < -1.0F || zza > 1.0F) {
            scene.inputs.remove(player.getUUID());
            return;
        }
        scene.inputs.put(player.getUUID(), new PlayerInput(xxa, zza, level.getGameTime()));
    }

    private static boolean eligible(Entity actor) {
        return actor.isAlive()
                && !actor.isSpectator()
                && !actor.noPhysics
                && !actor.isPassenger()
                && !(actor instanceof LivingEntity living && living.isSleeping())
                && (actor instanceof LivingEntity || actor.isPushable() || actor.canBeCollidedWith());
    }

    private static boolean finite(Vec3 value) {
        return Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z);
    }

    private void collectMoves() {
        long gameTime = level.getGameTime();
        inputs.entrySet().removeIf(entry -> gameTime - entry.getValue().tick > 4);
        Map<Entity, PlannedMove> paths = new IdentityHashMap<>(planned);
        planned.clear();
        Set<Entity> moved = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Map.Entry<Entity, PlannedMove> entry : paths.entrySet()) {
            Entity actor = entry.getKey();
            PlannedMove path = entry.getValue();
            if (!eligible(actor)) continue;
            addMove(actor, path.box, path.delta);
            moved.add(actor);
        }
        for (ServerPlayer player : level.players()) {
            origins.putIfAbsent(player, player.position());
        }
        var entries = origins.entrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            Entity actor = entry.getKey();
            if (actor.level() != level || !eligible(actor)) {
                entries.remove();
                continue;
            }
            Vec3 delta = actor.position().subtract(entry.getValue());
            if (actor instanceof ServerPlayer) entry.setValue(actor.position());
            else entries.remove();
            double distanceSquared = delta.lengthSqr();
            if (!(distanceSquared > 1e-6 && distanceSquared <= 0.6 * 0.6)) continue;
            // 接受合并到同一刻的两步疾跑。更大的位移仅更新起点，不沿瞬移路径推动尸体。
            if (!moved.contains(actor)) {
                addMove(actor, actor.getBoundingBox().move(delta.reverse()), delta);
            }
            moved.add(actor);
        }
        for (ServerPlayer player : level.players()) {
            if (moved.contains(player) || !eligible(player)) continue;
            PlayerInput input = inputs.get(player.getUUID());
            if (input == null || gameTime - input.tick > 3) continue;
            Vec3 intended = intendedMovement(player, input);
            if (intended != null) {
                addMove(player, player.getBoundingBox(), intended);
            }
        }
    }

    private Vec3 intendedMovement(ServerPlayer player, PlayerInput input) {
        double magnitude = Math.sqrt(input.xxa * input.xxa + input.zza * input.zza);
        if (magnitude < 0.01) return null;
        double scale = Math.min(1.0, magnitude) / magnitude;
        double yaw = player.getYRot() * Mth.DEG_TO_RAD;
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        double dx = input.xxa * cos - input.zza * sin;
        double dz = input.zza * cos + input.xxa * sin;
        double speed = Math.min(0.3, player.getSpeed() * 2.16);
        if (!(speed > 0.001)) return null;
        return new Vec3(dx * scale * speed, 0, dz * scale * speed);
    }

    private boolean addMove(Entity actor, AABB box, Vec3 delta) {
        double distanceSquared = delta.lengthSqr();
        if (!(distanceSquared > 1e-6 && distanceSquared <= 0.6 * 0.6) || !finite(delta) || !finite(box.getCenter())) {
            return false;
        }
        AABB swept = box.expandTowards(delta);
        for (Doll doll : corpses) {
            // 人形骨架按根段中心判定，与既有实现逐位相同；
            // 跨度大的骨架（大恶魂 23 格）按整具包围盒判定，否则体侧与触手的接触会被漏掉。
            if (!nearSwept(doll, swept)) continue;
            // 扫掠范围穿过地形时不施力，避免隔墙推动或把位置校正当成移动。
            if (!level.getBlockCollisions(actor, swept.deflate(1e-6)).iterator().hasNext()) {
                moves.add(new PlayerMove(box, delta));
                return true;
            }
            return false;
        }
        return false;
    }

    /** 玩家扫掠盒是否落在该尸体的判定范围内。 */
    private static boolean nearSwept(Doll doll, AABB swept) {
        if (doll.skeleton.reach() > 4) {
            return gapSquared(swept, bounds(doll)) <= 4;
        }
        return swept.distanceToSqr(vector(doll.bodies[0].getPosition())) <= 4;
    }

    private static double gapSquared(AABB a, AABB b) {
        double x = Math.max(0, Math.max(a.minX - b.maxX, b.minX - a.maxX));
        double y = Math.max(0, Math.max(a.minY - b.maxY, b.minY - a.maxY));
        double z = Math.max(0, Math.max(a.minZ - b.maxZ, b.minZ - a.maxZ));
        return x * x + y * y + z * z;
    }

    private static AABB bounds(Doll doll) {
        DAABB box = doll.bounds();
        return new AABB(box.getMin0(), box.getMin1(), box.getMin2(), box.getMax0(), box.getMax1(), box.getMax2());
    }

    private boolean touchesPlayer() {
        if (moves.isEmpty()) return false;
        for (int i = 0; i < SUBSTEPS; i++) {
            if (playerContacts(i, true)) return true;
        }
        return false;
    }

    // 独立运动学盒不进入地形空间。只传递接近方向的法向速度，不按重叠深度推开尸体。
    private boolean playerContacts(int step, boolean probe) {
        for (PlayerMove move : moves) {
            AABB box = move.box;
            Vec3 center = box.getCenter().add(move.delta.scale((step + 1.0) / SUBSTEPS));
            playerBox.setLengths(
                    box.getXsize() + PLAYER_CONTACT_MARGIN * 2,
                    box.getYsize() + PLAYER_CONTACT_MARGIN * 2,
                    box.getZsize() + PLAYER_CONTACT_MARGIN * 2);
            playerBox.setPosition(center.x, center.y, center.z);
            for (Doll doll : corpses) {
                for (DBody body : doll.bodies) {
                    DGeom part = body.getFirstGeom();
                    if (playerBox.getAABB().isDisjoint(part.getAABB())) continue;
                    int count = OdeHelper.collide(part, playerBox, CONTACT_LIMIT, buffer.getGeomBuffer());
                    for (int i = 0; i < count; i++) {
                        DContact contact = buffer.get(i);
                        double speed = move.delta.dot(vector(contact.geom.normal)) * 20;
                        if (speed <= REST_LINEAR || contact.geom.depth <= 0) continue;
                        if (probe) return true;
                        if (!body.isEnabled()) {
                            for (DBody segment : doll.bodies) segment.enable();
                        }
                        if (blockedAhead(doll, contact.geom.normal)) continue;
                        contact.surface.mode = dContactMotionN | dContactSoftERP | dContactSoftCFM;
                        // 低速轻触时减小推动，快速撞击仍受接触速度上限约束。
                        double push = Math.min(speed * Math.min(0.8, 0.1 + speed * 0.18), MAX_PUSH_SPEED);
                        contact.surface.motionN = push;
                        contact.surface.soft_erp = 0;
                        contact.surface.soft_cfm = 1.0e-5;
                        contact.surface.mu = 0;
                        OdeHelper.createContactJoint(world, contacts, contact).attach(body, null);
                        if (push > MAX_CONTACT_SPEED) pushingFast = true;
                    }
                }
            }
        }
        return false;
    }

    /** 整具水平前方 0.4 格内有方块碰撞体时按旧上限推压，避免把尸体压入墙体。 */
    private boolean blockedAhead(Doll doll, DVector3C normal) {
        Vec3 facing = vector(normal);
        double horizontal = Math.hypot(facing.x, facing.z);
        if (horizontal < 1.0e-4) return false;
        double dx = facing.x / horizontal * 0.4;
        double dz = facing.z / horizontal * 0.4;
        for (DBody body : doll.bodies) {
            DAABBC bounds = body.getFirstGeom().getAABB();
            AABB probe = new AABB(
                    bounds.getMin0() + dx + 1.0e-4,
                    bounds.getMin1() + 0.05,
                    bounds.getMin2() + dz + 1.0e-4,
                    bounds.getMax0() + dx - 1.0e-4,
                    bounds.getMax1() - 0.05,
                    bounds.getMax2() + dz - 1.0e-4);
            if (probe.minX > probe.maxX || probe.minY > probe.maxY || probe.minZ > probe.maxZ) continue;
            if (level.getBlockCollisions(null, probe).iterator().hasNext()) {
                return true;
            }
        }
        return false;
    }

    // 每个生物每刻仅接受最强的一次水平响应，已有速度与击退不受限速影响。
    private void pushMobs() {
        for (Doll doll : corpses) {
            if (doll.entity.isRemoved() || doll.isSleeping()) continue;
            for (Mob mob : level.getEntitiesOfClass(Mob.class, physicsBounds(doll.entity))) {
                if (!mob.isPushable() || mob.noPhysics || mob.isPassenger() || mob.isVehicle() || mob.isSleeping())
                    continue;
                AABB box = mob.getBoundingBox();
                Vec3 center = box.getCenter();
                playerBox.setLengths(box.getXsize(), box.getYsize(), box.getZsize());
                playerBox.setPosition(center.x, center.y, center.z);
                for (DBody body : doll.bodies) {
                    if (!body.isEnabled()) continue;
                    DGeom part = body.getFirstGeom();
                    if (playerBox.getAABB().isDisjoint(part.getAABB())) continue;
                    int count = OdeHelper.collide(part, playerBox, CONTACT_LIMIT, buffer.getGeomBuffer());
                    for (int i = 0; i < count; i++) {
                        var contact = buffer.get(i).geom;
                        if (contact.depth <= 0) continue;
                        Vec3 normal = vector(contact.normal).reverse().multiply(1, 0, 1);
                        if (normal.lengthSqr() < 0.25) continue;
                        normal = normal.normalize();
                        Vec3 arm = vector(contact.pos).subtract(vector(body.getPosition()));
                        Vec3 velocity = vector(body.getLinearVel())
                                .add(vector(body.getAngularVel()).cross(arm));
                        double speed = velocity.dot(normal);
                        if (speed <= REST_LINEAR) continue;
                        double response = Math.min(0.05, speed / 80)
                                - Math.max(0, mob.getDeltaMovement().dot(normal));
                        if (response > mobPushes.getOrDefault(mob, Vec3.ZERO).length()) {
                            mobPushes.put(mob, normal.scale(response));
                        }
                    }
                }
            }
        }
        mobPushes.forEach(Mob::push);
        mobPushes.clear();
    }

    private void add(LivingEntity source, Death death) {
        RagdollSkeleton skeleton = skeletonOf(source);
        if (skeleton == null || corpses.size() >= LIMIT || !level.isPositionEntityTicking(source.blockPosition())) {
            return;
        }
        Vec3 origin = source.position();
        collectTerrain(origin, skeleton.spawn());
        RagdollCorpseEntity entity = corpseType(skeleton).create(level);
        if (entity == null) {
            return;
        }
        if (source instanceof LivingArmorEntity armor) {
            entity.publishArmor(List.of(
                    armor.getItemBySlot(EquipmentSlot.HEAD),
                    armor.getItemBySlot(EquipmentSlot.CHEST),
                    armor.getItemBySlot(EquipmentSlot.LEGS),
                    armor.getItemBySlot(EquipmentSlot.FEET)));
        }
        entity.publishHandItems(death.mainHand(), death.offhand());
        // 不接管原实体未用于移动的速度，例如禁用 AI 的实体积累的挤压速度。
        // 攻击方可能在死亡事件返回后追加击退，故在刻末读取一次最终速度。
        Vec3 impulse =
                source.isControlledByLocalInstance() ? source.getDeltaMovement().scale(20) : Vec3.ZERO;
        Doll doll = new Doll(entity, source.getUUID(), skeleton, death.appearance, source.yBodyRot, impulse);
        if (!doll.place(origin)) {
            doll.destroy();
            return;
        }
        for (Joint joint : skeleton.joints()) doll.join(joint);
        boolean posed = death.pose != RangerRagdollPose.BIND && doll.tryPose(death.pose);
        RangerRagdollPose applied = posed ? death.pose : RangerRagdollPose.BIND;
        if (death.yawRate != 0 || applied.moving()) doll.inheritMotion(applied, death.yawRate);
        doll.publish();
        if (!entity.isRemoved() && level.addFreshEntity(entity)) {
            corpses.add(doll);
            DeathMotionPayload.send(source, Mode.SERVER);
        } else {
            doll.destroy();
        }
    }

    private SpawnOutcome addDirect(RagdollSkeleton skeleton, Vec3 origin, float bodyRot, List<ItemStack> armor) {
        if (!level.isPositionEntityTicking(BlockPos.containing(origin))) {
            return SpawnOutcome.UNLOADED;
        }
        collectTerrain(origin, skeleton.spawn());
        RagdollCorpseEntity entity = corpseType(skeleton).create(level);
        if (entity == null) {
            return SpawnOutcome.CREATE_FAILED;
        }
        if (!armor.isEmpty()) {
            entity.publishArmor(armor);
        }
        Doll doll = new Doll(entity, UUID.randomUUID(), skeleton, 0, bodyRot, Vec3.ZERO);
        if (!doll.place(origin)) {
            doll.destroy();
            return SpawnOutcome.PLACEMENT_BLOCKED;
        }
        for (Joint joint : skeleton.joints()) doll.join(joint);
        doll.publish();
        if (!entity.isRemoved() && level.addFreshEntity(entity)) {
            corpses.add(doll);
            return SpawnOutcome.SPAWNED;
        }
        doll.destroy();
        return SpawnOutcome.ADD_FAILED;
    }

    /** 清空本维度尸体并销毁其 ODE 资源；暂存的死亡与待处理冲量一并丢弃。 */
    private int clear() {
        int removed = corpses.size();
        List<Doll> removedDolls = new ArrayList<>(corpses);
        corpses.clear();
        for (Doll doll : removedDolls) {
            doll.destroy();
        }
        pending.clear();
        mobPushes.clear();
        moves.clear();
        origins.clear();
        for (Terrain block : terrain.values()) {
            removeTerrain(block);
        }
        terrain.clear();
        changed.clear();
        inserted.clear();
        nearby.clear();
        previous.clear();
        return removed;
    }

    private void updateTerrain() {
        nearby.clear();
        for (Doll doll : corpses) {
            collectTerrain(vector(doll.bodies[0].getPosition()), doll.skeleton.terrain());
        }
        terrain.entrySet().removeIf(entry -> {
            if (nearby.contains(entry.getKey())) {
                return false;
            }
            removeTerrain(entry.getValue());
            return true;
        });
        resolveChanges();
    }

    private void collectTerrain(Vec3 center, RagdollSkeleton.TerrainWindow window) {
        int minY = Math.max(level.getMinBuildHeight(), Mth.floor(center.y - window.below()));
        int maxY = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(center.y + window.above()));
        if (minY > maxY) {
            return;
        }
        int radius = window.radius();
        for (BlockPos pos : BlockPos.betweenClosed(
                Mth.floor(center.x - radius),
                minY,
                Mth.floor(center.z - radius),
                Mth.floor(center.x + radius),
                maxY,
                Mth.floor(center.z + radius))) {
            if (nearby.add(pos.immutable())) {
                refreshBlock(pos);
            }
        }
    }

    private void refreshBlock(BlockPos pos) {
        VoxelShape shape = loadedBlocks.getBlockState(pos).getCollisionShape(loadedBlocks, pos);
        Terrain existing = terrain.get(pos);
        if (existing != null && existing.shape == shape) {
            return;
        }
        if (existing != null) {
            removeTerrain(existing);
            terrain.remove(pos);
        }
        if (!shape.isEmpty()) {
            List<DGeom> boxes = new ArrayList<>();
            shape.forAllBoxes((x0, y0, z0, x1, y1, z1) -> {
                DGeom geom = OdeHelper.createBox(space, x1 - x0, y1 - y0, z1 - z0);
                geom.setPosition(
                        pos.getX() + (x0 + x1) * 0.5, pos.getY() + (y0 + y1) * 0.5, pos.getZ() + (z0 + z1) * 0.5);
                wakeTouching(geom.getAABB());
                boxes.add(geom);
            });
            terrain.put(pos.immutable(), new Terrain(shape, boxes));
            if (previous.contains(pos)) changed.add(pos.immutable());
        }
    }

    private Set<BlockPos> previous = new HashSet<>();
    private final Set<BlockPos> changed = new HashSet<>();
    private final Set<DGeom> inserted = new HashSet<>();

    private double penetration(Doll doll, DGeom obstacle) {
        double depth = 0;
        for (DBody part : doll.bodies) {
            DGeom geom = part.getFirstGeom();
            if (geom.getAABB().isDisjoint(obstacle.getAABB())) continue;
            int count = OdeHelper.collide(geom, obstacle, CONTACT_LIMIT, buffer.getGeomBuffer());
            for (int i = 0; i < count; i++) depth = Math.max(depth, buffer.get(i).geom.depth);
        }
        return depth;
    }

    public static double maxOverlap(RagdollCorpseEntity entity, boolean bodies) {
        RagdollPhysicsWorld scene = WORLDS.get(entity.level());
        Doll doll = findDoll(entity);
        if (doll == null) throw new IllegalStateException("未找到尸体");
        double depth = 0;
        if (bodies) {
            for (Doll other : scene.corpses) {
                if (other == doll) continue;
                for (DBody part : other.bodies) depth = Math.max(depth, scene.penetration(doll, part.getFirstGeom()));
            }
        } else {
            for (Terrain block : scene.terrain.values()) {
                for (DGeom box : block.boxes) depth = Math.max(depth, scene.penetration(doll, box));
            }
        }
        return depth;
    }

    private void resolveChanges() {
        if (changed.isEmpty()) return;
        for (BlockPos pos : changed) {
            Terrain current = terrain.get(pos);
            if (current != null) inserted.addAll(current.boxes);
        }
        for (Doll doll : corpses) {
            for (DGeom obstacle : inserted) {
                if (penetration(doll, obstacle) > 0.04) {
                    escape(doll);
                    break;
                }
            }
        }
        inserted.clear();
        changed.clear();
    }

    // 以 1/32 格为步长。横向移动时留出少量离地间隙，防止原有接触阻断脱离。
    private static final Vec3[] AXES = {
        new Vec3(0, 1, 0),
        new Vec3(0, -1, 0),
        new Vec3(1, 0, 0),
        new Vec3(-1, 0, 0),
        new Vec3(0, 0, 1),
        new Vec3(0, 0, -1)
    };

    // 单具搜索遇到井壁时会提前结束。独立检查同一试探位置，避免漏掉同时阻挡的上层尸体。
    private Doll upwardBlocker(Doll lower) {
        Doll found = null;
        for (Doll other : corpses) {
            if (other == lower) continue;
            for (DBody part : other.bodies) {
                if (penetration(lower, part.getFirstGeom()) <= CONTACT_LAYER) continue;
                if (found != null) {
                    return null;
                }
                found = other;
                break;
            }
        }
        return found;
    }

    private boolean supports(Doll lower, Doll upper) {
        if (upper.bodies[0].getPosition().get1()
                <= lower.bodies[0].getPosition().get1()) return false;
        for (DBody top : upper.bodies) {
            for (DBody bottom : lower.bodies) {
                DGeom a = top.getFirstGeom(), b = bottom.getFirstGeom();
                if (a.getAABB().isDisjoint(b.getAABB())) continue;
                int count = OdeHelper.collide(a, b, CONTACT_LIMIT, buffer.getGeomBuffer());
                for (int i = 0; i < count; i++) {
                    if (buffer.get(i).geom.normal.get1() > 0) return true;
                }
            }
        }
        return false;
    }

    private boolean liftPair(Doll lower, Doll upper, Vec3[] lowerStart, DAABB lowerBox) {
        if (!supports(lower, upper)) {
            return false;
        }
        Vec3[] upperStart = new Vec3[upper.bodies.length];
        for (int i = 0; i < upperStart.length; i++) upperStart[i] = vector(upper.bodies[i].getPosition());
        DAABB upperBox = upper.bounds();
        // 已有井壁接触可能略超接触层。只允许同一几何体上的浅接触保持或减小。
        Map<DGeom, Double> limits = new IdentityHashMap<>();
        Set<DGeom> originalOverlap = new HashSet<>();
        for (Terrain block : terrain.values()) {
            for (DGeom box : block.boxes) {
                if (inserted.contains(box)) {
                    if (penetration(lower, box) > CONTACT_LAYER) originalOverlap.add(box);
                    continue;
                }
                double initial = Math.max(penetration(lower, box), penetration(upper, box));
                if (initial > CONTACT_LAYER && initial < 0.04) limits.put(box, initial + 1e-8);
            }
        }
        // 在跨越支撑面前先试贴面位置，避免整步向上取整后悬空再落下。
        double surface = 0;
        for (DGeom box : originalOverlap)
            surface = Math.max(surface, box.getAABB().getMax1() - lowerBox.getMin1());
        boolean accepted = false;
        try {
            for (int step = 1; step <= 40; step++) {
                double height = step / 32.0;
                if (surface > height - 1.0 / 32 && surface < height) {
                    height = surface;
                    surface = 0;
                    step--;
                }
                Vec3 move = new Vec3(0, height, 0);
                if (!knownDestination(lowerBox, move)
                        || !knownDestination(upperBox, move)
                        || !level.isPositionEntityTicking(BlockPos.containing(lowerStart[0].add(move)))
                        || !level.isPositionEntityTicking(BlockPos.containing(upperStart[0].add(move)))) {
                    return false;
                }
                translate(lower, lowerStart, move);
                translate(upper, upperStart, move);
                for (Doll third : corpses) {
                    if (third == lower || third == upper) continue;
                    for (DBody part : third.bodies) {
                        DGeom geom = part.getFirstGeom();
                        double depth = Math.max(penetration(lower, geom), penetration(upper, geom));
                        if (depth > CONTACT_LAYER) {
                            return false;
                        }
                    }
                }
                boolean clear = true;
                for (Map.Entry<BlockPos, Terrain> entry : terrain.entrySet()) {
                    for (DGeom box : entry.getValue().boxes) {
                        double depth = Math.max(penetration(lower, box), penetration(upper, box));
                        if (depth <= limits.getOrDefault(box, CONTACT_LAYER)) continue;
                        if (!originalOverlap.contains(box) || penetration(upper, box) > CONTACT_LAYER) {
                            return false;
                        }
                        clear = false;
                    }
                }
                if (!clear) continue;
                accepted = true;
                wakeTouching(lowerBox);
                wakeTouching(upperBox);
                for (DBody part : lower.bodies) part.enable();
                for (DBody part : upper.bodies) part.enable();
                return true;
            }
            return false;
        } finally {
            if (!accepted) {
                translate(lower, lowerStart, Vec3.ZERO);
                translate(upper, upperStart, Vec3.ZERO);
            }
        }
    }

    private void escape(Doll doll) {
        Doll upper = null;
        Vec3[] start = new Vec3[doll.bodies.length];
        for (int i = 0; i < start.length; i++) start[i] = vector(doll.bodies[i].getPosition());
        DAABB old = doll.bounds();
        boolean[] blocked = new boolean[AXES.length];
        boolean accepted = false;
        doll.probing = true;
        try {
            for (int step = 1; step <= 40; step++) {
                for (int dir = 0; dir < AXES.length; dir++) {
                    if (blocked[dir]) continue;
                    Vec3 move = AXES[dir].scale(step / 32.0).add(0, dir < 2 ? 0 : 0.015625, 0);
                    if (!knownDestination(old, move)
                            || !level.isPositionEntityTicking(BlockPos.containing(start[0].add(move)))) {
                        blocked[dir] = true;
                        continue;
                    }
                    translate(doll, start, move);
                    doll.spawnBlocked = doll.pathBlocked = false;
                    for (DBody part : doll.bodies) {
                        OdeHelper.spaceCollide2(part.getFirstGeom(), space, doll, checkSpawnContact);
                        if (doll.pathBlocked) break;
                    }
                    blocked[dir] = doll.pathBlocked;
                    if (dir == 0 && doll.pathBlocked) upper = upwardBlocker(doll);
                    if (!doll.spawnBlocked) {
                        accepted = true;
                        wakeTouching(old);
                        for (DBody part : doll.bodies) part.enable();
                        return;
                    }
                }
            }
            translate(doll, start, Vec3.ZERO);
            if (upper != null && liftPair(doll, upper, start, old)) {
                accepted = true;
                return;
            }
            DawnDuskTerminal.LOGGER.warn("DDT_NO_ESCAPE：位置 {} 的尸体无法脱离新增地形。", start[0]);
        } finally {
            if (!accepted) translate(doll, start, Vec3.ZERO);
            doll.probing = doll.pathBlocked = doll.spawnBlocked = false;
        }
    }

    private static void translate(Doll doll, Vec3[] start, Vec3 move) {
        for (int i = 0; i < start.length; i++) {
            Vec3 point = start[i].add(move);
            doll.bodies[i].setPosition(point.x, point.y, point.z);
        }
    }

    private boolean knownDestination(DAABB box, Vec3 move) {
        for (BlockPos pos : BlockPos.betweenClosed(
                Mth.floor(box.getMin0() + move.x),
                Mth.floor(box.getMin1() + move.y) - 1,
                Mth.floor(box.getMin2() + move.z),
                Mth.floor(box.getMax0() + move.x),
                Mth.floor(box.getMax1() + move.y),
                Mth.floor(box.getMax2() + move.z))) {
            if (!nearby.contains(pos) || loadedBlocks.chunk(pos) == null) return false;
        }
        return true;
    }

    private void removeTerrain(Terrain removed) {
        for (DGeom box : removed.boxes) {
            wakeTouching(box.getAABB());
            box.destroy();
        }
    }

    private void wakeTouching(DAABBC removed) {
        if (corpses.isEmpty()) {
            return;
        }
        // 支撑消失不会产生接触关节，须显式唤醒接触区域内的休眠尸体。
        DAABB region = new DAABB(
                removed.getMin0() - WAKE_MARGIN, removed.getMax0() + WAKE_MARGIN,
                removed.getMin1() - WAKE_MARGIN, removed.getMax1() + WAKE_MARGIN,
                removed.getMin2() - WAKE_MARGIN, removed.getMax2() + WAKE_MARGIN);
        for (Doll doll : corpses) {
            if (!doll.isSleeping()) {
                continue;
            }
            for (DBody body : doll.bodies) {
                if (!region.isDisjoint(body.getFirstGeom().getAABB())) {
                    for (DBody part : doll.bodies) {
                        part.enable();
                    }
                    break;
                }
            }
        }
    }

    private void checkSpawnContact(Object candidate, DGeom first, DGeom second) {
        Doll doll = (Doll) candidate;
        if ((doll.probing ? doll.pathBlocked : doll.spawnBlocked) || first.getData() == second.getData()) {
            return;
        }
        int count = OdeHelper.collide(first, second, CONTACT_LIMIT, buffer.getGeomBuffer());
        for (int i = 0; i < count; i++) {
            if (buffer.get(i).geom.depth > CONTACT_LAYER) {
                doll.spawnBlocked = true;
                if (doll.probing && !inserted.contains(first) && !inserted.contains(second)) doll.pathBlocked = true;
                return;
            }
        }
    }

    private void collide(Object unused, DGeom first, DGeom second) {
        DBody a = first.getBody();
        DBody b = second.getBody();
        if (a != null
                && b != null
                && first.getData() == second.getData()
                && !((Doll) first.getData()).skeleton.selfCollision()) {
            return;
        }
        if ((a == null && b == null)
                || (a != null
                        && b != null
                        && first.getData() == second.getData()
                        && OdeHelper.areConnectedExcluding(a, b, DContactJoint.class))) {
            return;
        }
        int count = OdeHelper.collide(first, second, CONTACT_LIMIT, buffer.getGeomBuffer());
        if (count > 0 && a != null && b != null && first.getData() != second.getData()) {
            Doll left = (Doll) first.getData();
            Doll right = (Doll) second.getData();
            left.entity.markCorpseContact();
            right.entity.markCorpseContact();
            // 两具大恶魂接触时，长关节链在常规迭代次数下难以同时静止。
            if (left.skeleton == RagdollSkeleton.GHAST_ELITE && right.skeleton == RagdollSkeleton.GHAST_ELITE) {
                world.setQuickStepNumIterations(96);
            }
        }
        if (count == 1 && addCapsuleEndContact(buffer.get(0).geom, buffer.get(1).geom)) count++;
        boolean slip = count > 0 && (a == null || b == null) && allowLimbSlip(a == null ? second : first);
        for (int i = 0; i < count; i++) {
            DContact contact = buffer.get(i);
            contact.surface.mode = dContactApprox1;
            if (slip) {
                contact.surface.mode |= dContactSlip1 | dContactSlip2;
                contact.surface.slip1 = contact.surface.slip2 = 0.002;
            }
            contact.surface.mu = 0.85;
            OdeHelper.createContactJoint(world, contacts, contact).attach(a, b);
        }
    }

    // ODE4j 对贴近盒面的胶囊只返回最近点。仅在两端均浅压入同一有限面时补齐支撑，避免支点反复换端。
    private static boolean addCapsuleEndContact(DContactGeom deep, DContactGeom extra) {
        boolean boxFirst = deep.g1 instanceof DBox;
        if (!(deep.depth > 0 && deep.depth <= 2 * CONTACT_LAYER)
                || !((boxFirst ? deep.g1 : deep.g2) instanceof DBox box)
                || box.getBody() != null
                || !((boxFirst ? deep.g2 : deep.g1) instanceof DCapsule capsule)) return false;

        // 地形盒不旋转。胶囊的几何旋转已经包含相对刚体的偏置，局部 Z 轴即为轴线。
        double epsilon = 1e-8;
        DAABBC bounds = box.getAABB();
        DVector3C center = capsule.getPosition();
        DVector3 half = capsule.getRotation().columnAsNewVector(2).scale(capsule.getLength() * 0.5);
        int face = -1;
        for (int i = 0; i < 3; i++) {
            if (box.getRotation().get(i, i) != 1) return false;
            if (Math.abs(deep.normal.get(i)) > 1 - epsilon) {
                face = i;
            } else if (Math.abs(deep.normal.get(i)) > epsilon
                    || center.get(i) - Math.abs(half.get(i)) <= bounds.getMin(i) + epsilon
                    || center.get(i) + Math.abs(half.get(i)) >= bounds.getMax(i) - epsilon) return false;
        }
        if (face < 0) return false;

        // 法向指向第一个几何体。沿盒面外法向分别计算两端深度，接触位置取两表面的中点。
        double sign = Math.signum(deep.normal.get(face)) * (boxFirst ? -1 : 1);
        double plane = sign > 0 ? bounds.getMax(face) : bounds.getMin(face);
        if (deep.pos.reSub(center).dot(half) < 0) half.scale(-1);
        DVector3 near = center.reAdd(half);
        DVector3 far = center.reSub(half);
        double nearDepth = capsule.getRadius() - sign * (near.get(face) - plane);
        double depth = capsule.getRadius() - sign * (far.get(face) - plane);
        if (!(depth > epsilon && depth <= deep.depth + epsilon) || Math.abs(nearDepth - deep.depth) > epsilon)
            return false;
        near.set(face, plane - sign * nearDepth * 0.5);
        far.set(face, plane - sign * depth * 0.5);
        if (!deep.pos.isEq(near, epsilon) || deep.pos.isEq(far, epsilon)) return false;

        extra.g1 = deep.g1;
        extra.g2 = deep.g2;
        extra.side1 = extra.side2 = -1;
        extra.normal.set(deep.normal);
        extra.pos.set(far);
        extra.depth = depth;
        return true;
    }

    // 躯干接近静止时，允许摆动肢在地形上随切向力微滑，缓解关节与多点摩擦约束的冲突。
    private static boolean allowLimbSlip(DGeom part) {
        Doll doll = (Doll) part.getData();
        DBody body = part.getBody();
        int index = doll.indexOf(body);
        if (index < 0 || !doll.skeleton.isLimb(index)) return false;
        DBody torso = doll.bodies[doll.skeleton.root()];
        return torso.getLinearVel().lengthSquared() < REST_LINEAR * REST_LINEAR
                && torso.getAngularVel().lengthSquared() < REST_ANGULAR * REST_ANGULAR;
    }

    private static Vec3 vector(DVector3C value) {
        return new Vec3(value.get0(), value.get1(), value.get2());
    }

    private static float dot(Quaternionfc a, Quaternionfc b) {
        return a.x() * b.x() + a.y() * b.y() + a.z() * b.z() + a.w() * b.w();
    }

    private final class Doll {
        private final RagdollCorpseEntity entity;
        private final RagdollSkeleton skeleton;
        private final UUID sourceId;
        private final int appearance;
        private final long created = level.getGameTime();
        private final DBody[] bodies;
        private final DJointGroup bones = OdeHelper.createJointGroup();
        private final Quaternionf facing;
        private Vec3 origin;
        private boolean spawnBlocked, probing, pathBlocked;
        private Frame anchor;
        private int quietSamples;
        private int quietSteps;
        private boolean asleep;
        private boolean sleepPosePublished;

        Doll(
                RagdollCorpseEntity entity,
                UUID sourceId,
                RagdollSkeleton skeleton,
                int appearance,
                float bodyRot,
                Vec3 impulse) {
            this.entity = entity;
            this.skeleton = skeleton;
            this.bodies = new DBody[skeleton.size()];
            this.sourceId = sourceId;
            this.appearance = appearance;
            float yaw = (180.0F - bodyRot) * Mth.DEG_TO_RAD;
            facing = new Quaternionf().rotationY(yaw);
            if (!Double.isFinite(impulse.lengthSqr())) impulse = Vec3.ZERO;
            Vector3f tilt =
                    skeleton == RagdollSkeleton.GHAST_ELITE ? new Vector3f() : new Vector3f(-1.6F, 0, 0).rotate(facing);
            for (int index = 0; index < bodies.length; index++) {
                DBody body = OdeHelper.createBody(world);
                bodies[index] = body;
                body.setQuaternion(new DQuaternion(facing.w, facing.x, facing.y, facing.z));
                body.setLinearVel(
                        Mth.clamp(impulse.x, -12, 12), Mth.clamp(impulse.y, -8, 8), Mth.clamp(impulse.z, -12, 12));
                body.setAngularVel(tilt.x, tilt.y, tilt.z);
                body.setMaxAngularSpeed(24);
                if (skeleton.groupSleep()) {
                    // 整具协同休眠取代逐体自动休眠，见 updateGroupSleep。
                    body.setAutoDisableFlag(false);
                }
                RagdollSkeleton.Damping damping = skeleton.limbDamping();
                if (damping.linear() > 0 || damping.angular() > 0) {
                    body.setDamping(damping.linear(), damping.angular());
                }
                createShape(skeleton.bone(index), body);
            }
        }

        private void inheritMotion(RangerRagdollPose pose, float yawRate) {
            Vec3[] angular = new Vec3[bodies.length];
            Vec3[] linear = new Vec3[bodies.length];
            int root = skeleton.root();
            angular[root] = new Vec3(0, yawRate, 0);
            linear[root] = Vec3.ZERO;
            Vector3f axis = new Vector3f(1, 0, 0).rotate(facing);
            Vec3 lateral = new Vec3(axis.x, axis.y, axis.z);
            DVector3 lever = new DVector3();
            // 按父子顺序传播速度，使同一锚点在两段上的继承速度相等。局部俯仰均绕同一横轴。
            for (Joint joint : skeleton.joints()) {
                int parent = skeleton.index(joint.parent());
                int child = skeleton.index(joint.child());
                Vec3 delta = vector(bodies[child].getPosition()).subtract(vector(bodies[parent].getPosition()));
                Bone bone = skeleton.bone(child);
                bodies[child].vectorToWorld(bone.x() - joint.x(), bone.y() - joint.y(), bone.z() - joint.z(), lever);
                Vec3 spin = lateral.scale(RangerRagdollPose.localRate(pose, joint.child()));
                angular[child] = angular[parent].add(spin);
                linear[child] = linear[parent].add(angular[parent].cross(delta)).add(spin.cross(vector(lever)));
            }
            // 消除分段摆动引入的质心平移，不重复施加整体移动或击退。
            Vec3 sum = Vec3.ZERO;
            double mass = 0;
            for (int i = 0; i < bodies.length; i++) {
                double weight = bodies[i].getMass().getMass();
                sum = sum.add(linear[i].scale(weight));
                mass += weight;
            }
            Vec3 mean = sum.scale(1 / mass);
            for (int i = 0; i < bodies.length; i++) {
                DBody body = bodies[i];
                Vec3 v = vector(body.getLinearVel()).add(linear[i]).subtract(mean);
                Vec3 w = vector(body.getAngularVel()).add(angular[i]);
                body.setLinearVel(v.x, v.y, v.z);
                body.setAngularVel(w.x, w.y, w.z);
            }
        }

        private boolean place(Vec3 at) {
            // 先在原高度尝试，再少量抬升；此时不建立关节或接触约束。
            for (double lift : new double[] {0, 0.125, 0.25, 0.5}) {
                if (tryPlacement(at.add(0, lift, 0))) {
                    return true;
                }
                for (double step = 0.25; step <= 1.25; step += 0.25) {
                    for (int z = -1; z <= 1; z++) {
                        for (int x = -1; x <= 1; x++) {
                            if ((x != 0 || z != 0) && tryPlacement(at.add(x * step, lift, z * step))) {
                                return true;
                            }
                        }
                    }
                }
            }
            return false;
        }

        private boolean tryPlacement(Vec3 at) {
            if (!level.isPositionEntityTicking(BlockPos.containing(at))) {
                return false;
            }
            origin = at;
            positionAtBind();
            return clearPlacement();
        }

        private void positionAtBind() {
            for (int index = 0; index < bodies.length; index++) {
                Bone bone = skeleton.bone(index);
                Vec3 center = transform(bone.x(), bone.y(), bone.z());
                bodies[index].setPosition(center.x, center.y, center.z);
            }
        }

        private boolean clearPlacement() {
            spawnBlocked = false;
            for (DBody body : bodies) {
                OdeHelper.spaceCollide2(body.getFirstGeom(), space, this, checkSpawnContact);
                if (spawnBlocked) {
                    return false;
                }
            }
            return true;
        }

        private boolean tryPose(RangerRagdollPose pose) {
            // 关节零位仍为绑定姿势。父子两侧分别旋转到同一锚点，避免求解器在首步修正段长。
            Quaternionf[] rotations = new Quaternionf[bodies.length];
            rotations[skeleton.root()] = facing;
            for (Joint joint : skeleton.joints()) {
                int parent = skeleton.index(joint.parent());
                int child = skeleton.index(joint.child());
                Bone parentBone = skeleton.bone(parent);
                Bone childBone = skeleton.bone(child);
                Quaternionf base = rotations[parent];
                Quaternionf rotation =
                        new Quaternionf(base).rotateX(pose.pitch(joint.child())).normalize();
                rotations[child] = rotation;
                Vector3f offset = new Vector3f(
                                joint.x() - parentBone.x(), joint.y() - parentBone.y(), joint.z() - parentBone.z())
                        .rotate(base)
                        .add(new Vector3f(
                                        childBone.x() - joint.x(), childBone.y() - joint.y(), childBone.z() - joint.z())
                                .rotate(rotation));
                Vec3 center = vector(bodies[parent].getPosition()).add(offset.x, offset.y, offset.z);
                DBody body = bodies[child];
                body.setQuaternion(new DQuaternion(rotation.w, rotation.x, rotation.y, rotation.z));
                body.setPosition(center.x, center.y, center.z);
            }
            if (clearPlacement() && clearSelfContacts()) return true;
            // 原位置已通过绑定姿势的放置检查。
            for (DBody body : bodies) {
                body.setQuaternion(new DQuaternion(facing.w, facing.x, facing.y, facing.z));
            }
            positionAtBind();
            spawnBlocked = false;
            return false;
        }

        private boolean clearSelfContacts() {
            for (int i = 0; i < bodies.length; i++) {
                for (int j = 0; j < i; j++) {
                    if (OdeHelper.areConnectedExcluding(bodies[i], bodies[j], DContactJoint.class)) continue;
                    int count = OdeHelper.collide(
                            bodies[i].getFirstGeom(), bodies[j].getFirstGeom(), CONTACT_LIMIT, buffer.getGeomBuffer());
                    for (int k = 0; k < count; k++) {
                        if (buffer.get(k).geom.depth > CONTACT_LAYER) return false;
                    }
                }
            }
            return true;
        }

        private void createShape(Bone bone, DBody body) {
            DMass mass = OdeHelper.createMass();
            if (bone.shape() instanceof RagdollSkeleton.Box box) {
                mass.setBoxTotal(box.mass(), box.width(), box.height(), box.depth());
                DGeom collider = OdeHelper.createBox(space, box.width(), box.height(), box.depth());
                body.setMass(mass);
                collider.setBody(body);
                collider.setData(this);
                return;
            }
            RagdollSkeleton.Capsule capsule = (RagdollSkeleton.Capsule) bone.shape();
            double radius = capsule.radius();
            double length = capsule.length();
            double roll = capsule.roll();
            int capsuleAxis = skeleton == RagdollSkeleton.GHAST_ELITE ? 3 : 2;
            mass.setCapsuleTotal(capsule.mass(), capsuleAxis, radius, length);
            // 胶囊在 ODE 中沿局部 Z 轴。碰撞几何按 offset 转到肢体方向；
            // 大恶魂的触手把 capsule 转到 X 轴，惯量张量必须用同一个旋转，否则长短轴惯量与形状错开 90 度。
            // 人形骨架沿用旧实现的惯量取向：其半径与限位是按该取向整定的，改了会破坏既有的休眠行为。
            Quaternionf offset = new Quaternionf().rotationZ((float) roll).rotateX(-Mth.HALF_PI);
            DMatrix3 massRotation = new DMatrix3();
            if (skeleton == RagdollSkeleton.GHAST_ELITE) {
                DRotation.dRfromQ(massRotation, new DQuaternion(offset.w, offset.x, offset.y, offset.z));
            } else {
                DRotation.dRFromAxisAndAngle(massRotation, 0, 0, 1, roll);
            }
            mass.rotate(massRotation);
            body.setMass(mass);
            DGeom collider = OdeHelper.createCapsule(space, radius, length);
            collider.setBody(body);
            collider.setOffsetQuaternion(new DQuaternion(offset.w, offset.x, offset.y, offset.z));
            collider.setData(this);
        }

        private Vec3 transform(float x, float y, float z) {
            Vector3f local = new Vector3f(x, y, z).rotate(facing);
            return origin.add(local.x, local.y, local.z);
        }

        // 肩肘以等大反向力矩耗散相对转动，避免对整具尸体的共同旋转施加阻力。
        private void dampLimbs() {
            for (Joint joint : skeleton.joints()) {
                if (!skeleton.isLimb(skeleton.index(joint.child()))) continue;
                DBody parent = bodies[skeleton.index(joint.parent())];
                DBody child = bodies[skeleton.index(joint.child())];
                if (!parent.isEnabled() || !child.isEnabled()) continue;
                DVector3C a = parent.getAngularVel();
                DVector3C b = child.getAngularVel();
                double x = b.get0() - a.get0();
                double y = b.get1() - a.get1();
                double z = b.get2() - a.get2();
                // 相对角速度超过每秒 1 弧度时限制力矩，保留快速碰撞产生的摆动。
                double k = 0.05 / Math.max(1.0, Math.sqrt(x * x + y * y + z * z));
                parent.addTorque(k * x, k * y, k * z);
                child.addTorque(-k * x, -k * y, -k * z);
            }
        }

        private void join(Joint binding) {
            DBody first = bodies[skeleton.index(binding.parent())];
            DBody second = bodies[skeleton.index(binding.child())];
            Vec3 center = transform(binding.x(), binding.y(), binding.z());
            Vector3f axis =
                    new Vector3f(binding.axes().firstX, binding.axes().firstY, binding.axes().firstZ).rotate(facing);
            if (binding.kind() == JointKind.HINGE) {
                DHingeJoint joint = OdeHelper.createHingeJoint(world, bones);
                joint.attach(first, second);
                joint.setAnchor(center.x, center.y, center.z);
                joint.setAxis(axis.x, axis.y, axis.z);
                joint.setParamLoStop(binding.limit1());
                joint.setParamHiStop(binding.limit2());
                if (skeleton == RagdollSkeleton.GHAST_ELITE) {
                    joint.setParam(org.ode4j.ode.DJoint.PARAM_N.dParamStopERP1, 0.15);
                    joint.setParam(org.ode4j.ode.DJoint.PARAM_N.dParamStopCFM1, 0.004);
                    joint.setParam(org.ode4j.ode.DJoint.PARAM_N.dParamFMax1, 2000);
                }
            } else {
                DUniversalJoint joint = OdeHelper.createUniversalJoint(world, bones);
                joint.attach(first, second);
                joint.setAnchor(center.x, center.y, center.z);
                joint.setAxis1(axis.x, axis.y, axis.z);
                Vector3f secondAxis = new Vector3f(
                                binding.axes().secondX, binding.axes().secondY, binding.axes().secondZ)
                        .rotate(facing);
                joint.setAxis2(secondAxis.x, secondAxis.y, secondAxis.z);
                joint.setParam(dParamLoStop1, -binding.limit1());
                joint.setParam(dParamHiStop1, binding.limit1());
                joint.setParam(dParamLoStop2, -binding.limit2());
                joint.setParam(dParamHiStop2, binding.limit2());
                if (skeleton == RagdollSkeleton.GHAST_ELITE) {
                    joint.setParam(org.ode4j.ode.DJoint.PARAM_N.dParamStopERP1, 0.15);
                    joint.setParam(org.ode4j.ode.DJoint.PARAM_N.dParamStopCFM1, 0.004);
                    joint.setParam(org.ode4j.ode.DJoint.PARAM_N.dParamFMax1, 2000);
                }
            }
        }

        int indexOf(DBody body) {
            for (int i = 0; i < bodies.length; i++) {
                if (bodies[i] == body) return i;
            }
            return -1;
        }

        /**
         * 整具协同休眠：全部段同时低于静止阈值并持续 {@value #GROUP_SLEEP_STEPS} 个子步后一次性禁用整具。
         *
         * <p>判据与逐体自动休眠同源：线速度 {@code REST_LINEAR} 0.05 米每秒、角速度 {@code REST_ANGULAR}
         * 0.15 弧度每秒，持续时长与 {@code world.setAutoDisableSteps(10)} 一致。
         * 不做按时间强制冻结：任一子步有段超出阈值即清零重新计时。
         * 启用发生在既有唤醒路径上（支撑移除、玩家或生物推挤、尸体互撞），与逐体自动休眠相同。
         */
        private void updateGroupSleep() {
            if (!skeleton.groupSleep()) return;
            if (isSleeping()) {
                asleep = true;
                return;
            }
            if (asleep) {
                // 刚被唤醒：重新计时，避免沿用休眠前的计数立刻再睡回去。
                asleep = false;
                quietSteps = 0;
            }
            for (DBody body : bodies) {
                if (body.getLinearVel().lengthSquared() >= REST_LINEAR * REST_LINEAR
                        || body.getAngularVel().lengthSquared() >= REST_ANGULAR * REST_ANGULAR) {
                    quietSteps = 0;
                    return;
                }
            }
            if (++quietSteps < GROUP_SLEEP_STEPS) return;
            quietSteps = 0;
            asleep = true;
            for (DBody body : bodies) body.disable();
        }

        boolean isSleeping() {
            for (DBody body : bodies) {
                if (body.isEnabled()) {
                    return false;
                }
            }
            return true;
        }

        DAABB bounds() {
            DAABB box = new DAABB();
            box.set(bodies[0].getFirstGeom().getAABB());
            for (int i = 1; i < bodies.length; i++) {
                box.expand(bodies[i].getFirstGeom().getAABB());
            }
            return box;
        }

        boolean expired() {
            int seconds = lifetimeSeconds;
            long lifetime = seconds == NO_EXPIRY_SECONDS ? -1L : seconds * 20L;
            return entity.isRemoved()
                    || (lifetime >= 0 && level.getGameTime() - created >= lifetime)
                    || !level.isPositionEntityTicking(entity.blockPosition());
        }

        void updateCollisionShapes() {
            List<Vec3> centers = new ArrayList<>(bodies.length);
            List<Quaternionf> rotations = new ArrayList<>(bodies.length);
            for (DBody body : bodies) {
                centers.add(vector(body.getPosition()));
                DQuaternionC q = body.getQuaternion();
                rotations.add(new Quaternionf((float) q.get1(), (float) q.get2(), (float) q.get3(), (float) q.get0())
                        .normalize());
            }
            entity.setLiveCollisionShapes(RagdollCorpseEntity.buildCollisionShapes(skeleton, centers, rotations));
        }

        void publish() {
            Vec3 root = vector(bodies[0].getPosition());
            double reach = Math.max(3, skeleton.reach() * 1.5);
            for (DBody body : bodies) {
                if (!(vector(body.getPosition()).distanceToSqr(root) <= reach * reach)) {
                    entity.discard();
                    return;
                }
            }
            if (root.y < level.getMinBuildHeight() - 8
                    || root.y > level.getMaxBuildHeight() + 64
                    || loadedBlocks.chunk(BlockPos.containing(root)) == null) {
                entity.discard();
                return;
            }
            // 每刻检查休眠边沿，以免漏掉两次常规采样之间的短暂唤醒。
            boolean sleeping = isSleeping();
            if (sleeping && sleepPosePublished) return;
            sleepPosePublished = sleeping;
            if (!sleeping
                    && anchor != null
                    && (level.getGameTime() - created) % RagdollCorpseEntity.SNAPSHOT_INTERVAL != 0) {
                return;
            }
            List<Part> parts = new ArrayList<>(bodies.length);
            for (DBody body : bodies) {
                Vec3 offset = vector(body.getPosition()).subtract(root);
                DQuaternionC q = body.getQuaternion();
                parts.add(new Part(
                        (float) offset.x,
                        (float) offset.y,
                        (float) offset.z,
                        new Quaternionf((float) q.get1(), (float) q.get2(), (float) q.get3(), (float) q.get0())
                                .normalize()));
            }
            Frame frame = new Frame(skeleton, root, List.copyOf(parts), sourceId, appearance, false);
            if (sleeping) {
                anchor = frame;
                quietSamples = QUIET_SAMPLES;
            } else if (anchor == null || moved(anchor, frame)) {
                anchor = frame;
                quietSamples = 0;
            } else {
                quietSamples++;
            }
            if (quietSamples == QUIET_SAMPLES) {
                frame = new Frame(
                        frame.skeleton(), frame.root(), frame.parts(), frame.source(), frame.appearance(), true);
            }
            if (quietSamples <= QUIET_SAMPLES) {
                entity.setPos(root);
                entity.publish(frame);
            }
        }

        private boolean moved(Frame a, Frame b) {
            if (a.root().distanceToSqr(b.root()) > 0.03 * 0.03) {
                return true;
            }
            for (int i = 0; i < bodies.length; i++) {
                Part p = a.parts().get(i);
                Part q = b.parts().get(i);
                if (Mth.lengthSquared(p.x() - q.x(), p.y() - q.y(), p.z() - q.z()) > 0.03 * 0.03
                        || Math.abs(dot(p.rotation(), q.rotation())) < 0.998F) {
                    return true;
                }
            }
            return false;
        }

        void destroy() {
            entity.discard();
            destroyPhysics();
        }

        void destroyPhysics() {
            bones.destroy();
            for (DBody body : bodies) {
                body.getFirstGeom().destroy();
                body.destroy();
            }
        }
    }

    private record Terrain(VoxelShape shape, List<DGeom> boxes) {}

    /** 方块及其邻居的形状查询都只读取已加载的区块。 */
    private record LoadedBlocks(ServerLevel level) implements BlockGetter {
        private LevelChunk chunk(BlockPos pos) {
            return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            LevelChunk chunk = chunk(pos);
            return chunk == null ? null : chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            LevelChunk chunk = chunk(pos);
            return chunk == null ? Blocks.AIR.defaultBlockState() : chunk.getBlockState(pos);
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight() {
            return level.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return level.getMinBuildHeight();
        }
    }
}
