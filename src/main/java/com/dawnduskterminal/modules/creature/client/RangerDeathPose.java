package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.util.RenderUtils;
import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity;
import com.dawnduskterminal.modules.creature.entity.GoblinKnightEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend.Kind;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.registry.ModAttachments;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** 仅在观察者本地交接姿态，不改写实体同步数据。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID, value = Dist.CLIENT)
public final class RangerDeathPose {
    private static final RagdollSkeleton SKELETON = RagdollSkeleton.FOREST_RANGER;
    private static final int SEGMENTS = SKELETON.size();
    private static final float RENDER_OFFSET_Y = 0.01F;
    private static final float BLEND_MILLIS = 120.0F;
    private static final Map<UUID, RangerDeathPose> LIVE = new WeakHashMap<>();
    private static final Map<RagdollCorpseEntity, RangerDeathPose> ACTIVE = new WeakHashMap<>();
    private final AnimatedGeoModel model;
    private final Matrix4f[] inverseBind = new Matrix4f[SEGMENTS];
    private final PoseStack stack = new PoseStack();
    private final RagdollSkeleton skeleton;
    private Sample latest;
    private Sample spare;
    private long deathSeen = -1;
    private long started;
    private RotationArc[] arcs;

    RangerDeathPose(AnimatedGeoModel model, RagdollSkeleton skeleton) {
        this.model = model;
        this.skeleton = skeleton;
        latest = new Sample(model, skeleton);
        spare = new Sample(model, skeleton);
        AnimatedGeoModel bind = new AnimatedGeoModel(model.geoModel());
        for (int index = 0; index < SEGMENTS; index++) {
            String name = boneName(SKELETON.segment(index));
            if (bind.bones().containsKey(name)) {
                inverseBind[index] = new Matrix4f(transform(bind, name)).invert();
            }
        }
    }

    private static String boneName(Segment segment) {
        if (segment == Segment.TORSO) return "UpperBody";
        if (segment == Segment.HEAD) return "Head";
        return SKELETON.bone(segment).bone();
    }

    private Matrix4f transform(AnimatedGeoModel source, String name) {
        AnimatedGeoBone bone = source.bones().get(name);
        var parent = bone.geoBone().parent();
        if (parent == null) {
            stack.setIdentity();
        } else {
            transform(source, parent.name());
        }
        RenderUtils.prepMatrixForBone(stack, bone);
        return stack.last().pose();
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            LIVE.clear();
            ACTIVE.clear();
        }
    }

    static boolean usesRig(Mob mob) {
        Kind kind = Kind.of(mob);
        return kind != null && kind.serverSkeleton().rangerRig();
    }

    private static int appearance(Mob mob) {
        if (mob instanceof GoblinKnightEntity knight)
            return knight.getAppearance().ordinal();
        return mob instanceof ForestRangerEntity ranger ? ranger.getAppearance().ordinal() : 0;
    }

    @SubscribeEvent
    public static void capture(RenderLivingEvent.Post<?, ?> event) {
        if (!(event.getEntity() instanceof Mob ranger)
                || !usesRig(ranger)
                || !ranger.isAlive()
                || ranger.isPassenger()
                || ranger.isSleeping()
                || ranger.isAutoSpinAttack()
                || Minecraft.getInstance().player == null
                || ranger.isInvisibleTo(Minecraft.getInstance().player)) {
            return;
        }
        var state = ranger.getExistingDataOrNull(ModAttachments.CLIENT_ANIMATION.get());
        if (state == null || !(state.animation() instanceof YsmAnimatable<?> animation)) {
            return;
        }
        if (animation.overridden()) {
            LIVE.remove(ranger.getUUID());
            return;
        }
        AnimatedGeoModel model = animation.getCurrentModel();
        if (model == null) {
            return;
        }
        RangerDeathPose history = LIVE.get(ranger.getUUID());
        if (history == null || history.model != model) {
            history = new RangerDeathPose(model, Kind.of(ranger).serverSkeleton());
            LIVE.put(ranger.getUUID(), history);
        }
        float partialTick = event.getPartialTick();
        float yaw = Mth.rotLerp(partialTick, ranger.yBodyRotO, ranger.yBodyRot);
        boolean sampled = history.sample(ranger.getPosition(partialTick), yaw, appearance(ranger), Util.getMillis());
        if (animation instanceof ForestRangerRenderer.Animatable animatable) animatable.sampled = sampled;
        if (animation instanceof GoblinKnightRenderer.Animatable animatable) animatable.sampled = sampled;
    }

    boolean sample(Vec3 origin, float yaw, int appearance, long now) {
        Quaternionf facing = spare.facing.rotationY((180 - yaw) * Mth.DEG_TO_RAD);
        for (int i = 0; i < SEGMENTS; i++) {
            Segment segment = SKELETON.segment(i);
            if (inverseBind[i] == null) {
                return false;
            }
            // 尸体渲染器会重新应用绑定矩阵，因此只保留活体相对于绑定姿势的变化。
            Matrix4f delta = transform(model, boneName(segment)).mul(inverseBind[i]);
            if (!delta.isFinite() || !(delta.determinant3x3() > 0.0001F)) {
                return false;
            }
            float scale = RangerCorpseRenderer.bindScale(skeleton);
            RagdollSkeleton.Bone bind = skeleton.bone(i);
            Vector3f center = spare.centers[i].set(bind.x(), bind.y(), bind.z()).div(scale);
            delta.transformPosition(center)
                    .mul(scale)
                    .add(0, RENDER_OFFSET_Y, 0)
                    .rotate(facing);
            delta.getUnnormalizedRotation(spare.rotations[i]).premul(facing).normalize();
            if (!center.isFinite() || !spare.rotations[i].isFinite()) {
                return false;
            }
        }
        for (var bone : spare.details.values()) {
            if (!bone.capture()) return false;
        }
        deathSeen = -1;
        spare.origin = origin;
        spare.time = now;
        spare.appearance = appearance;
        Sample previous = latest;
        latest = spare;
        spare = previous;
        return true;
    }

    // 仅保留首次观察到死亡时仍有效的样本。等待姿态期间仍由原渲染器绘制实体与装备。
    static void observeDeath(Mob ranger) {
        RangerDeathPose history = LIVE.get(ranger.getUUID());
        if (history != null) history.observeDeath(Util.getMillis(), appearance(ranger));
    }

    void observeDeath(long now, int appearance) {
        if (deathSeen < 0 && fresh(now, appearance)) deathSeen = now;
    }

    static boolean hold(Mob ranger, AnimatedGeoModel current, float partialTick, PoseStack stack) {
        RangerDeathPose history = LIVE.get(ranger.getUUID());
        return history != null
                && history.hold(current, ranger.getPosition(partialTick), appearance(ranger), Util.getMillis(), stack);
    }

    boolean hold(AnimatedGeoModel current, Vec3 position, int appearance, long now, PoseStack stack) {
        if (current != model || deathSeen < 0 || !fresh(now, appearance) || latest.origin.distanceToSqr(position) > 9) {
            return false;
        }
        // 模型保留活体末帧的骨骼变换，此处只还原实体的插值位置和朝向，不消费交接样本。
        Vec3 offset = latest.origin.subtract(position);
        stack.translate(offset.x, offset.y, offset.z);
        stack.mulPose(latest.facing);
        return true;
    }

    private boolean fresh(long now, int appearance) {
        return latest.origin != null
                && latest.appearance == appearance
                && (deathSeen < 0 ? now - latest.time <= 100 : now - deathSeen <= 150);
    }

    static final class RotationArc {
        private final Quaternionf from;
        private final Quaternionf previous;

        RotationArc(Quaternionf from, Quaternionfc target) {
            this.from = new Quaternionf(from);
            previous = align(from, target);
        }

        // 恰好相差半周时，按首个非零分量定向，使 q 与 -q 选取相同的路径。
        private static boolean negative(Quaternionf q) {
            if (q.w != 0) return q.w < 0;
            if (q.x != 0) return q.x < 0;
            if (q.y != 0) return q.y < 0;
            return q.z < 0;
        }

        private static Quaternionf align(Quaternionf reference, Quaternionfc target) {
            var result = new Quaternionf(target);
            float dot = reference.dot(result);
            if (dot < 0 || (dot == 0 && negative(reference) != negative(result))) result.mul(-1);
            return result;
        }

        Quaternionf blend(Quaternionfc target, float alpha) {
            if (alpha <= 0) return new Quaternionf(from);
            if (alpha >= 1) return new Quaternionf(target);
            // 首帧选定弧向后，按上一帧的目标连续定向。实时目标自身也可能转过半周。
            var to = align(previous, target);
            previous.set(to);
            if (from.dot(to) > 1e-6f) return from.slerp(to, alpha, to);
            // JOML 会自行翻转长弧。用有向中点分成两段短弧，半周附近也不依赖点积的舍入方向。
            var middle = new Quaternionf(from).add(to);
            if (middle.lengthSquared() < 1e-8f) return from.slerp(to, alpha, to);
            middle.normalize();
            return alpha <= .5f ? from.slerp(middle, 2 * alpha, to) : middle.slerp(to, 2 * alpha - 1, to);
        }
    }

    record LocalSample(
            Vec3 root, RotationArc[] rotations, Vector3f[] hipOffsets, Map<String, BonePose> details, long started) {
        private static final String[] HANDS = {"LeftHand", "RightHand", "LeftHandLocator", "RightHandLocator"};

        float alpha(long now) {
            return Mth.clamp((now - started) / BLEND_MILLIS, 0, 1);
        }

        void applyHands(AnimatedGeoModel model, float alpha) {
            if (details.isEmpty()) return;
            // 头部已由主段接管。手腕与挂点只写入各自的局部变换，由渲染器沿骨骼链合成一次。
            for (String name : HANDS) {
                var pose = details.get(name);
                var bone = model.bones().get(name);
                if (bone != null && bone.geoBone() == pose.bone.geoBone()) pose.applyLocal(bone, alpha);
            }
        }
    }

    static LocalSample local(Mob ranger, RagdollRig rig, DeathRagdoll body) {
        RangerDeathPose history = LIVE.remove(ranger.getUUID());
        return history == null ? null : history.local(appearance(ranger), rig, body, Util.getMillis());
    }

    LocalSample local(int appearance, RagdollRig rig, DeathRagdoll body, long now) {
        if (!fresh(now, appearance)) return null;
        Sample from = latest;
        if (from.origin.distanceToSqr(body.center()) > 9) return null;
        // 本地骨架的左右肢体排列不同，且刚体旋转包含绑定姿态中的肩部外展角。
        RotationArc[] rotations = new RotationArc[SEGMENTS];
        Vector3f[] hipOffsets = new Vector3f[SEGMENTS];
        for (int i = 0; i < SEGMENTS; i++) {
            Segment segment = SKELETON.segment(i);
            String name = segment == Segment.TORSO ? "body" : boneName(segment).toLowerCase(Locale.ROOT);
            int index = rig.names.get(name);
            var start = new Quaternionf(from.rotations[i]).mul(new Quaternionf(rig.parts.get(index).local));
            rotations[index] = body.rotationArc(index, start);
            if (!skeleton.floatingHumanoid() && (segment == Segment.LEFT_THIGH || segment == Segment.RIGHT_THIGH)) {
                hipOffsets[index] = hipOffset(i);
            }
        }
        Vec3 rootOffset = localRoot(skeleton, from.centers[0], rotations[0].from, rig.parts.getFirst().y);
        return new LocalSample(from.origin.add(rootOffset), rotations, hipOffsets, from.details, now);
    }

    // 活体的下身不随 UpperBody 转动。先从大腿中心还原髋部，再换算为躯干局部的骨骼平移。
    private Vector3f hipOffset(int index) {
        var thigh = skeleton.bone(index);
        var torso = skeleton.bone(0);
        float unit = RangerCorpseRenderer.bindScale(skeleton) / 16;
        var pivot = new Vector3f(model.bones().get(thigh.bone()).geoBone().pivot()).mul(unit);
        return new Vector3f(pivot)
                .sub(thigh.x(), thigh.y(), thigh.z())
                .rotate(latest.rotations[index])
                .add(latest.centers[index])
                .sub(latest.centers[0])
                .rotate(new Quaternionf(latest.rotations[0]).conjugate())
                .add(torso.x(), torso.y(), torso.z())
                .sub(pivot)
                .div(unit)
                .mul(-1, 1, 1);
    }

    static Vec3 localRoot(Vector3f center, Quaternionf rotation, double rootY) {
        return localRoot(SKELETON, center, rotation, rootY);
    }

    private static Vec3 localRoot(RagdollSkeleton skeleton, Vector3f center, Quaternionf rotation, double rootY) {
        // 同步段绕绑定中心绘制，本地模型则从刚体中心回退 rootY，再由活体渲染器上移。
        var bind = skeleton.bone(Segment.TORSO);
        var offset = new Vector3f(-bind.x(), (float) rootY - RENDER_OFFSET_Y - bind.y(), -bind.z());
        return new Vec3(offset.rotate(rotation).add(center));
    }

    // 游侠与哥布林骑士的手腕、挂点、MHead 和 Head 均以零旋转、单位缩放绑定。
    private static final class BonePose {
        final AnimatedGeoBone bone;
        final Vector3f position = new Vector3f();
        final Quaternionf rotation = new Quaternionf();
        final Vector3f scale = new Vector3f();

        BonePose(AnimatedGeoBone bone) {
            this.bone = bone;
        }

        boolean capture() {
            position.set(-bone.getPositionX(), bone.getPositionY(), bone.getPositionZ())
                    .div(16);
            rotation.rotationZYX(bone.getRotationZ(), bone.getRotationY(), bone.getRotationX());
            scale.set(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ());
            return position.isFinite() && rotation.isFinite() && scale.isFinite();
        }

        void applyLocal(AnimatedGeoBone target, float alpha) {
            var bind = target.geoBone().rotation();
            if (alpha >= 1) {
                target.setPosition(0, 0, 0);
                target.setRotation(bind.x, bind.y, bind.z);
                target.setScale(1, 1, 1);
                return;
            }
            float pixels = 16 * (1 - alpha);
            target.setPosition(-position.x * pixels, position.y * pixels, position.z * pixels);
            var angles = DeathRagdoll.localAngles(
                    new Quaternionf().rotationZYX(bind.z, bind.y, bind.x).slerp(rotation, 1 - alpha));
            target.setRotation(angles.x, angles.y, angles.z);
            target.setScale(Mth.lerp(alpha, scale.x, 1), Mth.lerp(alpha, scale.y, 1), Mth.lerp(alpha, scale.z, 1));
        }

        Matrix4f matrix(float alpha) {
            var pivot = new Vector3f(bone.geoBone().pivot()).div(16);
            return new Matrix4f()
                    .translate(new Vector3f(position).mul(1 - alpha))
                    .translate(pivot)
                    .rotate(new Quaternionf().slerp(rotation, 1 - alpha))
                    .scale(new Vector3f(1).lerp(scale, 1 - alpha))
                    .translate(pivot.negate());
        }
    }

    record ServerPose(Frame frame, Map<String, BonePose> details, float alpha) {
        ServerPose(Frame frame) {
            this(frame, Map.of(), 1);
        }

        boolean applyPiece(PoseStack stack, String name) {
            if (details.isEmpty()) return true;
            switch (name) {
                // 主段已经包含 Head 的完整视线角。仅在颈部网格撤销两级子骨的变换。
                case "AllHead" -> {
                    var head = details.get("MHead").matrix(alpha);
                    stack.mulPose(head.mul(details.get("Head").matrix(alpha)).invert());
                }
                case "LeftHand", "RightHand" -> {
                    var hand = details.get(name);
                    if (alpha == 0 && hand.scale.lengthSquared() == 0) return false;
                    stack.mulPose(hand.matrix(alpha));
                }
            }
            return true;
        }

        boolean applyLocator(PoseStack stack, AnimatedGeoBone locator) {
            if (details.isEmpty()) return true;
            var hand = details.get(locator.geoBone().parent().name());
            var item = details.get(locator.getName());
            if (hand == null || item == null) return true;
            if (alpha == 0 && (hand.scale.lengthSquared() == 0 || item.scale.lengthSquared() == 0)) return false;
            // 绑定挂点已平移至枢轴。退回前臂后按活体顺序应用手腕和挂点，再保留末端枢轴。
            RenderUtils.translateAwayFromPivotPoint(stack, locator);
            stack.mulPose(hand.matrix(alpha).mul(item.matrix(alpha)));
            RenderUtils.translateToPivotPoint(stack, locator);
            return true;
        }
    }

    static ServerPose blend(RagdollCorpseEntity corpse, Frame physics) {
        RangerDeathPose history = ACTIVE.get(corpse);
        if (history == null) history = LIVE.remove(physics.source());
        if (history == null) return new ServerPose(physics);
        var pose = history.serverPose(physics, Util.getMillis());
        if (pose.alpha() >= 1) ACTIVE.remove(corpse);
        else ACTIVE.put(corpse, history);
        return pose;
    }

    ServerPose serverPose(Frame physics, long now) {
        if (physics.skeleton() != skeleton || physics.appearance() != latest.appearance) return new ServerPose(physics);
        if (arcs == null) {
            if (!fresh(now, physics.appearance()) || physics.still() || latest.origin.distanceToSqr(physics.root()) > 9)
                return new ServerPose(physics);
            beginBlend(physics, now);
        }
        float alpha = (now - started) / BLEND_MILLIS;
        return alpha >= 1 ? new ServerPose(physics) : new ServerPose(blend(physics, alpha), latest.details, alpha);
    }

    void beginBlend(Frame physics, long now) {
        started = now;
        arcs = new RotationArc[SEGMENTS];
        for (int i = 0; i < SEGMENTS; i++) {
            arcs[i] = new RotationArc(
                    latest.rotations[i], physics.part(SKELETON.segment(i)).rotation());
        }
    }

    Frame blend(Frame physics, float alpha) {
        Sample from = latest;
        Vec3 origin = from.origin.subtract(physics.root());
        var parts = new ArrayList<Part>(SEGMENTS);
        for (int i = 0; i < SEGMENTS; i++) {
            Part to = physics.part(SKELETON.segment(i));
            Vector3f center = from.centers[i];
            parts.add(new Part(
                    Mth.lerp(alpha, (float) origin.x + center.x, to.x()),
                    Mth.lerp(alpha, (float) origin.y + center.y, to.y()),
                    Mth.lerp(alpha, (float) origin.z + center.z, to.z()),
                    arcs[i].blend(to.rotation(), alpha)));
        }
        return new Frame(
                physics.skeleton(), physics.root(), parts, physics.source(), physics.appearance(), physics.still());
    }

    private static final class Sample {
        final Map<String, BonePose> details = new HashMap<>();
        final Quaternionf facing = new Quaternionf();
        final Vector3f[] centers = new Vector3f[SEGMENTS];
        final Quaternionf[] rotations = new Quaternionf[SEGMENTS];
        Vec3 origin;
        long time;
        int appearance;

        Sample(AnimatedGeoModel model, RagdollSkeleton skeleton) {
            if (!skeleton.floatingHumanoid()) {
                for (String name :
                        List.of("MHead", "Head", "LeftHand", "RightHand", "LeftHandLocator", "RightHandLocator")) {
                    var bone = model.bones().get(name);
                    if (bone == null) {
                        details.clear();
                        break;
                    }
                    details.put(name, new BonePose(bone));
                }
            }
            for (int i = 0; i < SEGMENTS; i++) {
                centers[i] = new Vector3f();
                rotations[i] = new Quaternionf();
            }
        }
    }
}
