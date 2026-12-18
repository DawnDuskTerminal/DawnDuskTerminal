package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.geckolib3.geo.IGeoRenderer;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.util.RenderUtils;
import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.registry.ModAttachments;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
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

    @SubscribeEvent
    public static void capture(RenderLivingEvent.Post<?, ?> event) {
        if (!(event.getEntity() instanceof ForestRangerEntity ranger)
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

    private void sample(ForestRangerEntity ranger, float partialTick) {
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
        spare.facing = facing;
        spare.origin = ranger.getPosition(partialTick);
        spare.time = Util.getMillis();
        spare.appearance = ranger.getAppearance().ordinal();
        Sample previous = latest;
        latest = spare;
        spare = previous;
    }

    private boolean fresh(long now, int appearance) {
        return latest.origin != null
                && latest.appearance == appearance
                // 活体采样有效期与等待首包的期限分开计算。后者允许两个网络刻及一帧调度延迟。
                && (deathSeen < 0 ? now - latest.time <= 100 : now - deathSeen <= 150);
    }

    // 死亡通知可能先于尸体首包到达。仅在确认样本新鲜时保留最后的活体画面，避免先播放原版倾倒。
    static boolean hold(ForestRangerEntity ranger, RenderLivingEvent.Pre<?, ?> event) {
        RangerDeathPose history = LIVE.get(ranger.getUUID());
        long now = Util.getMillis();
        if (history == null
                || !history.fresh(now, ranger.getAppearance().ordinal())
                || Minecraft.getInstance().player == null
                || ranger.isInvisibleTo(Minecraft.getInstance().player)
                || !(event.getRenderer() instanceof IGeoRenderer<?> renderer)) {
            return false;
        }
        Sample sample = history.latest;
        Vec3 offset = sample.origin.subtract(ranger.getPosition(event.getPartialTick()));
        if (offset.lengthSqr() > 9) {
            return false;
        }
        if (history.deathSeen < 0) {
            history.deathSeen = now;
        }
        PoseStack poses = event.getPoseStack();
        poses.pushPose();
        poses.translate(offset.x, offset.y, offset.z);
        poses.mulPose(sample.facing);
        poses.translate(0, 0.01F, 0);
        float scale = RangerCorpseRenderer.SCALE;
        poses.scale(scale, scale, scale);
        var buffer = event.getMultiBufferSource()
                .getBuffer(RenderType.entityCutoutNoCull(RangerCorpseRenderer.TEXTURE[sample.appearance]));
        for (AnimatedGeoBone root : history.model.topLevelBones()) {
            renderer.renderRecursively(
                    root, poses, buffer, event.getPackedLight(), OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        }
        poses.popPose();
        return true;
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
        Quaternionf facing;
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
