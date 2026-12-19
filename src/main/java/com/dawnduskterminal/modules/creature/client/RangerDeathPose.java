package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.util.RenderUtils;
import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity;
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
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** 仅在观察者本地交接姿态，不改写实体同步数据。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID, value = Dist.CLIENT)
public final class RangerDeathPose {
    private static final RagdollSkeleton SKELETON = RagdollSkeleton.FOREST_RANGER;
    private static final int SEGMENTS = SKELETON.size();
    private static final Map<UUID, RangerDeathPose> LIVE = new WeakHashMap<>();
    private static final Map<RagdollCorpseEntity, RangerDeathPose> ACTIVE = new WeakHashMap<>();
    private final AnimatedGeoModel model;
    private final Matrix4f[] inverseBind = new Matrix4f[SEGMENTS];
    private final PoseStack stack = new PoseStack();
    private Sample latest = new Sample();
    private Sample spare = new Sample();
    private long deathSeen = -1;
    private long started;

    private RangerDeathPose(AnimatedGeoModel model) {
        this.model = model;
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
        AnimatedGeoModel model = animation.getCurrentModel();
        if (model == null) {
            return;
        }
        RangerDeathPose history = LIVE.get(ranger.getUUID());
        if (history == null || history.model != model) {
            history = new RangerDeathPose(model);
            LIVE.put(ranger.getUUID(), history);
        }
        history.sample(ranger, event.getPartialTick());
    }

    private void sample(Mob ranger, float partialTick) {
        float yaw = Mth.rotLerp(partialTick, ranger.yBodyRotO, ranger.yBodyRot);
        Quaternionf facing = new Quaternionf().rotationY((180 - yaw) * Mth.DEG_TO_RAD);
        for (int i = 0; i < SEGMENTS; i++) {
            Segment segment = SKELETON.segment(i);
            if (inverseBind[i] == null) {
                return;
            }
            // 尸体渲染器会重新应用绑定矩阵，因此只保留活体相对于绑定姿势的变化。
            Matrix4f delta = transform(model, boneName(segment)).mul(inverseBind[i]);
            if (!delta.isFinite() || !(delta.determinant3x3() > 0.0001F)) {
                return;
            }
            float scale = RangerCorpseRenderer.SCALE;
            RagdollSkeleton.Bone bind = SKELETON.bone(i);
            Vector3f center = spare.centers[i].set(bind.x(), bind.y(), bind.z()).div(scale);
            delta.transformPosition(center).mul(scale).add(0, 0.01F, 0).rotate(facing);
            delta.getUnnormalizedRotation(spare.rotations[i]).premul(facing).normalize();
            if (!center.isFinite() || !spare.rotations[i].isFinite()) {
                return;
            }
        }
        deathSeen = -1;
        spare.origin = ranger.getPosition(partialTick);
        spare.time = Util.getMillis();
        spare.appearance = appearance(ranger);
        Sample previous = latest;
        latest = spare;
        spare = previous;
    }

    // 仅保留首次观察到死亡时仍有效的样本。等待姿态期间仍由原渲染器绘制实体与装备。
    static void observeDeath(Mob ranger) {
        RangerDeathPose history = LIVE.get(ranger.getUUID());
        long now = Util.getMillis();
        if (history != null && history.deathSeen < 0 && history.fresh(now, appearance(ranger))) {
            history.deathSeen = now;
        }
    }

    private boolean fresh(long now, int appearance) {
        return latest.origin != null
                && latest.appearance == appearance
                && (deathSeen < 0 ? now - latest.time <= 100 : now - deathSeen <= 150);
    }

    record LocalSample(Vec3 root, Quaternionf[] rotations, long started) {
        float alpha() {
            return (Util.getMillis() - started) / 120.0F;
        }
    }

    static LocalSample local(Mob ranger, RagdollRig rig, Vec3 root) {
        RangerDeathPose history = LIVE.remove(ranger.getUUID());
        long now = Util.getMillis();
        if (history == null || !history.fresh(now, appearance(ranger))) return null;
        Sample from = history.latest;
        if (from.origin.distanceToSqr(root) > 9) return null;
        // 本地骨架的左右肢体排列不同，且刚体旋转包含绑定姿态中的肩部外展角。
        Quaternionf[] rotations = new Quaternionf[SEGMENTS];
        for (int i = 0; i < SEGMENTS; i++) {
            Segment segment = SKELETON.segment(i);
            String name = segment == Segment.TORSO ? "body" : boneName(segment).toLowerCase(Locale.ROOT);
            int index = rig.names.get(name);
            rotations[index] = new Quaternionf(from.rotations[i]).mul(new Quaternionf(rig.parts.get(index).local));
        }
        return new LocalSample(from.origin.add(new Vec3(from.centers[0])), rotations, now);
    }

    static Frame blend(RagdollCorpseEntity corpse, Frame physics) {
        RangerDeathPose history = ACTIVE.get(corpse);
        long now = Util.getMillis();
        if (history == null) {
            history = LIVE.remove(physics.source());
            if (history == null
                    || !history.fresh(now, physics.appearance())
                    || physics.still()
                    || history.latest.origin.distanceToSqr(physics.root()) > 9) {
                return physics;
            }
            history.started = now;
            ACTIVE.put(corpse, history);
        }
        float alpha = (now - history.started) / 120.0F;
        if (alpha >= 1) {
            ACTIVE.remove(corpse);
            return physics;
        }
        Sample from = history.latest;
        Vec3 origin = from.origin.subtract(physics.root());
        var parts = new ArrayList<Part>(SEGMENTS);
        for (int i = 0; i < SEGMENTS; i++) {
            Part to = physics.part(SKELETON.segment(i));
            Vector3f center = from.centers[i];
            parts.add(new Part(
                    Mth.lerp(alpha, (float) origin.x + center.x, to.x()),
                    Mth.lerp(alpha, (float) origin.y + center.y, to.y()),
                    Mth.lerp(alpha, (float) origin.z + center.z, to.z()),
                    from.rotations[i].slerp(to.rotation(), alpha, new Quaternionf())));
        }
        return new Frame(
                physics.skeleton(), physics.root(), parts, physics.source(), physics.appearance(), physics.still());
    }

    private static final class Sample {
        final Vector3f[] centers = new Vector3f[SEGMENTS];
        final Quaternionf[] rotations = new Quaternionf[SEGMENTS];
        Vec3 origin;
        long time;
        int appearance;

        Sample() {
            for (int i = 0; i < SEGMENTS; i++) {
                centers[i] = new Vector3f();
                rotations[i] = new Quaternionf();
            }
        }
    }
}
