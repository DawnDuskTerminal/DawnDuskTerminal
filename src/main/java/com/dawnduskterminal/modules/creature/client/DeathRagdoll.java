package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.modules.creature.entity.HumanoidAppearance;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import com.dawnduskterminal.modules.creature.network.DeathMotionPayload;
import com.dawnduskterminal.modules.creature.network.RagdollClients;
import com.dawnduskterminal.modules.creature.network.RagdollClients.Result;
import com.dawnduskterminal.modules.creature.network.ZombieGear;
import com.dawnduskterminal.modules.ysm.TowerGhastYsm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.dawnduskterminal.modules.ysm.YsmPackUser;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

public final class DeathRagdoll {
    private static class Compatibility {
        private static final String CONFLICT = ModList.get().getMods().stream()
                .map(mod -> mod.getModId())
                .filter(DeathRagdoll::conflicts)
                .findFirst()
                .orElse(null);
    }

    private static final Map<Mob, DeathRagdoll> bodies = new IdentityHashMap<>();
    private static final Map<Mob, Mode> routes = new IdentityHashMap<>();
    private static final Map<Level, UUID> sessions = new IdentityHashMap<>();
    private RagdollClients.Finished completion;
    private ZombieGear gear;

    ZombieGear gear() {
        return gear;
    }

    static boolean conflicts(String id) {
        return id.contains("ragdoll") || id.equals("physicsmod") || id.equals("physics_mod");
    }

    private static final Map<Level, Map<RagdollBackend, LocalRagdollScene>> worlds = new IdentityHashMap<>();
    static final int LIFETIME = RagdollClients.LOCAL_LIFETIME;
    private static final double INPUT_CORPSE_RANGE = 2.0;
    final LocalRagdollScene.LocalPose pose;
    private final RagdollRig rig;
    final LocalRagdollScene world;
    private final double height, rootY;
    private final float yaw;
    private boolean receivedPoof;
    private boolean sawDeath;
    private int age;
    private float partial;
    private RangerDeathPose.LocalSample transition;
    private float blend;
    private boolean firstRender = true;
    private AnimatedGeoModel skeleton;
    private final Quaternionf[] previous;
    private Vec3 last;
    private final Vec3[] nodes;

    DeathRagdoll(LocalRagdollScene world, RagdollRig rig, double height, float yaw, Vec3 origin, Vec3 velocity) {
        this.world = world;
        this.rig = rig;
        this.yaw = yaw;
        this.height = height;
        rootY = rig.parts.getFirst().y;
        rig.spawn(origin, velocity, yaw);
        pose = world.add(rig);
        previous = new Quaternionf[rig.parts.size()];
        for (int i = 0; i < previous.length; i++) previous[i] = new Quaternionf();
        nodes = rig.ring ? new Vec3[previous.length] : null;
        snapshot();
    }

    private static LocalRagdollScene createWorld(Level level, RagdollBackend backend) {
        return LocalRagdollScene.open(
                backend,
                (bounds, out) -> {
                    for (var shape : level.getBlockCollisions(null, bounds)) {
                        shape.forAllBoxes((x0, y0, z0, x1, y1, z1) -> out.accept(new AABB(x0, y0, z0, x1, y1, z1)));
                    }
                },
                FMLPaths.GAMEDIR.get().resolve("ddt-" + backend.id()));
    }

    private static DeathRagdoll create(LocalRagdollScene world, Mob mob, Vec3 origin, Vec3 velocity) {
        return new DeathRagdoll(world, RagdollRig.forMob(mob), mob.getBbHeight(), mob.yBodyRot, origin, velocity);
    }

    public static RagdollClients.Report probe(Level level, RagdollClients.Probe probe) {
        if (probe.clear()) clear(level);
        sessions.put(level, probe.session());
        return new RagdollClients.Report(probe.session(), check(level));
    }

    private static Result check(Level level) {
        if (Compatibility.CONFLICT != null) return Result.CONFLICTING_MOD;
        try (var scene = createWorld(level, RagdollBackend.FROSTFLEEE)) {
            scene.step();
            return Result.AVAILABLE;
        } catch (RuntimeException | LinkageError failure) {
            DawnDuskTerminal.LOGGER.warn(
                    "客户端世界 {} 的 {} 初始化检查失败。", level.dimension(), RagdollBackend.FROSTFLEEE, failure);
            return Result.INITIALIZATION_FAILED;
        }
    }

    private void finish(boolean failed) {
        if (completion == null) return;
        var done = completion;
        completion = null;
        notifyFinished(new RagdollClients.Finished(done.session(), done.ticket(), failed));
    }

    private static void notifyFinished(RagdollClients.Finished done) {
        try {
            if (Minecraft.getInstance().getConnection() != null) {
                PacketDistributor.sendToServer(done);
            }
        } catch (RuntimeException disconnected) {
            DawnDuskTerminal.LOGGER.warn("会话 {} 的死亡模拟回执发送失败。", done.session(), disconnected);
        }
    }

    private void release(boolean failed) {
        try {
            pose.close();
        } catch (RuntimeException | LinkageError failure) {
            finish(true);
            throw failure;
        }
        finish(failed);
    }

    public static void onLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide || !(event.getEntity() instanceof Mob mob)) return;
        routes.remove(mob);
        DeathRagdoll body = bodies.get(mob);
        if (body != null && !body.receivedPoof) {
            bodies.remove(mob);
            try {
                body.release(false);
            } catch (RuntimeException | LinkageError failure) {
                var scenes = worlds.get(event.getLevel());
                if (scenes != null)
                    scenes.entrySet().removeIf(entry -> {
                        if (entry.getValue() != body.world) return false;
                        DawnDuskTerminal.LOGGER.error(
                                "客户端世界 {} 的 {} 遗体释放失败。", mob.level().dimension(), entry.getKey(), failure);
                        fail(event.getLevel(), entry.getKey(), body.world);
                        return true;
                    });
            }
            releaseEmpty(event.getLevel());
        }
    }

    public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        clear((Level) event.getLevel());
    }

    private static void clear(Level level) {
        sessions.remove(level);
        routes.keySet().removeIf(m -> m.level() == level);
        var scenes = worlds.remove(level);
        if (scenes == null) return;
        bodies.values().removeIf(body -> scenes.containsValue(body.world));
        scenes.forEach((backend, scene) -> close(level, backend, scene));
    }

    private static void close(Level level, RagdollBackend backend, LocalRagdollScene scene) {
        try {
            scene.close();
        } catch (RuntimeException | LinkageError failure) {
            DawnDuskTerminal.LOGGER.error("客户端世界 {} 的 {} 释放失败。", level.dimension(), backend, failure);
        }
    }

    private static void fail(Level level, RagdollBackend backend, LocalRagdollScene scene) {
        bodies.values().removeIf(body -> {
            if (body.world != scene) return false;
            body.finish(true);
            return true;
        });
        close(level, backend, scene);
    }

    private static void releaseEmpty(Level level) {
        var scenes = worlds.get(level);
        if (scenes == null) return;
        scenes.entrySet().removeIf(entry -> {
            if (!entry.getValue().empty()) return false;
            close(level, entry.getKey(), entry.getValue());
            return true;
        });
        if (scenes.isEmpty()) worlds.remove(level);
    }

    public static boolean acceptsLocal(Level level, DeathMotionPayload payload) {
        return acceptsLocal(
                sessions.get(level),
                payload.session(),
                payload.ticket(),
                bodies.values().stream().map(body -> body.completion));
    }

    static boolean acceptsLocal(UUID current, UUID session, UUID ticket, Stream<RagdollClients.Finished> active) {
        return session.equals(current)
                && active.noneMatch(
                        done -> done != null && session.equals(done.session()) && ticket.equals(done.ticket()));
    }

    public static void start(Mob mob, DeathMotionPayload payload) {
        Level level = mob.level();
        Mode mode = payload.mode();
        if (!RagdollPhysicsWorld.supported(mob) || routes.putIfAbsent(mob, mode) != null) {
            if (mode == Mode.CLIENT) {
                notifyFinished(new RagdollClients.Finished(payload.session(), payload.ticket(), false));
            }
            return;
        }
        if (mode != Mode.CLIENT) return;
        Vec3 origin = payload.position(), velocity = payload.velocity();
        RagdollBackend backend = payload.backend();
        try {
            var kind = RagdollBackend.Kind.of(mob);
            backend.requireRoute(mode, kind, false);
            if (kind.standardZombie() != (payload.gear() != null)) {
                throw new IllegalArgumentException("Mismatched zombie equipment");
            }
            if (Compatibility.CONFLICT != null)
                throw new IllegalStateException("Conflicting mod: " + Compatibility.CONFLICT);
            if (!Double.isFinite(origin.lengthSqr())
                    || !Double.isFinite(velocity.lengthSqr())
                    || !Float.isFinite(mob.yBodyRot)) {
                throw new IllegalArgumentException("Nonfinite death motion");
            }
            var scenes = worlds.computeIfAbsent(level, ignored -> new EnumMap<>(RagdollBackend.class));
            if (!scenes.isEmpty() && !scenes.containsKey(backend)) {
                throw new IllegalStateException("Local corpses require mutual collision");
            }
            var world = scenes.computeIfAbsent(backend, engine -> createWorld(level, engine));
            try {
                DeathRagdoll body = create(world, mob, origin, velocity);
                body.gear = payload.gear();
                body.completion = new RagdollClients.Finished(payload.session(), payload.ticket(), false);
                body.sawDeath = mob.isDeadOrDying();
                bodies.put(mob, body);
            } catch (LocalPlacement.Occupied rejected) {
                // 保留路由以去重，但没有可绘制的姿态，不隐藏原模型或抑制白烟。
                releaseEmpty(level);
                notifyFinished(new RagdollClients.Finished(payload.session(), payload.ticket(), false));
            } catch (RuntimeException | LinkageError failure) {
                // 原生构造中断后不能继续使用可能含有未登记刚体的场景。
                scenes.remove(backend);
                fail(level, backend, world);
                throw failure;
            }
        } catch (RuntimeException | LinkageError failure) {
            DawnDuskTerminal.LOGGER.error("客户端世界 {} 的 {} 死亡模拟启动失败。", level.dimension(), backend, failure);
            releaseEmpty(level);
            notifyFinished(new RagdollClients.Finished(payload.session(), payload.ticket(), true));
        }
    }

    // 仅当附近存在已同步姿态的服务端尸体时补发输入，保留模式切换前已有尸体的交互。
    static boolean shouldSendInput(boolean riding, boolean corpseNearby) {
        return !riding && corpseNearby;
    }

    public static boolean shouldSendInput(LocalPlayer player) {
        boolean corpseNearby = !player.level()
                .getEntitiesOfClass(
                        RagdollCorpseEntity.class,
                        player.getBoundingBox().inflate(INPUT_CORPSE_RANGE),
                        corpse -> !corpse.isRemoved() && corpse.currentPose() != null)
                .isEmpty();
        return shouldSendInput(player.isPassenger(), corpseNearby);
    }

    static boolean matchesCorpse(Frame pose, UUID source) {
        return pose != null && pose.source().equals(source);
    }

    static boolean serverRoute(Mob mob) {
        return routes.getOrDefault(mob, Mode.SERVER) == Mode.SERVER;
    }

    // 晚加入者可能没有死亡通知。隐藏原模型与抑制白烟均以实际可绘制的同源姿态为准。
    static boolean hasServerCorpse(Mob mob) {
        if (!serverRoute(mob)) return false;
        var kind = RagdollBackend.Kind.of(mob);
        if (kind == null || kind.serverSkeleton() == null) return false;
        double range = kind == RagdollBackend.Kind.GHAST_ELITE ? 32 : 24;
        return !mob.level()
                .getEntitiesOfClass(
                        RagdollCorpseEntity.class, mob.getBoundingBox().inflate(range), corpse -> {
                            Frame pose = corpse.currentPose();
                            if (corpse.isRemoved() || !matchesCorpse(pose, mob.getUUID())) return false;
                            String id = kind.serverSkeleton().id();
                            if (!id.equals(pose.skeleton().id())) return false;
                            return switch (kind) {
                                case FOREST_RANGER, TOWER_GHAST -> RangerCorpseRenderer.hasGeometry(pose);
                                case GHAST_ELITE, GHAYELLIUPITER, GHASBIGAIL ->
                                    GhastEliteCorpseRenderer.hasGeometry(pose);
                                case GHASLIME, GHASLIME_HATCHLING -> true;
                                case GHAST_FRUITY -> GhastFruityCorpseRenderer.hasGeometry(pose);
                                case STRING_SMALL, STRING_LARGE, VIRTUAL_IMAGE -> FluidCorpseRenderer.hasGeometry(pose);
                                case LIVING_ARMOR, ZOMBIE, LOYAL_ZOMBIE -> {
                                    var appearance = HumanoidAppearance.decode(pose.appearance());
                                    yield appearance != null && appearance.kind == kind;
                                }
                            };
                        })
                .isEmpty();
    }

    public static boolean active(Mob mob) {
        return bodies.containsKey(mob) && (mob.isDeadOrDying() || mob.isRemoved());
    }

    public static boolean deferPoof(Mob mob) {
        if (hasServerCorpse(mob)) return true;
        if (!active(mob)) return false;
        bodyFor(mob).receivedPoof = true;
        return true;
    }

    void snapshot() {
        last = center();
        if (nodes != null) for (int i = 0; i < nodes.length; i++) nodes[i] = position(i);
        for (int i = 0; i < previous.length; i++) previous[i].set(pose.rotation(i));
    }

    boolean expired() {
        if (pose.failed()) return true;
        return ++age >= (rig.floating && !pose.sleeping() ? RagdollClients.FLOATING_LIFETIME : LIFETIME);
    }

    public static void tick(LevelTickEvent.Post event) {
        Level level = event.getLevel();
        if (!level.isClientSide) return;
        var scenes = worlds.get(level);
        if (scenes == null) return;
        var entries = scenes.entrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            var world = entry.getValue();
            try {
                tickScene(level, world);
            } catch (RuntimeException | LinkageError failure) {
                var backend = entry.getKey();
                DawnDuskTerminal.LOGGER.error("客户端世界 {} 的 {} 求解失败。", level.dimension(), backend, failure);
                entries.remove();
                fail(level, backend, world);
            }
        }
        releaseEmpty(level);
    }

    private static void tickScene(Level level, LocalRagdollScene world) {
        for (DeathRagdoll body : bodies.values()) {
            if (body.world == world) body.snapshot();
        }
        world.step();
        var it = bodies.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            DeathRagdoll body = entry.getValue();
            if (body.world != world) continue;
            Mob mob = entry.getKey();
            // 死亡通知可能先于生命值同步到达，只有观察到死亡后才判定复活。
            if (mob.isDeadOrDying()) body.sawDeath = true;
            if (body.sawDeath && mob.isAlive()) {
                it.remove();
                routes.remove(mob);
                body.release(false);
                continue;
            }
            if (body.rig.floating && !body.pose.failed() && !body.pose.sleeping()) {
                Vec3 head = body.position(0);
                RagdollCorpseEntity.floatingParticles(
                        level, head, head.subtract(body.last), body.rig.parts.getFirst().half);
            }
            if (!body.expired()) continue;
            it.remove();
            if (body.pose.failed()) {
                DawnDuskTerminal.LOGGER.error(
                        "客户端世界 {} 的 {} 姿态无效：{}。",
                        level.dimension(),
                        world.getClass().getSimpleName(),
                        mob.getUUID());
                body.release(true);
                continue;
            }
            var random = level.random;
            for (int i = 0; i < 20; i++) {
                int index = random.nextInt(body.rig.parts.size());
                Vec3 p = body.position(index), h = body.rig.parts.get(index).half;
                level.addParticle(
                        ParticleTypes.POOF,
                        p.x + random.nextGaussian() * h.x * .5,
                        p.y + random.nextDouble() * h.y,
                        p.z + random.nextGaussian() * h.z * .5,
                        random.nextGaussian() * .02,
                        random.nextGaussian() * .02,
                        random.nextGaussian() * .02);
            }
            body.release(false);
        }
    }
    // 服务端移除后仅保留客户端渲染所需的模型与装备，不将实体重新加入世界。
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || bodies.isEmpty()) return;
        Minecraft client = Minecraft.getInstance();
        Vec3 camera = event.getCamera().getPosition();
        float fraction = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        PoseStack stack = event.getPoseStack();
        var buffers = client.renderBuffers().bufferSource();
        for (var entry : bodies.entrySet()) {
            Mob mob = entry.getKey();
            DeathRagdoll body = entry.getValue();
            if (!mob.isRemoved() || !body.receivedPoof || mob.level() != client.level) continue;
            Vec3 center = body.center();
            double size = body.height * 2;
            if (!event.getFrustum().isVisible(AABB.ofSize(center, size, size, size))) continue;
            Vec3 offset = mob.getPosition(fraction).subtract(camera);
            stack.pushPose();
            try {
                stack.translate(offset.x, offset.y, offset.z);
                int light = LevelRenderer.getLightColor(mob.level(), BlockPos.containing(center));
                client.getEntityRenderDispatcher()
                        .getRenderer(mob)
                        .render(mob, body.yaw, fraction, stack, buffers, light);
            } finally {
                stack.popPose();
            }
        }
    }

    private Vec3 position(int i) {
        return pose.position(i);
    }

    Vec3 center() {
        if (nodes != null) {
            Vec3 sum = Vec3.ZERO;
            for (int i = 0; i < nodes.length; i++) sum = sum.add(position(i));
            return sum.scale(1.0 / nodes.length);
        }
        return position(0);
    }

    private static DeathRagdoll bodyFor(Mob mob) {
        return bodies.get(mob);
    }

    public static AnimatedGeoModel modelFor(Mob mob, AnimatedGeoModel live) {
        return bodyFor(mob).skeleton(live, mob instanceof YsmPackUser user ? user.defaultYsmModel() : null);
    }

    AnimatedGeoModel skeleton(AnimatedGeoModel source, @Nullable YsmModel binding) {
        if (skeleton == null || skeleton.geoModel() != source.geoModel()) {
            skeleton = new AnimatedGeoModel(source.geoModel());
            for (var bone : skeleton.bones().values()) {
                var original = source.bones().get(bone.getName());
                bone.setHidden(original.isHidden(), original.childBonesAreHiddenToo());
                bone.setCubesHidden(original.cubesAreHidden());
                bone.setScale(original.getScale());
                // 接管后不再执行活体的表情控制，默认隐藏项优先于新几何和攻击末帧的可见性。
                if (binding != null && binding.hiddenBones().contains(bone.getName())) bone.setHidden(true);
            }
            if (binding == TowerGhastYsm.MAIN) TowerGhastRenderer.bindCorpse(skeleton);
            // 只有有效的手部交接才以绑定缩放为终点。无快照时仍保留原有的显隐与缩放。
            if (transition != null) transition.applyHands(skeleton, 1);
        }
        return skeleton;
    }

    public static DeathRagdoll pose(Mob mob, float fraction) {
        DeathRagdoll body = bodyFor(mob);
        body.partial = fraction;
        return body;
    }

    private Quaternionf physicsRotation(int index) {
        return new Quaternionf(previous[index]).slerp(pose.rotation(index), partial);
    }

    RangerDeathPose.RotationArc rotationArc(int index, Quaternionf from) {
        return new RangerDeathPose.RotationArc(from, physicsRotation(index));
    }

    private Quaternionf rotation(int index) {
        Quaternionf target = physicsRotation(index);
        return transition == null ? target : transition.rotations()[index].blend(target, blend);
    }

    public void transform(Mob mob, PoseStack stack) {
        if (firstRender) {
            firstRender = false;
            if (RangerDeathPose.usesRig(mob)) transition = RangerDeathPose.local(mob, rig, this);
        } else if (transition != null) {
            updateTransition(transition, Util.getMillis());
        }
        transform(mob.getPosition(partial), stack, partial);
    }

    void updateTransition(RangerDeathPose.LocalSample sample, long now) {
        blend = sample.alpha(now);
        transition = blend >= 1 ? null : sample;
    }

    void transform(Vec3 origin, PoseStack stack, float fraction) {
        partial = fraction;
        Vec3 root = last.lerp(center(), fraction);
        if (transition != null) root = transition.root().lerp(root, blend);
        Vec3 offset = root.subtract(origin);
        stack.translate(offset.x, offset.y, offset.z);
        if (nodes != null) return;
        stack.mulPose(rotation(0));
        stack.translate(0, -rootY, 0);
    }

    private Vector3f local(int index) {
        int parent = rig.joints.get(index - 1).a.index;
        return localAngles(rotation(parent).invert().mul(rotation(index)));
    }

    static Vector3f localAngles(Quaternionf q) {
        // JOML 1.10.5 的 getEulerAnglesZYX 并非 rotateZYX 的逆运算。以双精度展开旋转矩阵。
        double x = q.x, y = q.y, z = q.z, w = q.w;
        double norm = x * x + y * y + z * z + w * w;
        if (!(norm > 0) || !Double.isFinite(norm)) return new Vector3f();
        double m00 = w * w + x * x - y * y - z * z;
        double m10 = 2 * (x * y + w * z);
        double cosY = Math.hypot(m00, m10);
        float ry = (float) Math.atan2(2 * (w * y - x * z), cosY);
        if (cosY <= 1e-7 * norm) {
            // 俯仰为正负直角时，固定 Z 角为零，将剩余旋转合并到 X 轴。
            float rx = (float) Math.atan2(2 * (w * x - y * z), w * w - x * x + y * y - z * z);
            return new Vector3f(rx, ry, 0);
        }
        float rx = (float) Math.atan2(2 * (w * x + y * z), w * w - x * x - y * y + z * z);
        return new Vector3f(rx, ry, (float) Math.atan2(m10, m00));
    }

    public void apply(HumanoidModel<?> model) {
        var parts = List.of(model.head, model.leftArm, model.leftLeg, model.rightArm, model.rightLeg);
        for (int i = 0; i < parts.size(); i++) {
            Vector3f r = local(i + 1);
            parts.get(i).setRotation(-r.x, -r.y, r.z);
        }
        model.hat.copyFrom(model.head);
    }

    // 弦的每条边从相邻的两个节点重建，几何文件中各段共用原点。
    private void ringPose(AnimatedGeoModel model) {
        Vec3 center = last.lerp(center(), partial);
        double pixels = 16 / rig.scale;
        for (int i = 0; i < nodes.length; i++) {
            int j = (i + 1) % nodes.length;
            Vec3 p = nodes[i].lerp(position(i), partial);
            Vec3 edge = nodes[j].lerp(position(j), partial).subtract(p);
            Vec3 offset = p.subtract(center).scale(pixels);
            var segment = model.bones().get("segiment_" + (i + 1));
            var mesh = model.bones().get("segiment_Y_" + (i + 1));
            if (segment == null || mesh == null || edge.lengthSqr() < 1e-9) continue;
            segment.setPosition((float) -offset.x, (float) offset.y, (float) offset.z);
            Vector3f axis = edge.normalize().toVector3f();
            Vector3f angles = new Quaternionf()
                    .rotationTo(0, 1, 0, axis.x, axis.y, axis.z)
                    .getEulerAnglesZYX(new Vector3f());
            segment.setRotation(angles.x, angles.y, angles.z);
            mesh.setScaleY((float) (edge.length() * pixels / (nodes.length == 8 ? 12.2459 : 20.7055)));
        }
    }

    public Runnable apply(AnimatedGeoModel model) {
        if (nodes != null) {
            ringPose(model);
            return null;
        }
        Map<AnimatedGeoBone, Vector3d> saved = new IdentityHashMap<>();
        Map<AnimatedGeoBone, Vector3d> positions = transition == null ? Map.of() : new IdentityHashMap<>();
        for (var bone : model.bones().values()) {
            String name = bone.getName().toLowerCase(Locale.ROOT).replace("_", "");
            if (name.startsWith("armor")) continue;
            Integer index = rig.names.get(name);
            if (index == null || index == 0) continue;
            saved.put(bone, bone.getRotation());
            Vector3f angles = local(index);
            bone.setRotation(angles.x, angles.y, angles.z);
            Vector3f offset = transition == null ? null : transition.hipOffsets()[index];
            if (offset != null) {
                positions.put(bone, bone.getPosition());
                float weight = 1 - blend;
                bone.setPosition(offset.x * weight, offset.y * weight, offset.z * weight);
            }
        }
        // 仅临时改写本遗体的私有骨架，绘制持物后恢复与建模时相同的绑定姿态。
        var sample = model == skeleton ? transition : null;
        if (sample != null) sample.applyHands(model, blend);
        return () -> {
            saved.forEach(AnimatedGeoBone::setRotation);
            positions.forEach(AnimatedGeoBone::setPosition);
            if (sample != null) sample.applyHands(model, 1);
        };
    }
}
