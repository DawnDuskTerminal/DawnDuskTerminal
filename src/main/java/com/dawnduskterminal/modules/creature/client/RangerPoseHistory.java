package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.util.RenderUtils;
import com.dawnduskterminal.modules.creature.client.RagdollSkeleton.Segment;
import com.dawnduskterminal.modules.creature.goblinknight.GoblinKnightEntity;
import com.dawnduskterminal.modules.creature.ranger.ForestRangerEntity;
import com.dawnduskterminal.modules.ysm.ForestRangerYsm;
import com.dawnduskterminal.modules.ysm.GoblinKnightYsm;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** 保存观察者本地的活体姿态，供本地布偶接管，不改写实体同步数据。 */
final class RangerPoseHistory {
    private static final RagdollSkeleton SKELETON = RagdollSkeleton.FOREST_RANGER;
    private static final int SEGMENTS = SKELETON.size();
    static final float RENDER_OFFSET_Y = 0.01F;
    private static final float BLEND_MILLIS = 120.0F;
    private static final Map<UUID, RangerPoseHistory> LIVE = new WeakHashMap<>();
    private final AnimatedGeoModel model;
    private final Matrix4f[] inverseBind = new Matrix4f[SEGMENTS];
    private final PoseStack stack = new PoseStack();
    private final RagdollSkeleton skeleton;
    // 先在备用样本中采集整套姿态，全部骨骼通过校验后才交换引用，避免采样中断破坏上一次有效姿态。
    private Sample latest;
    private Sample spare;
    private long deathSeen = -1;

    RangerPoseHistory(AnimatedGeoModel model, RagdollSkeleton skeleton) {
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

    private String boneName(Segment segment) {
        return skeleton.bone(segment).bone();
    }

    private float bindScale() {
        return skeleton == RagdollSkeleton.GOBLIN_KNIGHT ? GoblinKnightYsm.SCALE : ForestRangerYsm.MAIN.scale();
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

    static void clear() {
        LIVE.clear();
    }

    static RagdollSkeleton rangerRig(Mob mob) {
        return rangerRig(RagdollKind.of(mob));
    }

    static RagdollSkeleton rangerRig(RagdollKind kind) {
        if (kind == RagdollKind.FOREST_RANGER) return SKELETON;
        if (kind == RagdollKind.GOBLIN_KNIGHT) return RagdollSkeleton.GOBLIN_KNIGHT;
        if (kind == RagdollKind.TOWER_GHAST || kind == RagdollKind.TEST_GHAST_592) return RagdollSkeleton.TOWER_GHAST;
        return null;
    }

    static int appearance(Mob mob) {
        if (mob instanceof GoblinKnightEntity knight)
            return knight.getAppearance().ordinal();
        return mob instanceof ForestRangerEntity ranger ? ranger.getAppearance().ordinal() : 0;
    }

    static RangerPoseHistory live(UUID id, AnimatedGeoModel model, RagdollSkeleton skeleton) {
        RangerPoseHistory history = LIVE.get(id);
        if (history == null || history.model != model) {
            history = new RangerPoseHistory(model, skeleton);
            LIVE.put(id, history);
        }
        return history;
    }

    static RangerPoseHistory takeLive(UUID id) {
        return LIVE.remove(id);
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
            float scale = bindScale();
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

    // 仅保留首次观察到死亡时仍有效的样本。
    static void observeDeath(Mob ranger) {
        RangerPoseHistory history = LIVE.get(ranger.getUUID());
        if (history != null) history.observeDeath(Util.getMillis(), appearance(ranger));
    }

    void observeDeath(long now, int appearance) {
        if (deathSeen < 0 && fresh(now, appearance)) deathSeen = now;
    }

    private boolean fresh(long now, int appearance) {
        return latest.origin != null
                && latest.appearance == appearance
                && (deathSeen < 0 ? now - latest.time <= 100 : now - deathSeen <= 150);
    }

    record LocalSample(
            Vec3 root,
            RagdollRotation[] rotations,
            Vector3f[] hipOffsets,
            Map<String, BonePose> details,
            long started) {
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

    boolean rejectLocal(int appearance, Vec3 center, long now) {
        return !fresh(now, appearance) || latest.origin.distanceToSqr(center) > 9;
    }

    LocalSample local(RagdollRig rig, Quaternionf[] targets, long now) {
        Sample from = latest;
        // 本地骨架的左右肢体排列不同，且刚体旋转包含绑定姿态中的肩部外展角。
        RagdollRotation[] rotations = new RagdollRotation[SEGMENTS];
        Vector3f[] hipOffsets = new Vector3f[SEGMENTS];
        for (int i = 0; i < SEGMENTS; i++) {
            Segment segment = SKELETON.segment(i);
            String name = segment == Segment.TORSO ? "body" : boneName(segment).toLowerCase(Locale.ROOT);
            int index = rig.names.get(name);
            var start = new Quaternionf(from.rotations[i]).mul(new Quaternionf(rig.parts.get(index).local));
            rotations[index] = new RagdollRotation(start, targets[index]);
            if (skeleton != RagdollSkeleton.TOWER_GHAST
                    && (segment == Segment.LEFT_THIGH || segment == Segment.RIGHT_THIGH)) {
                hipOffsets[index] = hipOffset(i);
            }
        }
        float scale = rig.entityScale;
        var center = new Vector3f(from.centers[0]).mul(scale).add(0, (1 - scale) * RENDER_OFFSET_Y, 0);
        Vec3 rootOffset = localRoot(skeleton, center, rotations[0].from(), rig.parts.getFirst().y, scale);
        return new LocalSample(from.origin.add(rootOffset), rotations, hipOffsets, from.details, now);
    }

    // 活体的下身不随 UpperBody 转动。先从大腿中心还原髋部，再换算为躯干局部的骨骼平移。
    private Vector3f hipOffset(int index) {
        var thigh = skeleton.bone(index);
        var torso = skeleton.bone(0);
        float unit = bindScale() / 16;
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

    static Vec3 localRoot(Vector3f center, Quaternionfc rotation, double rootY) {
        return localRoot(SKELETON, center, rotation, rootY, 1);
    }

    private static Vec3 localRoot(
            RagdollSkeleton skeleton, Vector3f center, Quaternionfc rotation, double rootY, float scale) {
        // 本地模型从刚体中心回退 rootY，再由活体渲染器上移。
        var bind = skeleton.bone(Segment.TORSO);
        var offset =
                new Vector3f(-bind.x() * scale, (float) rootY - RENDER_OFFSET_Y - bind.y() * scale, -bind.z() * scale);
        return new Vec3(offset.rotate(rotation).add(center));
    }

    // 三种外观的手腕、挂点、MHead 和 Head 均以零旋转、单位缩放绑定。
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
            var angles = RagdollRotation.localAngles(
                    new Quaternionf().rotationZYX(bind.z, bind.y, bind.x).slerp(rotation, 1 - alpha));
            target.setRotation(angles.x, angles.y, angles.z);
            target.setScale(Mth.lerp(alpha, scale.x, 1), Mth.lerp(alpha, scale.y, 1), Mth.lerp(alpha, scale.z, 1));
        }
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
            if (skeleton != RagdollSkeleton.TOWER_GHAST) {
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
