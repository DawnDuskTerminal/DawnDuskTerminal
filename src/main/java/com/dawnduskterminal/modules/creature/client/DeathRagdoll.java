package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.frostfleee.physics.Body;
import com.dawnduskterminal.frostfleee.physics.Island;
import com.dawnduskterminal.frostfleee.physics.PhysicsWorld;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity;
import com.dawnduskterminal.modules.creature.entity.GhastEliteEntity;
import com.dawnduskterminal.modules.creature.entity.GhastFruityEntity;
import com.dawnduskterminal.modules.creature.entity.GhayelliupiterEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import com.dawnduskterminal.modules.creature.entity.StringEntity;
import com.dawnduskterminal.modules.creature.entity.TowerGhastEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

public final class DeathRagdoll {
    private static class Compatibility {
        private static final boolean ENABLED = ModList.get().getMods().stream().noneMatch(mod -> {
            String id = mod.getModId();
            return id.contains("ragdoll") || id.equals("physicsmod") || id.equals("physics_mod");
        });
    }

    private static final Map<Mob, DeathRagdoll> bodies = new IdentityHashMap<>();
    private static final Map<Mob, Mode> routes = new IdentityHashMap<>();
    private static final Map<Level, PhysicsWorld> worlds = new IdentityHashMap<>();
    static final int LIFETIME = 200;
    private static final double INPUT_CORPSE_RANGE = 2.0;
    private static final double CORPSE_MATCH_RANGE = 32.0;
    final Island island;
    private final RagdollRig rig;
    final PhysicsWorld world;
    private final double height, rootY;
    private final float yaw;
    private boolean receivedPoof;
    private boolean sawDeath;
    private int age;
    private float partial;
    private AnimatedGeoModel skeleton;
    private final Quaternionf[] previous;
    private final int[] parents;
    private Vec3 last;
    private final Vec3[] nodes;

    DeathRagdoll(PhysicsWorld world, RagdollRig rig, double height, float yaw, Vec3 origin, Vec3 velocity) {
        this.world = world;
        this.rig = rig;
        this.yaw = yaw;
        this.height = height;
        rootY = rig.parts.getFirst().y;
        island = world.add(rig.spawn(origin, velocity, yaw));
        previous = new Quaternionf[island.bodies.length];
        parents = new int[previous.length];
        if (!rig.ring) for (int i = 1; i < parents.length; i++) parents[i] = rig.parts.indexOf(island.joints[i - 1].a);
        for (int i = 0; i < previous.length; i++) previous[i] = new Quaternionf();
        nodes = rig.ring ? new Vec3[previous.length] : null;
        snapshot();
    }

    private static PhysicsWorld createWorld(Level level) {
        PhysicsWorld world = new PhysicsWorld();
        world.colliders = (x, y, z, a, b, c, out) -> {
            for (var shape : level.getBlockCollisions(null, new AABB(x, y, z, a, b, c))) {
                shape.forAllBoxes((x0, y0, z0, x1, y1, z1) -> out.add(x0, y0, z0, x1, y1, z1, .8, 0));
            }
        };
        return world;
    }

    private static DeathRagdoll create(Mob mob, Vec3 origin, Vec3 velocity) {
        double h = mob.getBbHeight();
        RagdollRig rig = switch (mob) {
            case StringEntity string -> RagdollRig.string(string.isLargeVariant(), string.getRenderScale());
            case TowerGhastEntity tower -> RagdollRig.humanoid(h, false, true).floating();
            case GhayelliupiterEntity mother -> RagdollRig.carrier(h);
            case GhastEliteEntity elite -> RagdollRig.ghast(true, h);
            case GhastFruityEntity fruity -> RagdollRig.ghast(false, h);
            default -> RagdollRig.humanoid(h, mob instanceof ForestRangerEntity, mob instanceof ForestRangerEntity);
        };
        return new DeathRagdoll(
                worlds.computeIfAbsent(mob.level(), DeathRagdoll::createWorld), rig, h, mob.yBodyRot, origin, velocity);
    }

    public static void onLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide || !(event.getEntity() instanceof Mob mob)) return;
        routes.remove(mob);
        DeathRagdoll body = bodies.get(mob);
        if (body != null && !body.receivedPoof) {
            bodies.remove(mob);
            body.world.remove(body.island);
        }
    }

    public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        routes.keySet().removeIf(m -> m.level() == event.getLevel());
        bodies.keySet().removeIf(m -> m.level() == event.getLevel());
        worlds.remove(event.getLevel());
    }

    public static void start(Mob mob, Vec3 origin, Vec3 velocity, Mode mode) {
        if (!RagdollPhysicsWorld.supported(mob)) return;
        DeathRagdoll old = bodies.remove(mob);
        if (old != null) old.world.remove(old.island);
        routes.put(mob, mode);
        if (mode == Mode.CLIENT && Compatibility.ENABLED) {
            DeathRagdoll body = create(mob, origin, velocity);
            body.sawDeath = mob.isDeadOrDying();
            bodies.put(mob, body);
        }
    }

    static boolean serverCorpse(Mob mob) {
        return routes.get(mob) == Mode.SERVER;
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

    static boolean hasServerCorpse(Mob mob, double range) {
        return hasServerCorpse(mob, range, pose -> true);
    }

    // 原实体隐藏、白烟抑制与晚加入观察者共用按来源 UUID 匹配实际尸体的判定。
    static boolean hasServerCorpse(Mob mob, double range, Predicate<Frame> filter) {
        return !mob.level()
                .getEntitiesOfClass(
                        RagdollCorpseEntity.class, mob.getBoundingBox().inflate(range), corpse -> {
                            Frame pose = corpse.currentPose();
                            return matchesCorpse(pose, mob.getUUID()) && filter.test(pose);
                        })
                .isEmpty();
    }

    // 晚于死亡开始追踪的客户端仍可依据实际收到的尸体替换原实体。
    static boolean mayReplaceOriginal(Mob mob) {
        return routes.getOrDefault(mob, Mode.SERVER) == Mode.SERVER;
    }

    public static boolean active(Mob mob) {
        return bodies.containsKey(mob) && (mob.isDeadOrDying() || mob.isRemoved());
    }

    public static boolean deferPoof(Mob mob) {
        if (serverCorpse(mob) || hasServerCorpse(mob, CORPSE_MATCH_RANGE)) return true;
        if (!active(mob)) return false;
        bodyFor(mob).receivedPoof = true;
        return true;
    }

    void snapshot() {
        last = center();
        if (nodes != null) for (int i = 0; i < nodes.length; i++) nodes[i] = position(i);
        for (int i = 0; i < previous.length; i++) read(i, previous[i]);
    }

    private Quaternionf read(int i, Quaternionf q) {
        Body b = island.bodies[i];
        return q.set((float) b.qx, (float) b.qy, (float) b.qz, (float) b.qw);
    }

    static void advance(PhysicsWorld world) {
        for (int i = 0; i < 3; i++) world.step();
    }

    boolean expired() {
        return ++age >= (rig.floating && !island.asleep ? LIFETIME * 3 : LIFETIME) || island.failed;
    }

    public static void tick(LevelTickEvent.Post event) {
        Level level = event.getLevel();
        if (!level.isClientSide) return;
        PhysicsWorld world = worlds.get(level);
        if (world == null || world.size() == 0) return;
        world.worldStamp++;
        for (DeathRagdoll body : bodies.values()) {
            if (body.world != world) continue;
            body.snapshot();
            if (body.island.asleep && body.age % 5 == 0 && world.worldChanged(body.island)) body.island.wake();
        }
        advance(world);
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
                world.remove(body.island);
                continue;
            }
            if (body.rig.floating && !body.island.asleep && !body.island.failed) {
                Body head = body.island.bodies[0];
                for (int i = 0; i < Math.ceil(head.hx); i++) {
                    var random = level.random;
                    level.addParticle(
                            DustParticleOptions.REDSTONE,
                            head.x + (random.nextDouble() - .5) * head.hx * 1.6,
                            head.y + head.hy * .65,
                            head.z + (random.nextDouble() - .5) * head.hz * 1.6,
                            -head.vx * .01,
                            .06,
                            -head.vz * .01);
                }
            }
            if (!body.expired()) continue;
            it.remove();
            world.remove(body.island);
            if (body.island.failed) continue;
            var random = level.random;
            for (int i = 0; i < 20; i++) {
                Body b = body.island.bodies[random.nextInt(body.island.bodies.length)];
                level.addParticle(
                        ParticleTypes.POOF,
                        b.x + random.nextGaussian() * b.hx * .5,
                        b.y + random.nextDouble() * b.hy,
                        b.z + random.nextGaussian() * b.hz * .5,
                        random.nextGaussian() * .02,
                        random.nextGaussian() * .02,
                        random.nextGaussian() * .02);
            }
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
        Body b = island.bodies[i];
        return new Vec3(b.x, b.y, b.z);
    }

    Vec3 center() {
        if (nodes != null) {
            Vec3 sum = Vec3.ZERO;
            for (int i = 0; i < nodes.length; i++) sum = sum.add(position(i));
            return sum.scale(1.0 / nodes.length);
        }
        Body b = island.bodies[0];
        return new Vec3(b.x, b.y, b.z);
    }

    private static DeathRagdoll bodyFor(Mob mob) {
        return bodies.get(mob);
    }

    public static AnimatedGeoModel modelFor(Mob mob, AnimatedGeoModel live) {
        return bodyFor(mob).skeleton(live);
    }

    AnimatedGeoModel skeleton(AnimatedGeoModel source) {
        if (skeleton == null || skeleton.geoModel() != source.geoModel()) {
            skeleton = new AnimatedGeoModel(source.geoModel());
            for (var bone : skeleton.bones().values()) {
                var original = source.bones().get(bone.getName());
                bone.setHidden(original.isHidden(), original.childBonesAreHiddenToo());
                bone.setCubesHidden(original.cubesAreHidden());
                bone.setScale(original.getScale());
            }
        }
        return skeleton;
    }

    public static DeathRagdoll pose(Mob mob, float fraction) {
        DeathRagdoll body = bodyFor(mob);
        body.partial = fraction;
        return body;
    }

    private Quaternionf rotation(int index) {
        return new Quaternionf(previous[index]).slerp(read(index, new Quaternionf()), partial);
    }

    public void transform(Mob mob, PoseStack stack) {
        transform(mob.getPosition(partial), stack, partial);
    }

    void transform(Vec3 origin, PoseStack stack, float fraction) {
        partial = fraction;
        Vec3 offset = last.lerp(center(), fraction).subtract(origin);
        stack.translate(offset.x, offset.y, offset.z);
        if (nodes != null) return;
        stack.mulPose(rotation(0));
        stack.translate(0, -rootY, 0);
    }

    private Vector3f local(int index) {
        int parent = parents[index];
        return rotation(parent).invert().mul(rotation(index)).getEulerAnglesZYX(new Vector3f());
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
        for (var bone : model.bones().values()) {
            String name = bone.getName().toLowerCase(Locale.ROOT).replace("_", "");
            if (name.startsWith("armor")) continue;
            Integer index = rig.names.get(name);
            if (index == null || index == 0) continue;
            saved.put(bone, bone.getRotation());
            Vector3f angles = local(index);
            bone.setRotation(angles.x, angles.y, angles.z);
        }
        return () -> saved.forEach(AnimatedGeoBone::setRotation);
    }
}
