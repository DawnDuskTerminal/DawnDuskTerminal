package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class DeathRagdoll {
    private static class Compatibility {
        private static final String CONFLICT = ModList.get().getMods().stream()
                .map(mod -> mod.getModId())
                .filter(DeathRagdoll::conflicts)
                .findFirst()
                .orElse(null);
    }

    private static final Map<Mob, DeathRagdoll> bodies = new IdentityHashMap<>();
    private static final Set<Mob> deaths = Collections.newSetFromMap(new IdentityHashMap<>());
    private ZombieGear gear;
    private Map<EquipmentSlot, ItemStack> hands = Map.of();

    public static ItemStack heldItem(Mob mob, EquipmentSlot slot) {
        if (active(mob)) {
            var item = bodyFor(mob).hands.get(slot);
            if (item != null) return item;
        }
        return mob.getItemBySlot(slot);
    }

    ZombieGear gear() {
        return gear;
    }

    static boolean conflicts(String id) {
        return id.contains("ragdoll") || id.equals("physicsmod") || id.equals("physics_mod");
    }

    private static final Map<Level, LocalRagdollScene> worlds = new IdentityHashMap<>();
    static final int LIFETIME = 200;
    private static final int FLOATING_LIFETIME = 600;
    final LocalRagdollScene.LocalPose pose;
    private final RagdollRig rig;
    final LocalRagdollScene world;
    private final double height, rootY;
    private final float yaw;
    private boolean receivedPoof;
    private int age;
    private float partial;
    private RangerPoseHistory.LocalSample transition;
    private float blend;
    // 仅在首次绘制遗体时尝试接收活体姿态，避免后续帧重新开始过渡。
    private boolean firstRender = true;
    private AnimatedGeoModel skeleton;
    private final Quaternionf[] previous;
    // 裁剪范围须合并模拟前后的包围盒，以覆盖绘制时的插值位置。
    private AABB previousBounds;
    private Vec3 last;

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
        snapshot();
    }

    private static LocalRagdollScene createWorld(Level level) {
        return new FrostfleeeScene((bounds, out) -> {
            for (var shape : level.getBlockCollisions(null, bounds)) {
                shape.forAllBoxes((x0, y0, z0, x1, y1, z1) -> out.accept(new AABB(x0, y0, z0, x1, y1, z1)));
            }
        });
    }

    public static void onLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide || !(event.getEntity() instanceof Mob mob)) return;
        deaths.remove(mob);
        DeathRagdoll body = bodies.get(mob);
        if (body != null && !body.receivedPoof) release(mob);
    }

    private static void release(Mob mob) {
        var body = bodies.remove(mob);
        if (body == null) return;
        try {
            body.pose.close();
            if (body.world.empty()) close(mob.level());
        } catch (RuntimeException | LinkageError failure) {
            DawnDuskTerminal.LOGGER.error("客户端世界 {} 的遗体释放失败。", mob.level().dimension(), failure);
            close(mob.level());
        }
    }

    public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        deaths.removeIf(m -> m.level() == event.getLevel());
        close((Level) event.getLevel());
    }

    private static void close(Level level) {
        var scene = worlds.remove(level);
        if (scene == null) return;
        bodies.values().removeIf(body -> body.world == scene);
        try {
            scene.close();
        } catch (RuntimeException | LinkageError failure) {
            DawnDuskTerminal.LOGGER.error("客户端世界 {} 的死亡模拟场景释放失败。", level.dimension(), failure);
        }
    }

    // 客户端收到死亡事件或同步生命值后，在原版推进死亡计时之前读取运动与装备。
    public static void beforeTick(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Mob mob && mob.level().isClientSide) observe(mob);
    }

    // 试放失败或模拟结束后仍须记住本次死亡，直至复活或移除。
    static <T> boolean deathStateChanged(Set<T> observed, T entity, boolean dying) {
        return dying ? observed.add(entity) : observed.remove(entity);
    }

    private static void observe(Mob mob) {
        if (mob.isRemoved()) return;
        boolean dying = mob.isDeadOrDying();
        if (!deathStateChanged(deaths, mob, dying)) return;
        if (!dying) {
            release(mob);
            return;
        }
        if (Compatibility.CONFLICT != null) return;
        Level level = mob.level();
        Vec3 origin = mob.position(), velocity = mob.getDeltaMovement();
        try {
            var kind = RagdollKind.of(mob);
            if (kind == null) return;
            if (kind.standardZombie() && !ZombieRagdollRenderer.ready()) return;
            if (!Double.isFinite(origin.lengthSqr())
                    || !Double.isFinite(velocity.lengthSqr())
                    || !Float.isFinite(mob.yBodyRot)) {
                throw new IllegalArgumentException("Nonfinite death motion");
            }
            var world = worlds.computeIfAbsent(level, DeathRagdoll::createWorld);
            try {
                DeathRagdoll body = new DeathRagdoll(
                        world, RagdollRig.forMob(mob, kind), mob.getBbHeight(), mob.yBodyRot, origin, velocity);
                if (kind.standardZombie()) body.gear = ZombieGear.capture(mob);
                if (RangerPoseHistory.rangerRig(kind) != null) {
                    // 掉落装备后的槽位同步不得清除遗体的持物。
                    body.hands = Map.of(
                            EquipmentSlot.MAINHAND, mob.getMainHandItem().copy(),
                            EquipmentSlot.OFFHAND, mob.getOffhandItem().copy());
                    RangerPoseHistory.observeDeath(mob);
                }
                bodies.put(mob, body);
            } catch (LocalPlacement.Occupied rejected) {
                if (world.empty()) close(level);
            } catch (RuntimeException | LinkageError failure) {
                close(level);
                throw failure;
            }
        } catch (RuntimeException | LinkageError failure) {
            DawnDuskTerminal.LOGGER.error("客户端世界 {} 的死亡模拟启动失败。", level.dimension(), failure);
        }
    }

    public static boolean active(Mob mob) {
        return bodies.containsKey(mob) && (mob.isDeadOrDying() || mob.isRemoved());
    }

    public static boolean deferPoof(Mob mob) {
        // 死亡与白烟事件可能在同一客户端刻内到达，期间没有实体刻。
        observe(mob);
        if (!active(mob)) return false;
        bodyFor(mob).receivedPoof = true;
        return true;
    }

    void snapshot() {
        last = center();
        previousBounds = pose.renderBounds(last, height);
        for (int i = 0; i < previous.length; i++) previous[i].set(pose.rotation(i));
    }

    boolean expired() {
        if (pose.failed()) return true;
        return ++age >= (rig.floating && !pose.sleeping() ? FLOATING_LIFETIME : LIFETIME);
    }

    public static void tick(LevelTickEvent.Post event) {
        Level level = event.getLevel();
        if (!level.isClientSide) return;
        var world = worlds.get(level);
        if (world == null) return;
        try {
            tickScene(level, world);
            if (world.empty()) close(level);
        } catch (RuntimeException | LinkageError failure) {
            DawnDuskTerminal.LOGGER.error("客户端世界 {} 的死亡模拟求解失败。", level.dimension(), failure);
            close(level);
        }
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
            if (body.rig.floating && !body.pose.failed() && !body.pose.sleeping()) {
                Vec3 head = body.position(0);
                floatingParticles(level, head, head.subtract(body.last), body.rig.parts.getFirst().half);
            }
            if (!body.expired()) continue;
            it.remove();
            if (body.pose.failed()) {
                DawnDuskTerminal.LOGGER.error(
                        "客户端世界 {} 的 {} 姿态无效：{}。",
                        level.dimension(),
                        world.getClass().getSimpleName(),
                        mob.getUUID());
                body.pose.close();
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
            body.pose.close();
        }
    }

    private static void floatingParticles(Level level, Vec3 center, Vec3 movement, Vec3 half) {
        if (movement.lengthSqr() == 0) return;
        for (int i = 0; i < Math.ceil(half.x); i++) {
            level.addParticle(
                    DustParticleOptions.REDSTONE,
                    center.x + (level.random.nextDouble() - .5) * half.x * 1.6,
                    center.y + half.y * .65,
                    center.z + (level.random.nextDouble() - .5) * half.z * 1.6,
                    -movement.x * .2,
                    .06,
                    -movement.z * .2);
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
            if (!event.getFrustum().isVisible(body.renderBounds(center))) continue;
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

    AABB renderBounds(Vec3 center) {
        return previousBounds.minmax(pose.renderBounds(center, height));
    }

    private Vec3 position(int i) {
        return pose.position(i);
    }

    Vec3 center() {
        return position(0);
    }

    private static DeathRagdoll bodyFor(Mob mob) {
        return bodies.get(mob);
    }

    public static AnimatedGeoModel modelFor(Mob mob, AnimatedGeoModel live, @Nullable YsmModel binding) {
        return bodyFor(mob).skeleton(live, binding);
    }

    AnimatedGeoModel skeleton(AnimatedGeoModel source, @Nullable YsmModel binding) {
        if (skeleton == null || skeleton.geoModel() != source.geoModel()) {
            skeleton = CorpseModels.local(source, binding);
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

    RangerPoseHistory.LocalSample localSample(RangerPoseHistory history, int appearance, long now) {
        if (history.rejectLocal(appearance, center(), now)) return null;
        var targets = new Quaternionf[previous.length];
        for (int i = 0; i < targets.length; i++) targets[i] = physicsRotation(i);
        return history.local(rig, targets, now);
    }

    private Quaternionf rotation(int index) {
        Quaternionf target = physicsRotation(index);
        return transition == null ? target : transition.rotations()[index].blend(target, blend);
    }

    public void transform(Mob mob, PoseStack stack) {
        if (firstRender) {
            firstRender = false;
            if (RangerPoseHistory.rangerRig(mob) != null) {
                var history = RangerPoseHistory.takeLive(mob.getUUID());
                if (history != null)
                    transition = localSample(history, RangerPoseHistory.appearance(mob), Util.getMillis());
            }
        } else if (transition != null) {
            updateTransition(transition, Util.getMillis());
        }
        transform(mob.getPosition(partial), stack, partial);
    }

    void updateTransition(RangerPoseHistory.LocalSample sample, long now) {
        blend = sample.alpha(now);
        transition = blend >= 1 ? null : sample;
    }

    void transform(Vec3 origin, PoseStack stack, float fraction) {
        partial = fraction;
        Vec3 root = last.lerp(center(), fraction);
        if (transition != null) root = transition.root().lerp(root, blend);
        Vec3 offset = root.subtract(origin);
        stack.translate(offset.x, offset.y, offset.z);
        stack.mulPose(rotation(0));
        // 模型随后会独立上移，实体比例仅作用于模型和手部挂点，不改变该偏移量。
        float scale = rig.entityScale;
        stack.translate(0, -rootY + (1 - scale) * RangerPoseHistory.RENDER_OFFSET_Y, 0);
        if (scale != 1) stack.scale(scale, scale, scale);
    }

    private Vector3f local(int index) {
        int parent = rig.joints.get(index - 1).a.index;
        return RagdollRotation.localAngles(rotation(parent).invert().mul(rotation(index)));
    }

    public void apply(HumanoidModel<?> model) {
        var parts = List.of(model.head, model.leftArm, model.leftLeg, model.rightArm, model.rightLeg);
        for (int i = 0; i < parts.size(); i++) {
            Vector3f r = local(i + 1);
            parts.get(i).setRotation(-r.x, -r.y, r.z);
        }
        model.hat.copyFrom(model.head);
    }

    public Runnable apply(AnimatedGeoModel model) {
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
