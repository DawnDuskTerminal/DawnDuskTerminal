package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend.Kind;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Decision;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.Bone;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.Joint;
import com.dawnduskterminal.modules.creature.network.DeathMotionPayload;
import com.dawnduskterminal.modules.creature.network.RagdollPushPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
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
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntFunction;

/** 每个服务端维度维护一个独立的刚体世界。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class RagdollPhysicsWorld {
    private static final int LIMIT = 8;
    private static final RagdollSkeleton.TerrainWindow CARRIER_LIMB = new RagdollSkeleton.TerrainWindow(4, 4, 4);
    private static final int SUBSTEPS = 3;
    private static final double MAX_PUSH_SPEED = 5.0;
    private static final double PUSH_SPEED = MAX_PUSH_SPEED;
    /** 拖动速度预算与左键推动、接触推挤分开，单位为格每秒。 */
    private static final double DRAG_SPEED = 6.0;
    /** 拖拽弹簧的角频率，单位为弧度每秒。 */
    private static final double DRAG_FREQUENCY = 20.0;
    /** 拖拽阻尼比，取 1 为临界阻尼。 */
    private static final double DRAG_DAMPING_RATIO = 1.0;
    /** 外层每刻推进三次物理子步，每个子步持续六十分之一秒。 */
    private static final double SUBSTEP_SECONDS = 1.0 / 60.0;
    /** 拖拽期间被拖遗体的接触摩擦系数，松手后恢复为该默认值。 */
    private static final double DRAG_FRICTION = 0.15;
    /** 与 Frostfleee 刚体默认摩擦系数一致。 */
    private static final double DEFAULT_FRICTION = 0.8;

    private static final int PUSH_COOLDOWN_TICKS = 5;
    private static final int DRAG_HEARTBEAT_TIMEOUT = 5;
    private static final double PLAYER_CONTACT_MARGIN = 0.08;
    private static final double REST_LINEAR = 0.05;

    /** 默认寿命 25 秒，与 {@link RagdollCorpseEntity#LIFE_TICKS} 一致。 */
    public static final int DEFAULT_LIFETIME_SECONDS = 25;

    public static final int MIN_LIFETIME_SECONDS = 1;
    /** 秒数上限取 int 最大值，换算刻数时使用 long，避免溢出。 */
    public static final int MAX_LIFETIME_SECONDS = Integer.MAX_VALUE;

    public static final int NO_EXPIRY_SECONDS = -1;
    private static volatile int lifetimeSeconds = DEFAULT_LIFETIME_SECONDS;

    private static final Map<ServerLevel, RagdollPhysicsWorld> WORLDS = new IdentityHashMap<>();

    private static List<RagdollPhysicsWorld> allScenes() {
        return new ArrayList<>(WORLDS.values());
    }

    private static List<RagdollPhysicsWorld> scenesOf(Level level) {
        RagdollPhysicsWorld scene = level instanceof ServerLevel serverLevel ? WORLDS.get(serverLevel) : null;
        return scene == null ? List.of() : List.of(scene);
    }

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
            throw new IllegalArgumentException("寿命秒数须为 -1 或 1.." + MAX_LIFETIME_SECONDS);
        }
        lifetimeSeconds = seconds;
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        lifetimeSeconds = DEFAULT_LIFETIME_SECONDS;
        var settings = RagdollSettings.get(event.getServer());
        if (settings.mode() != Mode.OFF) DawnDuskTerminal.LOGGER.info("{}", settings.status(event.getServer()));
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        lifetimeSeconds = DEFAULT_LIFETIME_SECONDS;
        for (var scene : allScenes()) {
            if (scene.level.getServer() == event.getServer()) scene.close();
        }
    }

    static void requireCompatible(MinecraftServer server, RagdollBackend backend, Mode mode) {
        for (var scene : allScenes()) {
            if (scene.level.getServer() == server
                    && scene.backend == backend
                    && mode != Mode.SERVER
                    && (!scene.corpses.isEmpty() || !scene.pending.isEmpty())) {
                throw new IllegalStateException("存在活动或待结算的服务端遗体，需要互碰撞与支持");
            }
        }
    }

    private static RagdollPhysicsWorld sceneFor(ServerLevel level, Decision decision, RagdollSkeleton skeleton) {
        if (decision.route() != Mode.SERVER || skeleton == null) {
            DawnDuskTerminal.LOGGER.warn("世界 {} 拒绝不支持的尸体请求：{}。", level.dimension(), decision);
            return null;
        }
        RagdollPhysicsWorld existing = WORLDS.get(level);
        if (existing != null) return existing;
        try {
            var scene = new RagdollPhysicsWorld(level, decision.backend());
            WORLDS.put(level, scene);
            return scene;
        } catch (LinkageError | RuntimeException failure) {
            DawnDuskTerminal.LOGGER.error("{} 世界 {} 初始化失败。", decision, level.dimension(), failure);
            return null;
        }
    }

    public static boolean supported(Mob mob) {
        Kind kind = Kind.of(mob);
        return kind != null && kind.withinTerrainBudget(mob);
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
        if (!(event.getEntity() instanceof Mob source) || !(source.level() instanceof ServerLevel level)) return;
        var kind = Kind.of(source);
        if (kind == null) return;
        // 在任一引擎领取死亡事件前执行同一预算检查，不向客户端发送无法模拟的请求。
        if (!kind.withinTerrainBudget(source)) {
            if (RagdollSettings.get(level.getServer()).mode() != Mode.OFF) {
                DawnDuskTerminal.LOGGER.warn(
                        "世界 {} 的恶魂史莱姆尺寸 {} 超出地形扫描预算，保留原版死亡。", level.dimension(), kind.appearance(source));
            }
            return;
        }
        // 同一次死亡仅进入一个队列。后续切换模式或尸体数量达到上限均不重新选择路径。
        Decision decision = DeathMotionPayload.Pending.capture(source, event, kind);
        if (decision == null) return;
        for (var scene : scenesOf(level)) scene.pending.remove(source);
        if (decision.route() != Mode.SERVER) return;
        RagdollSkeleton skeleton = kind.serverSkeleton();
        RagdollPhysicsWorld scene = sceneFor(level, decision, skeleton);
        if (scene != null && scene.pending.size() < LIMIT - scene.corpses.size()) {
            float turn = Mth.wrapDegrees(source.yBodyRot - source.yBodyRotO);
            float yawRate = source.tickCount > 0 ? RangerRagdollPose.angularRate(-turn * Mth.DEG_TO_RAD) : 0;
            RangerRagdollPose pose = RangerRagdollPose.captureHumanoid(source, skeleton);
            int appearance = kind.appearance(source);
            ItemStack mainHand = source.getMainHandItem().copy();
            ItemStack offhand = source.getOffhandItem().copy();
            List<ItemStack> armor = skeleton == RagdollSkeleton.LIVING_ARMOR
                    ? List.of(
                            source.getItemBySlot(EquipmentSlot.HEAD).copy(),
                            source.getItemBySlot(EquipmentSlot.CHEST).copy(),
                            source.getItemBySlot(EquipmentSlot.LEGS).copy(),
                            source.getItemBySlot(EquipmentSlot.FEET).copy())
                    : List.of();
            scene.pending.put(
                    source, new Death(event, decision, skeleton, pose, yawRate, appearance, mainHand, offhand, armor));
        }
    }

    /** 按实体类型查找对应的布娃娃骨架；不受支持的类型返回 {@code null}。 */
    public static RagdollSkeleton skeletonOfType(EntityType<?> type) {
        Kind kind = Kind.forType(type);
        if (kind == null || kind.standardZombie()) return null;
        return kind.serverSkeleton();
    }

    public static EntityType<? extends RagdollCorpseEntity> corpseType(RagdollSkeleton skeleton) {
        for (Kind kind : Kind.values()) {
            if (kind.serverSkeleton().id().equals(skeleton.id())) return kind.corpseType();
        }
        throw new IllegalArgumentException("未注册的尸体骨架：" + skeleton.id());
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % 20 == 0) {
            RagdollArchive.get(level.getServer()).restore(level);
        }
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (RagdollPhysicsWorld scene : scenesOf(level)) {
            try {
                scene.tick();
                scene.closeIfIdle();
            } catch (LinkageError | RuntimeException failure) {
                scene.fail(failure);
            }
        }
    }

    /** 直接按指定体型投放一具尸体；不经过生物死亡事件，也不受每维度 8 具的普通上限约束。 */
    public static SpawnOutcome spawnDirect(
            ServerLevel level,
            Decision decision,
            RagdollSkeleton skeleton,
            Vec3 origin,
            float bodyRot,
            List<ItemStack> armor) {
        if (skeleton == null || !skeleton.withinTerrainBudget(skeleton.directAppearance())) {
            return SpawnOutcome.CREATE_FAILED;
        }
        RagdollPhysicsWorld scene = sceneFor(level, decision, skeleton);
        if (scene == null) return SpawnOutcome.CREATE_FAILED;
        try {
            SpawnOutcome outcome = scene.addDirect(skeleton, origin, bodyRot, armor);
            scene.closeIfIdle();
            return outcome;
        } catch (LinkageError | RuntimeException failure) {
            scene.fail(failure);
            return SpawnOutcome.CREATE_FAILED;
        }
    }

    /** 拖动只接受服务端玩家的视线和已存在的物理段，不接受坐标、姿态或其他玩家的标识。 */
    public static boolean drag(ServerPlayer player, RagdollCorpseEntity entity, String segment) {
        Doll doll = findDoll(entity);
        if (doll == null || doll.expired() || entity.currentPose() == null) return false;
        for (int part = 0; part < doll.skeleton.size(); part++) {
            if (!doll.skeleton.segment(part).name().equals(segment)) continue;
            Grip grip = new Grip(doll, part);
            if (grip.target(player) == null) return false;
            RagdollPhysicsWorld scene = doll.world();
            scene.grips.put(player, grip);
            scene.gripHeard.put(player, scene.level.getGameTime());
            scene.syncDragFriction();
            return true;
        }
        return false;
    }

    public static boolean release(ServerPlayer player) {
        boolean released = false;
        for (RagdollPhysicsWorld scene : allScenes()) {
            scene.gripHeard.remove(player);
            if (scene.grips.remove(player) != null) {
                released = true;
                scene.syncDragFriction();
            }
        }
        return released;
    }

    /**
     * 按玩家视线选取最近的遗体分段。
     *
     * <p>分段质心距眼睛不超过 5 格，到视线垂距不超过 1.0 格，命中多个时取与视线夹角最小者；无命中返回 -1。
     */
    public static int segmentAt(ServerPlayer player, RagdollCorpseEntity entity) {
        Doll doll = findDoll(entity);
        if (doll == null || doll.expired() || entity.currentPose() == null || !usableViewer(player, doll)) return -1;
        return selectSegment(player.getEyePosition(), player.getLookAngle(), doll.skeleton.size(), doll.rig::position);
    }

    /**
     * 分段质心距眼睛不超过 5 格、到视线垂距不超过 1.0 格，命中多个时取与视线夹角最小者；无命中返回 -1。
     * 服务端与客户端的高亮选段共用本方法，仅分段位置来源不同。
     */
    public static int selectSegment(Vec3 eye, Vec3 look, int count, IntFunction<Vec3> center) {
        if (!finite(eye) || !finite(look) || Math.abs(look.lengthSqr() - 1) > 0.001) return -1;
        int best = -1;
        double bestCos = -2;
        for (int part = 0; part < count; part++) {
            Vec3 point = center.apply(part);
            if (!aimed(eye, look, point)) continue;
            Vec3 offset = point.subtract(eye);
            double distance = offset.length();
            double cosine = distance < 1e-9 ? 1.0 : offset.dot(look) / distance;
            if (cosine > bestCos) {
                bestCos = cosine;
                best = part;
            }
        }
        return best;
    }

    /** 单个分段是否落在准星规则内：质心距眼睛不超过 5 格、在视线前方且到视线垂距不超过 1.0 格。 */
    private static boolean aimed(Vec3 eye, Vec3 look, Vec3 center) {
        if (!finite(eye) || !finite(look) || !finite(center) || Math.abs(look.lengthSqr() - 1) > 0.001) return false;
        Vec3 offset = center.subtract(eye);
        double distance = offset.length();
        if (distance > 5.0) return false;
        double along = offset.dot(look);
        if (along <= 0) return false;
        return offset.subtract(look.scale(along)).length() <= 1.0;
    }

    /** 松手通知只作用于发送者在当前维度抓住的指定遗体和分段。 */
    public static void releaseGrip(ServerPlayer player, int entityId, int part) {
        RagdollPhysicsWorld scene = WORLDS.get(player.serverLevel());
        if (scene == null) return;
        Grip grip = scene.grips.get(player);
        if (grip != null && grip.doll.entity.getId() == entityId && grip.part == part) {
            scene.removeGrip(player);
        }
    }

    /**
     * 客户端按住右键时每刻一次的心跳：无抓取时按载荷给出的段索引开始抓取，已抓取时只续期。
     *
     * <p>首次抓取校验索引与准星规则；同一具遗体的抓取段一经确定不再变化。
     * 连续 5 刻收不到心跳即自动松开；原有同维度、存活、旁观、断线、视线数值与距离校验保持不变。
     */
    public static boolean dragHeartbeat(ServerPlayer player, int entityId, int part) {
        if (player == null || !(player.level() instanceof ServerLevel level)) return false;
        long now = level.getGameTime();
        RagdollPhysicsWorld holder = null;
        Grip existing = null;
        for (RagdollPhysicsWorld scene : scenesOf(level)) {
            Grip grip = scene.grips.get(player);
            if (grip != null) {
                holder = scene;
                existing = grip;
                break;
            }
        }
        if (existing != null) {
            if (existing.doll.entity.getId() == entityId
                    && !existing.doll.expired()
                    && player.getMainHandItem().isEmpty()) {
                if (existing.target(player) == null) {
                    holder.removeGrip(player);
                    return false;
                }
                if (existing.part != part) return false;
                holder.gripHeard.put(player, now);
                return true;
            }
            holder.removeGrip(player);
        }
        Entity target = level.getEntity(entityId);
        if (!(target instanceof RagdollCorpseEntity corpse)
                || corpse.isRemoved()
                || corpse.currentPose() == null
                || !player.getMainHandItem().isEmpty()) {
            return false;
        }
        Doll doll = findDoll(corpse);
        if (doll == null || part < 0 || part >= doll.skeleton.size()) return false;
        if (!aimed(player.getEyePosition(), player.getLookAngle(), doll.rig.position(part))) return false;
        Grip grip = new Grip(doll, part);
        if (grip.target(player) == null) return false;
        RagdollPhysicsWorld scene = doll.world();
        scene.grips.put(player, grip);
        scene.gripHeard.put(player, now);
        scene.syncDragFriction();
        return true;
    }

    /** 左键遗体：沿玩家视线对命中分段施加受限冲量，同一具遗体冷却 5 刻。 */
    public static boolean push(ServerPlayer player, RagdollCorpseEntity entity) {
        Doll doll = findDoll(entity);
        if (doll == null || doll.expired() || entity.currentPose() == null) return false;
        int part = segmentAt(player, entity);
        if (part < 0) return false;
        long now = player.serverLevel().getGameTime();
        if (now - doll.lastPushTick < PUSH_COOLDOWN_TICKS) return false;
        doll.rig.pull(part, player.getLookAngle().scale(PUSH_SPEED), PUSH_SPEED);
        doll.lastPushTick = now;
        return true;
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(event.getTarget() instanceof RagdollCorpseEntity corpse)) return;
        // 取消原版攻击，避免伤害、掉落、耐久与饥饿变化，只施加沿视线的受限推动。
        event.setCanceled(true);
        push(player, corpse);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) release(player);
    }

    @SubscribeEvent
    public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            for (var scene : allScenes()) scene.removeGrip(player);
        }
    }

    private static boolean usableViewer(ServerPlayer player, Doll doll) {
        return player.level() == doll.entity.level()
                && player.isAlive()
                && !player.isSpectator()
                && !player.hasDisconnected()
                && player.server.getPlayerList().getPlayer(player.getUUID()) == player
                && Float.isFinite(player.getXRot())
                && Float.isFinite(player.getYRot());
    }

    private record Grip(Doll doll, int part) {
        Vec3 target(ServerPlayer player) {
            if (!usableViewer(player, doll)) return null;
            return dragPoint(player.getEyePosition(), player.getLookAngle(), doll.rig.position(part));
        }
    }

    /** 玩家眼睛距所选分段的质心不超过 12 格时，双端均可维持拖拽。 */
    public static boolean inDragRange(Vec3 eye, Vec3 center) {
        return finite(eye) && finite(center) && eye.distanceToSqr(center) <= 144;
    }

    /** 目标点取视线前 2.5 格。 */
    static Vec3 dragPoint(Vec3 eye, Vec3 look, Vec3 center) {
        if (!inDragRange(eye, center) || !finite(look) || Math.abs(look.lengthSqr() - 1) > 0.001) return null;
        return eye.add(look.scale(2.5));
    }

    private void dragSegments() {
        if (grips.isEmpty()) return;
        // 同段的所有拖动者共享一个速度预算。先采样全部目标，再施加冲量，避免玩家顺序改变阻尼。
        Map<Grip, List<Vec3>> targets = new LinkedHashMap<>();
        grips.entrySet().removeIf(entry -> {
            Grip grip = entry.getValue();
            Vec3 target = grip.target(entry.getKey());
            if (target == null) {
                gripHeard.remove(entry.getKey());
                return true;
            }
            targets.computeIfAbsent(grip, ignored -> new ArrayList<>()).add(target);
            return false;
        });
        syncDragFriction();
        targets.forEach((grip, points) -> {
            var rig = grip.doll.rig;
            Vec3 center = rig.position(grip.part);
            double mass = grip.doll.skeleton.bone(grip.part).shape().mass();
            Vec3 delta = dragVelocityDelta(center, rig.velocity(grip.part), points, mass);
            rig.addVelocity(grip.part, delta, Vec3.ZERO);
        });
    }

    /**
     * 计算一个物理子步内拖拽弹簧施加的速度增量。
     *
     * <p>同段多人的目标偏移按人数平均后，按临界阻尼弹簧公式
     * {@code F = m·ω²·(target − center) − 2·ζ·ω·m·v} 求合力，再按 {@code (F/m)·dt} 折算为速度增量。
     * 位置项限幅到 {@code 2·ζ·DRAG_SPEED/ω}，使弹簧的最大跟随速度不超过 {@link #DRAG_SPEED}。
     */
    static Vec3 dragVelocityDelta(Vec3 center, Vec3 velocity, List<Vec3> targets, double mass) {
        if (targets.isEmpty()) return Vec3.ZERO;
        Vec3 offset = Vec3.ZERO;
        for (Vec3 target : targets) offset = offset.add(target.subtract(center));
        offset = offset.scale(1.0 / targets.size());
        double limit = 2.0 * DRAG_DAMPING_RATIO * DRAG_SPEED / DRAG_FREQUENCY;
        if (offset.length() > limit) offset = offset.normalize().scale(limit);
        Vec3 force = offset.scale(mass * DRAG_FREQUENCY * DRAG_FREQUENCY)
                .subtract(velocity.scale(2.0 * DRAG_DAMPING_RATIO * DRAG_FREQUENCY * mass));
        return force.scale(SUBSTEP_SECONDS / mass);
    }

    /** 被拖遗体降至 {@link #DRAG_FRICTION}，其余遗体恢复 {@link #DEFAULT_FRICTION}，只在该集合变化时写入求解器。 */
    private void syncDragFriction() {
        Set<Doll> dragged = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Grip grip : grips.values()) dragged.add(grip.doll);
        for (Doll doll : corpses) {
            boolean active = dragged.contains(doll);
            if (doll.dragFriction == active) continue;
            doll.dragFriction = active;
            doll.rig.setFriction(active ? DRAG_FRICTION : DEFAULT_FRICTION);
        }
    }

    public static void setPersistent(RagdollCorpseEntity entity, boolean enabled) {
        Doll doll = findDoll(entity);
        if (doll == null || entity.currentPose() == null) {
            throw new IllegalStateException("目标必须是活动的服务端遗体");
        }
        if (enabled && doll.archive == null) {
            var archive = RagdollArchive.get(entity.getServer());
            archive.select(entity);
            doll.archive = archive;
        } else if (!enabled && doll.archive != null) {
            doll.archive.forget(doll.sourceId);
            doll.archive = null;
        }
    }

    public static int savedCount(MinecraftServer server) {
        return RagdollArchive.get(server).size();
    }

    public static int clearAll(MinecraftServer server) {
        RagdollArchive.get(server).clear();
        return clearAll();
    }

    /** 发布与归档共用根坐标边界。高度按实际坐标判定，不向下取整。 */
    static boolean validRoot(LevelHeightAccessor level, Vec3 root) {
        return root.x >= -Level.MAX_LEVEL_SIZE
                && root.x < Level.MAX_LEVEL_SIZE
                && root.z >= -Level.MAX_LEVEL_SIZE
                && root.z < Level.MAX_LEVEL_SIZE
                && root.y >= level.getMinBuildHeight() - 8
                && root.y <= level.getMaxBuildHeight() + 64;
    }

    static void restore(
            ServerLevel level,
            Decision decision,
            RagdollSkeleton base,
            UUID id,
            Frame frame,
            List<ItemStack> items,
            RagdollArchive archive) {
        var scene = sceneFor(level, decision, base);
        if (scene == null) return;
        try {
            for (RagdollPhysicsWorld existing : scenesOf(level)) {
                if (existing.corpses.stream().anyMatch(doll -> doll.sourceId.equals(frame.source()))
                        || existing.pending.keySet().stream()
                                .anyMatch(mob -> mob.getUUID().equals(frame.source()))) {
                    return;
                }
            }
            var entity = corpseType(base).create(level);
            if (entity == null) return;
            entity.setUUID(id);
            entity.publishArmor(items.subList(0, 4));
            entity.publishHandItems(items.get(4), items.get(5));
            scene.collectTerrain(
                    frame.skeleton(),
                    index -> {
                        Part part = frame.parts().get(index);
                        return frame.root().add(part.x(), part.y(), part.z());
                    },
                    index -> Vec3.ZERO);
            Doll doll = scene.new Doll(entity, frame);
            try {
                for (int i = 0; i < frame.parts().size(); i++) {
                    Part part = frame.parts().get(i);
                    doll.rig.place(i, frame.root().add(part.x(), part.y(), part.z()), new Quaternionf(part.rotation()));
                }
                // 休眠帧有真实的接触深度。地形改变导致穿透超出静止门槛时，保留原记录并延后恢复。
                if (!doll.rig.canRestore()) return;
                doll.publish();
                if (entity.isRemoved() || !level.addFreshEntity(entity)) return;
                doll.archive = archive;
                scene.corpses.add(doll);
            } finally {
                if (doll.archive == null) doll.destroy();
            }
        } catch (RuntimeException | LinkageError failure) {
            scene.fail(failure);
        } finally {
            scene.closeIfIdle();
        }
    }

    /** 所有维度当前的实际尸体数量。 */
    public static int countAll() {
        int total = 0;
        for (RagdollPhysicsWorld scene : allScenes()) {
            total += scene.corpses.size();
        }
        return total;
    }

    public static int count(ServerLevel level) {
        int total = 0;
        for (RagdollPhysicsWorld scene : scenesOf(level)) total += scene.corpses.size();
        return total;
    }

    /** 清除所有维度的尸体、待结算死亡与缓存的刚体资源。 */
    public static int clearAll() {
        int removed = 0;
        for (RagdollPhysicsWorld scene : allScenes()) {
            removed += scene.corpses.size();
            scene.close();
        }
        return removed;
    }

    /** 只有全部分段均不活动，尸体才算物理休眠。 */
    public static boolean isSleeping(RagdollCorpseEntity entity) {
        Doll doll = findDoll(entity);
        return doll != null && doll.isSleeping();
    }

    /** 返回碰撞几何的实际边界，而非用于追踪实体的包围盒。 */
    public static AABB physicsBounds(RagdollCorpseEntity entity) {
        Doll doll = findDoll(entity);
        if (doll == null) {
            throw new IllegalArgumentException("实体不在布娃娃物理世界内");
        }
        return doll.rig.bounds();
    }

    /** 判断遗体是否绑定到指定引擎，便于测试与工具核对实际后端。 */
    public static RagdollBackend boundEngine(RagdollCorpseEntity entity) {
        Doll doll = ownedDoll(entity);
        return doll == null ? null : doll.world().backend;
    }

    /** 读取指定遗体当前生效的接触摩擦系数，供回归测试核对拖拽期与松手后的取值。 */
    static double frictionOf(RagdollCorpseEntity entity) {
        Doll doll = ownedDoll(entity);
        if (doll == null) return Double.NaN;
        return doll.dragFriction ? DRAG_FRICTION : DEFAULT_FRICTION;
    }

    public static boolean hasWorld(ServerLevel level) {
        return WORLDS.containsKey(level);
    }

    private static Doll findDoll(RagdollCorpseEntity entity) {
        return entity.isRemoved() ? null : ownedDoll(entity);
    }

    private static Doll ownedDoll(RagdollCorpseEntity entity) {
        for (RagdollPhysicsWorld scene : scenesOf(entity.level())) {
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
        for (RagdollPhysicsWorld scene : scenesOf(actor.level())) {
            scene.origins.remove(actor);
            scene.planned.remove(actor);
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            for (RagdollPhysicsWorld scene : scenesOf(level)) scene.close();
        }
    }

    private void fail(Throwable failure) {
        DawnDuskTerminal.LOGGER.error("{} 世界 {} 求解失败，停止发布并释放。", backend, level.dimension(), failure);
        close();
    }

    private void closeIfIdle() {
        if (corpses.isEmpty() && pending.isEmpty()) close();
    }

    private void close() {
        if (WORLDS.get(level) != this) return;
        WORLDS.remove(level);
        grips.clear();
        gripHeard.clear();
        try {
            pending.clear();
            for (Doll doll : corpses) {
                if (doll.dragFriction) {
                    doll.dragFriction = false;
                    doll.rig.setFriction(DEFAULT_FRICTION);
                }
                doll.entity.discard();
            }
            corpses.clear();
        } finally {
            try {
                solver.close();
                DawnDuskTerminal.LOGGER.info("{} 世界 {} 已释放。", backend, level.dimension());
            } catch (RuntimeException | LinkageError failure) {
                DawnDuskTerminal.LOGGER.error("{} 世界 {} 释放失败。", backend, level.dimension(), failure);
            }
        }
    }

    private final ServerLevel level;
    private final LoadedBlocks loadedBlocks;
    private final RagdollSolver solver;
    private final RagdollBackend backend;
    private final List<Doll> corpses = new ArrayList<>();
    private final Map<ServerPlayer, Grip> grips = new IdentityHashMap<>();
    private final Map<ServerPlayer, Long> gripHeard = new IdentityHashMap<>();
    private final Map<Entity, Vec3> origins = new IdentityHashMap<>();
    private final Map<LivingEntity, Vec3> mobPushes = new IdentityHashMap<>();
    private final Map<LivingEntity, RagdollSolver.Contact> standing = new IdentityHashMap<>();
    private final List<PlayerMove> moves = new ArrayList<>();
    private final Map<Entity, PlannedMove> planned = new IdentityHashMap<>();
    private final Map<UUID, PlayerInput> inputs = new HashMap<>();

    private record PlayerMove(int actorId, AABB box, Vec3 delta) {}

    private record PushedPart(RagdollSolver.Rig rig, int part) {}

    private record Push(RagdollSolver.Contact contact, double speed) {}

    private record PlannedMove(AABB box, Vec3 delta, long tick, boolean playerPacket) {}

    private record PlayerInput(float xxa, float zza, long tick) {}

    private record Death(
            LivingDeathEvent event,
            Decision decision,
            RagdollSkeleton skeleton,
            RangerRagdollPose pose,
            float yawRate,
            int appearance,
            ItemStack mainHand,
            ItemStack offhand,
            List<ItemStack> armor) {}

    private final Map<LivingEntity, Death> pending = new LinkedHashMap<>();
    private final Map<BlockPos, Terrain> terrain = new HashMap<>();
    private Set<BlockPos> nearby = new HashSet<>();

    private RagdollPhysicsWorld(ServerLevel level, RagdollBackend backend) {
        this.level = level;
        this.backend = backend;
        this.loadedBlocks = new LoadedBlocks(level);
        solver = backend.openServer(FMLPaths.GAMEDIR.get());
    }

    private void expireGrips(long now) {
        if (grips.isEmpty()) {
            gripHeard.clear();
            syncDragFriction();
            return;
        }
        grips.entrySet().removeIf(entry -> {
            Long heard = gripHeard.get(entry.getKey());
            if (heard != null && now - heard < DRAG_HEARTBEAT_TIMEOUT) return false;
            gripHeard.remove(entry.getKey());
            return true;
        });
        syncDragFriction();
    }

    private void removeGrip(ServerPlayer player) {
        grips.remove(player);
        gripHeard.remove(player);
        syncDragFriction();
    }

    private void tick() {
        expireGrips(level.getGameTime());
        Iterator<Doll> iterator = corpses.iterator();
        while (iterator.hasNext()) {
            Doll doll = iterator.next();
            if (doll.expired()) {
                iterator.remove();
                doll.destroy();
            }
        }
        Set<BlockPos> reuse = previous;
        previous = nearby;
        nearby = reuse;
        nearby.clear();
        pending.forEach((source, death) -> {
            if (source.level() == level && !death.event.isCanceled() && source.isDeadOrDying() && !source.isRemoved()) {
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
        collectLoads();
        collectMoves();
        // 初始帧在第一次步进前发布，后续活动帧也在刻首采样，保证相邻帧相差两刻。
        for (Doll doll : corpses) if (!doll.isSleeping()) doll.publish();
        int steps = grips.isEmpty() && corpses.stream().allMatch(Doll::isSleeping) && !touchesPlayer() ? 0 : SUBSTEPS;
        for (int i = 0; i < steps; i++) {
            if (!moves.isEmpty()) pushContacts(i, false);
            dragSegments();
            standing.forEach((actor, contact) -> {
                // 游侠约重 10 千克，其他活体按占地面积折算。恒力由求解器按子步积分。
                double mass = Mth.clamp(10 * actor.getBbWidth() * actor.getBbWidth() / 0.36, 1, 64);
                contact.rig().load(contact, mass * 9.81);
            });
            for (Doll doll : corpses) if (!doll.isSleeping()) doll.sleepPosePublished = false;
            solver.step();
            if (corpses.size() > 1) {
                for (Doll doll : corpses) {
                    if (!doll.entity.hadCorpseContact() && doll.rig.hasCorpseContact()) doll.entity.markCorpseContact();
                }
            }
        }
        if (steps > 0) pushMobs();
        for (Doll doll : corpses) {
            doll.updateCollisionShapes();
            if (doll.isSleeping()) doll.publish();
        }
    }

    static boolean hasCorpses(Level level) {
        for (RagdollPhysicsWorld scene : scenesOf(level)) {
            if (!scene.corpses.isEmpty()) return true;
        }
        return false;
    }

    static void recordMove(Entity actor) {
        for (RagdollPhysicsWorld scene : scenesOf(actor.level())) {
            scene.origins.putIfAbsent(actor, actor.position());
        }
    }

    public static void recordPlannedMove(Entity actor, MoverType type, Vec3 movement) {
        if (!(actor.level() instanceof ServerLevel level)) return;
        if (!eligible(actor)) return;
        if (!(movement.lengthSqr() > 1e-8) || !finite(movement)) return;
        long now = level.getGameTime();
        boolean playerPacket = actor instanceof ServerPlayer && type == MoverType.PLAYER;
        for (RagdollPhysicsWorld scene : scenesOf(level)) {
            if (scene.corpses.isEmpty()) continue;
            PlannedMove existing = scene.planned.get(actor);
            if (existing != null && existing.tick == now) {
                // 同一份击退既参与玩家的服务端试移，也会随客户端位置包返回。只合并同源移动，位置包优先。
                if (existing.playerPacket && !playerPacket) continue;
                if (existing.playerPacket == playerPacket) {
                    scene.planned.put(
                            actor, new PlannedMove(existing.box, existing.delta.add(movement), now, playerPacket));
                    continue;
                }
            }
            scene.planned.put(actor, new PlannedMove(actor.getBoundingBox(), movement, now, playerPacket));
        }
    }

    public static void recordInput(ServerPlayer player, float xxa, float zza, boolean jumping, boolean shiftKeyDown) {
        if (player == null || !(player.level() instanceof ServerLevel level)) return;
        for (RagdollPhysicsWorld scene : scenesOf(level)) {
            if (!Float.isFinite(xxa)
                    || !Float.isFinite(zza)
                    || xxa < -1.0F
                    || xxa > 1.0F
                    || zza < -1.0F
                    || zza > 1.0F) {
                scene.inputs.remove(player.getUUID());
                continue;
            }
            scene.inputs.put(player.getUUID(), new PlayerInput(xxa, zza, level.getGameTime()));
        }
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
            if (actor.level() != level || !eligible(actor)) continue;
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
        moves.sort(Comparator.comparingInt(PlayerMove::actorId));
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
        // 站立时每刻的重力试移已转化为支点载荷，不再作为向下撞击重复计入。
        if (delta.y < 0 && standing.containsKey(actor)) delta = delta.multiply(1, 0, 1);
        double distanceSquared = delta.lengthSqr();
        if (!(distanceSquared > 1e-6 && distanceSquared <= 0.6 * 0.6) || !finite(delta) || !finite(box.getCenter())) {
            return false;
        }
        AABB swept = box.expandTowards(delta);
        for (Doll doll : corpses) {
            // 人形骨架按根段中心判定，与既有实现逐位相同；
            // 跨度大的骨架（大恶魂 23 格）按整具包围盒判定，否则体侧与触手的接触会被漏掉。
            if (!nearSwept(doll, swept)) continue;
            // 原版在地面上仍请求向下移动。先按实际地形裁去受阻的竖直分量，保留同行的水平移动。
            if (delta.y < 0) {
                var fall = Entity.collideBoundingBox(actor, new Vec3(0, delta.y, 0), box, level, List.of());
                delta = new Vec3(delta.x, fall.y, delta.z);
                if (delta.lengthSqr() <= 1e-6) return false;
                swept = box.expandTowards(delta);
            }
            // 扫掠范围穿过地形时不施力，避免隔墙推动或把位置校正当成移动。
            if (!level.getBlockCollisions(actor, swept.deflate(1e-6)).iterator().hasNext()) {
                moves.add(new PlayerMove(actor.getId(), box, delta));
                return true;
            }
            return false;
        }
        return false;
    }

    /** 玩家扫掠盒是否落在该尸体的判定范围内。 */
    private static boolean nearSwept(Doll doll, AABB swept) {
        if (doll.skeleton.reach() > 4 || doll.skeleton == RagdollSkeleton.GHASBIGAIL || doll.skeleton.size() == 1) {
            return gapSquared(swept, doll.rig.bounds()) <= 4;
        }
        return swept.distanceToSqr(doll.position(0)) <= 4;
    }

    private static double gapSquared(AABB a, AABB b) {
        double x = Math.max(0, Math.max(a.minX - b.maxX, b.minX - a.maxX));
        double y = Math.max(0, Math.max(a.minY - b.maxY, b.minY - a.maxY));
        double z = Math.max(0, Math.max(a.minZ - b.maxZ, b.minZ - a.maxZ));
        return x * x + y * y + z * z;
    }

    private boolean touchesPlayer() {
        if (moves.isEmpty()) return false;
        for (int i = 0; i < SUBSTEPS; i++) {
            if (pushContacts(i, true)) return true;
        }
        return false;
    }

    // 全部接触速度取自同一子步起点。先施力再查询会让后到者看到前一人的冲量，漏计同时推压。
    private boolean pushContacts(int step, boolean probe) {
        Map<PushedPart, List<Push>> pushes = new LinkedHashMap<>();
        for (PlayerMove move : moves) {
            Vec3 center = move.box.getCenter().add(move.delta.scale((step + 1.0) / SUBSTEPS));
            AABB swept = move.box.move(center.subtract(move.box.getCenter())).inflate(PLAYER_CONTACT_MARGIN);
            for (var contact : solver.contacts(swept)) {
                double speed = move.delta.dot(contact.normal()) * 20;
                if (speed <= REST_LINEAR) continue;
                if (probe) return true;
                if (Math.min(speed, MAX_PUSH_SPEED) <= contact.velocity().dot(contact.normal())) continue;
                var part = new PushedPart(contact.rig(), contact.part());
                pushes.computeIfAbsent(part, ignored -> new ArrayList<>())
                        .add(new Push(contact, Math.min(speed, MAX_PUSH_SPEED)));
            }
        }
        // 限速适用于同一分段的合力。保留每个施力点产生的力矩，不让人数放大速度上限。
        for (var group : pushes.values()) {
            double total = 0;
            for (Push push : group) total += push.speed;
            double share = Math.min(1, MAX_PUSH_SPEED / total);
            for (Push push : group) push.contact.rig().push(push.contact, push.speed, share);
        }
        return false;
    }

    /** 只向脚底真实接触的一个支点施加体重，避免多段或多具叠加同一载荷。 */
    private void collectLoads() {
        var previousLoads = new IdentityHashMap<>(standing);
        standing.clear();
        for (var doll : corpses) {
            var area = doll.rig.bounds().inflate(0.01);
            for (var actor : level.getEntitiesOfClass(LivingEntity.class, area)) {
                if (!eligible(actor) || !actor.onGround() || standing.containsKey(actor)) continue;
                var box = actor.getBoundingBox();
                AABB feet = new AABB(box.minX, box.minY - 0.008, box.minZ, box.maxX, box.minY + 0.008, box.maxZ);
                if (level.getBlockCollisions(actor, feet.deflate(0.001))
                        .iterator()
                        .hasNext()) continue;
                RagdollSolver.Contact best = null;
                for (var hit : solver.contacts(feet)) {
                    if (hit.normal().y < -0.6 && (best == null || hit.normal().y < best.normal().y)) best = hit;
                }
                if (best == null) continue;
                standing.put(actor, best);
                var old = previousLoads.remove(actor);
                if (old == null || old.rig() != best.rig() || old.part() != best.part()) {
                    if (old != null) old.rig().wake();
                    best.rig().wake();
                }
            }
        }
        for (var released : previousLoads.values()) released.rig().wake();
    }

    // 每个生物每刻仅接受最强的一次水平响应，已有速度与击退不受限速影响。
    private void pushMobs() {
        for (Doll doll : corpses) {
            if (doll.entity.isRemoved() || doll.isSleeping()) continue;
            for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, physicsBounds(doll.entity))) {
                if (!(mob instanceof Mob) && !(mob instanceof ServerPlayer)) continue;
                if (!eligible(mob) || !mob.isPushable() || mob.isVehicle()) continue;
                for (var contact : solver.contacts(mob.getBoundingBox())) {
                    if (contact.rig() == doll.rig) pushMob(mob, contact.normal(), contact.velocity());
                }
            }
        }
        mobPushes.forEach((mob, impulse) -> {
            mob.push(impulse);
            if (mob instanceof ServerPlayer player) RagdollPushPayload.send(player, impulse);
        });
        mobPushes.clear();
    }

    private void pushMob(LivingEntity mob, Vec3 inward, Vec3 velocity) {
        Vec3 normal = inward.reverse().multiply(1, 0, 1);
        if (normal.lengthSqr() < 0.25) return;
        normal = normal.normalize();
        double speed = velocity.dot(normal);
        if (speed <= REST_LINEAR) return;
        double outgoing = Math.max(0, mob.getDeltaMovement().dot(normal));
        // 既有击退只影响接近速度。限幅对象是新增响应，而不是合成后的速度。
        double response = Math.min(0.05, (speed - outgoing * 20) / 80);
        if (response > mobPushes.getOrDefault(mob, Vec3.ZERO).length()) mobPushes.put(mob, normal.scale(response));
    }

    private void add(LivingEntity source, Death death) {
        RagdollSkeleton skeleton = death.skeleton;
        if (skeleton == null || corpses.size() >= LIMIT || !level.isPositionEntityTicking(source.blockPosition())) {
            return;
        }
        skeleton = skeleton.forAppearance(death.appearance);
        if (skeleton == null || !skeleton.withinTerrainBudget(death.appearance)) return;
        Vec3 origin = source.position();
        collectTerrain(origin, skeleton.spawn());
        RagdollCorpseEntity entity = corpseType(skeleton).create(level);
        if (entity == null) return;
        if (!death.armor().isEmpty()) entity.publishArmor(death.armor());
        entity.publishHandItems(death.mainHand(), death.offhand());
        Vec3 impulse = DeathMotionPayload.effectiveVelocity(source).scale(20);
        Doll doll = new Doll(entity, source.getUUID(), skeleton, death.appearance, source.yBodyRot, origin, impulse);
        boolean posed = death.pose != RangerRagdollPose.BIND && doll.tryPose(death.pose);
        if (!posed && !doll.place(origin)) {
            doll.destroy();
            return;
        }
        RangerRagdollPose applied = posed ? death.pose : RangerRagdollPose.BIND;
        if (death.yawRate != 0 || applied.moving()) doll.inheritMotion(applied, death.yawRate);
        doll.publish();
        if (!entity.isRemoved() && level.addFreshEntity(entity)) {
            corpses.add(doll);
            DeathMotionPayload.send(source, death.decision);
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
        Doll doll =
                new Doll(entity, UUID.randomUUID(), skeleton, skeleton.directAppearance(), bodyRot, origin, Vec3.ZERO);
        if (!doll.place(origin)) {
            doll.destroy();
            return SpawnOutcome.PLACEMENT_BLOCKED;
        }
        doll.publish();
        if (!entity.isRemoved() && level.addFreshEntity(entity)) {
            corpses.add(doll);
            return SpawnOutcome.SPAWNED;
        }
        doll.destroy();
        return SpawnOutcome.ADD_FAILED;
    }

    private void updateTerrain() {
        nearby.clear();
        for (Doll doll : corpses) {
            collectTerrain(doll.skeleton, doll::position, doll.isSleeping() ? i -> Vec3.ZERO : doll.rig::velocity);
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

    private void collectTerrain(RagdollSkeleton skeleton, IntFunction<Vec3> position, IntFunction<Vec3> velocity) {
        int root = skeleton.root();
        boolean slime = skeleton.id().equals(RagdollSkeleton.GHASLIME.id());
        sampleTerrain(
                level, position.apply(root), skeleton.terrain(), velocity.apply(root), slime, this::collectBlocks);
        // 母体的中腿末端距头部近 26 格。逐段扫描可覆盖折叠后的肢体，避免扫描整个外接立方体。
        if (skeleton == RagdollSkeleton.GHAYELLIUPITER) {
            for (int i = 1; i < skeleton.size(); i++) {
                sampleTerrain(level, position.apply(i), CARRIER_LIMB, velocity.apply(i), false, this::collectBlocks);
            }
        }
    }

    private void collectTerrain(Vec3 center, RagdollSkeleton.TerrainWindow window) {
        sampleTerrain(level, center, window, Vec3.ZERO, false, this::collectBlocks);
    }

    static void sampleTerrain(
            LevelHeightAccessor level,
            Vec3 center,
            RagdollSkeleton.TerrainWindow window,
            Vec3 velocity,
            boolean slime,
            Consumer<Iterable<BlockPos>> collectBlocks) {
        if (!finite(center)) return;
        double velocityY = velocity.y;
        double drop = 0;
        if (Double.isFinite(velocityY) && velocityY < 0) {
            // 求解器在每步末将速度限制为每秒 120 格。一刻的重力位移不足 0.05 格，接触余量为 0.02 格。
            drop = Math.min(-velocityY, 120) * SUBSTEPS * SUBSTEP_SECONDS + .05 + .02;
            // 史莱姆的原窗口已在任意姿态的半对角线外预留一格。
            if (slime) drop = Math.max(0, drop - 1);
        }
        int minY = Math.max(level.getMinBuildHeight(), Mth.floor(center.y - window.below() - drop));
        int maxY = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(center.y + window.above()));
        if (minY > maxY) {
            return;
        }
        int radius = window.radius();
        int width = 2 * radius + 1;
        if (slime && (long) width * width * (maxY - minY + 1) > 25 * 25 * 25) {
            sampleSlimeSweep(level, center, velocity, collectBlocks);
            return;
        }
        int x = Mth.floor(center.x), z = Mth.floor(center.z);
        collectBlocks.accept(BlockPos.betweenClosed(x - radius, minY, z - radius, x + radius, maxY, z + radius));
    }

    private static void sampleSlimeSweep(
            LevelHeightAccessor level, Vec3 center, Vec3 velocity, Consumer<Iterable<BlockPos>> collectBlocks) {
        // 仅在向下速度有限且窗口超出预算时进入此分支。
        if (!finite(velocity)) velocity = new Vec3(0, velocity.y, 0);
        if (velocity.lengthSqr() > 120 * 120) velocity = velocity.normalize().scale(120);
        Vec3 halfDelta = velocity.scale(SUBSTEPS * SUBSTEP_SECONDS / 2);
        // 以路径中点为球心，将方块中心的半格偏移移至球心一侧。
        Vec3 mid = center.add(halfDelta).subtract(.5, .5, .5);
        // 半对角线、重力与接触余量、方块中心误差之和为 6√3 + 0.07 + √3/2 < 11.5 格。
        // 计入浮点误差后，所采方块整体仍在半径 14.500001 + √3/2 的球内，体积小于 25³。
        double radius = 11.5 + halfDelta.length() + 1.0e-7;
        int minY = Math.max(level.getMinBuildHeight(), Mth.ceil(mid.y - radius));
        int maxY = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(mid.y + radius));
        int minZ = Mth.ceil(mid.z - radius), maxZ = Mth.floor(mid.z + radius);
        for (int y = minY; y <= maxY; y++) {
            double dy = y - mid.y;
            for (int z = minZ; z <= maxZ; z++) {
                double dz = z - mid.z;
                double dxSquared = radius * radius - dy * dy - dz * dz;
                if (dxSquared < 0) continue;
                double dx = Math.sqrt(dxSquared);
                int minX = Mth.ceil(mid.x - dx), maxX = Mth.floor(mid.x + dx);
                if (minX <= maxX) collectBlocks.accept(BlockPos.betweenClosed(minX, y, z, maxX, y, z));
            }
        }
    }

    private void collectBlocks(Iterable<BlockPos> positions) {
        for (BlockPos pos : positions) {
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
        // 新方块可能与相邻墙面合并成同一个盒，合并后无法从穿透法向还原原有的墙面接触。
        if (changed.isEmpty() && previous.contains(pos) && !shape.isEmpty()) {
            for (Doll doll : corpses) {
                contactsBeforeChange.put(
                        doll,
                        doll.rig.obstacles().stream()
                                .filter(hit -> hit.terrain() != null && hit.depth() < 0.04)
                                .toList());
                statesBeforeChange.put(doll, doll.rig.snapshot());
            }
        }
        if (existing != null) {
            removeTerrain(existing);
            terrain.remove(pos);
        }
        if (!shape.isEmpty()) {
            List<Runnable> removals = new ArrayList<>();
            shape.forAllBoxes((x0, y0, z0, x1, y1, z1) ->
                    removals.add(solver.terrain(new AABB(x0, y0, z0, x1, y1, z1).move(pos))));
            terrain.put(pos.immutable(), new Terrain(shape, removals));
            if (previous.contains(pos)) changed.add(pos.immutable());
        }
    }

    private Set<BlockPos> previous = new HashSet<>();
    private final Set<BlockPos> changed = new HashSet<>();
    private final Map<Doll, List<RagdollSolver.Obstacle>> contactsBeforeChange = new IdentityHashMap<>();
    private final Map<Doll, Object> statesBeforeChange = new IdentityHashMap<>();

    /** 按真实分段与已载入方块的碰撞盒查询当前接触，不使用同步帧或实体总包围盒。 */
    public static boolean touchesBlock(RagdollCorpseEntity entity, RagdollCorpseEntity.Segment part, BlockPos pos) {
        Doll doll = findDoll(entity);
        if (doll == null) return false;
        RagdollPhysicsWorld scene = doll.world();
        Terrain block = scene.terrain.get(pos);
        if (block == null) return false;
        int index = doll.skeleton.index(part);
        for (AABB box : block.shape.toAabbs()) {
            for (var contact : scene.solver.contacts(box.move(pos))) {
                if (contact.rig() == doll.rig && contact.part() == index) return true;
            }
        }
        return false;
    }

    public static double maxOverlap(RagdollCorpseEntity entity, boolean bodies) {
        Doll doll = findDoll(entity);
        if (doll == null) throw new IllegalStateException("未找到尸体");
        return doll.rig.overlap(bodies);
    }

    private void resolveChanges() {
        if (changed.isEmpty()) return;
        Set<AABB> added = new HashSet<>();
        for (BlockPos pos : changed) {
            Terrain current = terrain.get(pos);
            if (current != null) for (var box : current.shape.toAabbs()) added.add(box.move(pos));
        }
        for (Doll doll : corpses) {
            AABB bounds = doll.rig.bounds();
            if (added.stream().noneMatch(bounds::intersects)) continue;
            var insertedBoxes = new HashSet<AABB>();
            for (var hit : doll.rig.obstacles()) {
                if (hit.terrain() != null && added.stream().anyMatch(hit.terrain()::intersects))
                    insertedBoxes.add(hit.terrain());
            }
            if (doll.rig.obstacles().stream()
                    .anyMatch(hit -> hit.depth() > 0.04 && insertedBoxes.contains(hit.terrain())))
                escapeInserted(doll, insertedBoxes);
        }
        contactsBeforeChange.clear();
        statesBeforeChange.clear();
        changed.clear();
    }

    /** 新方块可能一次覆盖整段。只平移实际接触的载荷，不穿越其他障碍或未采集的区块。 */
    private void escapeInserted(Doll lower, Set<AABB> added) {
        var group = new ArrayList<Doll>();
        group.add(lower);
        for (int i = 0; i < group.size(); i++) {
            for (var contact : group.get(i).rig.obstacles()) {
                if (contact.other() == null || contact.normal().y <= 0) continue;
                for (Doll candidate : corpses) {
                    if (candidate.rig == contact.other() && !group.contains(candidate)) group.add(candidate);
                }
            }
        }
        var start = new IdentityHashMap<Doll, Vec3[]>();
        for (var doll : group) {
            var centers = new Vec3[doll.skeleton.size()];
            for (int i = 0; i < centers.length; i++) centers[i] = doll.position(i);
            start.put(doll, centers);
        }
        boolean[] blocked = new boolean[AXES.length];
        boolean accepted = false;
        try {
            for (int step = 1; step <= 40; step++) {
                for (int dir = 0; dir < AXES.length; dir++) {
                    if (blocked[dir]) continue;
                    Vec3 move = AXES[dir].scale(step / 32.0).add(0, dir < 2 ? 0 : 0.015625, 0);
                    start.forEach((doll, centers) -> translate(doll, centers, move));
                    boolean clear = true;
                    for (var doll : group) {
                        var box = doll.rig.bounds();
                        if (!level.isPositionEntityTicking(BlockPos.containing(doll.position(0)))
                                || !knownDestination(box)) blocked[dir] = true;
                        for (var hit : doll.rig.obstacles()) {
                            if (hit.other() != null && group.stream().anyMatch(member -> member.rig == hit.other()))
                                continue;
                            boolean inserted = added.contains(hit.terrain());
                            double limit = inserted
                                    ? liftedSupportLimit(contactsBeforeChange.getOrDefault(doll, List.of()), hit, move)
                                    : escapeLimit(contactsBeforeChange.getOrDefault(doll, List.of()), hit, move);
                            if (hit.depth() <= limit) continue;
                            clear = false;
                            if (!inserted) blocked[dir] = true;
                        }
                    }
                    if (!blocked[dir] && clear) {
                        accepted = true;
                        return;
                    }
                }
            }
            DawnDuskTerminal.LOGGER.warn("位置 {} 的尸体无法脱离新增地形。", start.get(lower)[0]);
        } finally {
            if (!accepted) {
                for (var doll : group) {
                    Object saved = statesBeforeChange.get(doll);
                    if (saved != null) {
                        doll.rig.restore(saved);
                    } else {
                        translate(doll, start.get(doll), Vec3.ZERO);
                    }
                }
            }
        }
    }

    // 新地形顶面正好抬到原支撑面时，几何穿透应与抬升前一致；只沿用真实有效且同向同平面的支撑深度。
    private static double liftedSupportLimit(
            List<RagdollSolver.Obstacle> before, RagdollSolver.Obstacle hit, Vec3 move) {
        if (move.y <= 0 || hit.normal().y > -0.999999) return 0.003;
        double limit = 0.003;
        for (var old : before) {
            if (old.normal().y > -0.999999 || old.terrain() == null) continue;
            AABB moved = old.terrain().move(move);
            if (Math.abs(moved.maxY - hit.terrain().maxY) < 1e-7 && moved.intersects(hit.terrain())) {
                limit = Math.max(limit, old.depth() + 1e-5);
            }
        }
        return limit;
    }

    // 地形按层合并。沿墙滑动越过分层接缝时，接触面未变，不应把原有的接触深度当成新增穿透。
    private static double escapeLimit(List<RagdollSolver.Obstacle> before, RagdollSolver.Obstacle hit, Vec3 move) {
        AABB box = hit.terrain();
        if (box == null) return 0.003;
        double limit = 0;
        for (var old : before) {
            AABB previous = old.terrain();
            if (previous.equals(box)) {
                limit = Math.max(limit, old.depth() + 1e-5);
            } else if (previous.inflate(1e-7).intersects(box)) {
                for (Direction.Axis axis : Direction.Axis.values()) {
                    double normal = old.normal().get(axis);
                    if (move.get(axis) != 0 || Math.abs(normal) < 0.999999) continue;
                    if (normal > 0 ? previous.min(axis) == box.min(axis) : previous.max(axis) == box.max(axis)) {
                        // 接缝棱边的法向可能偏转，只保留原接触深度在新法向上的投影。
                        double projection = normal * hit.normal().get(axis);
                        if (projection > 0) limit = Math.max(limit, old.depth() * projection + 1e-5);
                    }
                }
            }
        }
        return limit == 0 ? 0.003 : limit;
    }

    private boolean knownDestination(AABB box) {
        for (BlockPos pos : BlockPos.betweenClosed(
                BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (!nearby.contains(pos) || loadedBlocks.chunk(pos) == null) return false;
        }
        return true;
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

    private static void translate(Doll doll, Vec3[] start, Vec3 move) {
        for (int i = 0; i < start.length; i++) {
            doll.rig.place(i, start[i].add(move), doll.rotation(i));
        }
    }

    private void removeTerrain(Terrain removed) {
        removed.removals.forEach(Runnable::run);
    }

    private final class Doll {
        private final RagdollCorpseEntity entity;
        private final RagdollSkeleton skeleton;
        private final UUID sourceId;
        private final int appearance;
        private final long created = level.getGameTime();
        private final RagdollSolver.Rig rig;
        private final Quaternionf facing;
        private Vec3 origin;
        private boolean posePublished;
        private boolean sleepPosePublished;
        private long lastPushTick = -PUSH_COOLDOWN_TICKS;
        private boolean dragFriction;
        private RagdollArchive archive;

        // 恢复已发布的姿态，不再次施加死亡时的倾倒与击退冲量，也不强制休眠。
        Doll(RagdollCorpseEntity entity, Frame frame) {
            this.entity = entity;
            skeleton = frame.skeleton();
            sourceId = frame.source();
            appearance = frame.appearance();
            facing = new Quaternionf();
            origin = frame.root();
            rig = solver.create(skeleton, origin, facing, Vec3.ZERO, Vec3.ZERO);
        }

        Doll(
                RagdollCorpseEntity entity,
                UUID sourceId,
                RagdollSkeleton skeleton,
                int appearance,
                float bodyRot,
                Vec3 at,
                Vec3 impulse) {
            this.entity = entity;
            this.skeleton = skeleton;
            this.sourceId = sourceId;
            this.origin = at;
            this.appearance = appearance;
            float yaw = Float.isFinite(bodyRot) ? (180.0F - bodyRot) * Mth.DEG_TO_RAD : 0;
            facing = new Quaternionf().rotationY(yaw);
            if (!Double.isFinite(impulse.lengthSqr())) impulse = Vec3.ZERO;
            Vector3f tilt = new Vector3f(skeleton.fallSpin(), 0, 0).rotate(facing);
            Vec3 velocity =
                    new Vec3(Mth.clamp(impulse.x, -12, 12), Mth.clamp(impulse.y, -8, 8), Mth.clamp(impulse.z, -12, 12));
            rig = solver.create(skeleton, at, facing, velocity, new Vec3(tilt.x, tilt.y, tilt.z));
        }

        private RagdollPhysicsWorld world() {
            return RagdollPhysicsWorld.this;
        }

        private Vec3 position(int i) {
            return rig.position(i);
        }

        private Quaternionf rotation(int i) {
            return rig.rotation(i);
        }

        private void inheritMotion(RangerRagdollPose pose, float yawRate) {
            Vec3[] angular = new Vec3[skeleton.size()];
            Vec3[] linear = new Vec3[skeleton.size()];
            int root = skeleton.root();
            angular[root] = new Vec3(0, yawRate, 0);
            linear[root] = Vec3.ZERO;
            Vector3f axis = new Vector3f(1, 0, 0).rotate(facing);
            Vec3 lateral = new Vec3(axis.x, axis.y, axis.z);
            // 按父子顺序传播速度，使同一锚点在两段上的继承速度相等。局部俯仰均绕同一横轴。
            for (Joint joint : skeleton.joints()) {
                int parent = skeleton.index(joint.parent());
                int child = skeleton.index(joint.child());
                if (child == root) continue;
                Vec3 delta = position(child).subtract(position(parent));
                Bone bone = skeleton.bone(child);
                Vector3f arm = new Vector3f(bone.x() - joint.x(), bone.y() - joint.y(), bone.z() - joint.z())
                        .rotate(rotation(child));
                Vec3 lever = new Vec3(arm.x, arm.y, arm.z);
                Vec3 spin = lateral.scale(RangerRagdollPose.localRate(pose, joint.child()));
                angular[child] = angular[parent].add(spin);
                linear[child] = linear[parent].add(angular[parent].cross(delta)).add(spin.cross(lever));
            }
            // 消除分段摆动引入的质心平移，不重复施加整体移动或击退。
            Vec3 sum = Vec3.ZERO;
            double mass = 0;
            for (int i = 0; i < skeleton.size(); i++) {
                double weight = skeleton.bone(i).shape().mass();
                sum = sum.add(linear[i].scale(weight));
                mass += weight;
            }
            Vec3 mean = sum.scale(1 / mass);
            for (int i = 0; i < skeleton.size(); i++) {
                rig.addVelocity(i, linear[i].subtract(mean), angular[i]);
            }
        }

        private boolean place(Vec3 at) {
            // 先在原高度尝试，再少量抬升。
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
            return rig.clearPlacement();
        }

        private void positionAtBind() {
            for (int index = 0; index < skeleton.size(); index++) {
                Bone bone = skeleton.bone(index);
                Vec3 center = transform(bone.x(), bone.y(), bone.z());
                rig.place(index, center, facing);
            }
        }

        private boolean tryPose(RangerRagdollPose pose) {
            // 关节零位仍为绑定姿势。父子两侧分别旋转到同一锚点，避免求解器在首步修正段长。
            Quaternionf[] rotations = new Quaternionf[skeleton.size()];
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
                Vec3 center = position(parent).add(offset.x, offset.y, offset.z);
                rig.place(child, center, rotation);
            }
            if (rig.clearPlacement()) return true;
            // 恢复绑定姿态。求解器会继续检查绑定姿态的放置位置。
            positionAtBind();
            return false;
        }

        private Vec3 transform(float x, float y, float z) {
            Vector3f local = new Vector3f(x, y, z).rotate(facing);
            return origin.add(local.x, local.y, local.z);
        }

        boolean isSleeping() {
            return rig.sleeping();
        }

        boolean expired() {
            int seconds = lifetimeSeconds;
            long lifetime = seconds == NO_EXPIRY_SECONDS ? -1L : seconds * 20L;
            return entity.isRemoved()
                    || (archive == null && lifetime >= 0 && level.getGameTime() - created >= lifetime)
                    || !level.isPositionEntityTicking(entity.blockPosition());
        }

        void updateCollisionShapes() {
            List<Vec3> centers = new ArrayList<>(skeleton.size());
            List<Quaternionf> rotations = new ArrayList<>(skeleton.size());
            for (int i = 0; i < skeleton.size(); i++) {
                centers.add(position(i));
                rotations.add(rotation(i));
            }
            entity.setLiveCollisionShapes(RagdollCorpseEntity.buildCollisionShapes(skeleton, centers, rotations));
        }

        void publish() {
            Vec3 root = position(skeleton.root());
            double reach = Math.max(3, skeleton.reach() * 1.5);
            for (int index = 0; index < skeleton.size(); index++) {
                var orientation = rotation(index);
                if (!orientation.isFinite() || Math.abs(orientation.lengthSquared() - 1) > 0.01f) {
                    throw new IllegalStateException("分段旋转无效：" + index);
                }
                if (!(position(index).distanceToSqr(root) <= reach * reach)) {
                    throw new IllegalStateException("分段超出骨架范围：" + index);
                }
            }
            if (!validRoot(level, root) || loadedBlocks.chunk(BlockPos.containing(root)) == null) {
                entity.discard();
                return;
            }
            // 每刻检查休眠边沿，以免漏掉两次常规采样之间的短暂唤醒。
            boolean sleeping = isSleeping();
            if (sleeping && sleepPosePublished) return;
            sleepPosePublished = sleeping;
            long age = level.getGameTime() - created;
            if (!sleeping && posePublished && (age == 0 || age % RagdollCorpseEntity.SNAPSHOT_INTERVAL != 0)) {
                return;
            }
            List<Part> parts = new ArrayList<>(skeleton.size());
            for (int i = 0; i < skeleton.size(); i++) {
                Vec3 offset = position(i).subtract(root);
                parts.add(new Part((float) offset.x, (float) offset.y, (float) offset.z, rotation(i)));
            }
            Frame frame = new Frame(skeleton, root, List.copyOf(parts), sourceId, appearance, sleeping);
            entity.setPos(root);
            entity.publish(frame);
            posePublished = true;
            if (archive != null) archive.update(level, frame);
        }

        void destroy() {
            if (dragFriction) {
                dragFriction = false;
                rig.setFriction(DEFAULT_FRICTION);
            }
            entity.discard();
            grips.entrySet().removeIf(entry -> {
                if (entry.getValue().doll != this) return false;
                gripHeard.remove(entry.getKey());
                return true;
            });
            rig.close();
        }
    }

    private record Terrain(VoxelShape shape, List<Runnable> removals) {}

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
