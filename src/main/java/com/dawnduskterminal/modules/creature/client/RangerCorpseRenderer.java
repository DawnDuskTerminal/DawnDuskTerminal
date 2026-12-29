package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.YsmPack;
import com.dawnduskterminal.client.animation.YsmPacks;
import com.dawnduskterminal.geckolib3.geo.IGeoRenderer;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.render.built.GeoModel;
import com.dawnduskterminal.geckolib3.util.RenderUtils;
import com.dawnduskterminal.modules.creature.content.GoblinKnightCorpse;
import com.dawnduskterminal.modules.creature.content.RangerCorpse;
import com.dawnduskterminal.modules.creature.content.TestGhast592Corpse;
import com.dawnduskterminal.modules.creature.content.TowerGhastCorpse;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.ysm.ForestRangerYsm;
import com.dawnduskterminal.modules.ysm.GoblinKnightYsm;
import com.dawnduskterminal.modules.ysm.TestGhast592Ysm;
import com.dawnduskterminal.modules.ysm.TowerGhastYsm;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID, value = Dist.CLIENT)
public final class RangerCorpseRenderer extends EntityRenderer<RagdollCorpseEntity>
        implements IGeoRenderer<RagdollCorpseEntity> {
    static final float SCALE = ForestRangerYsm.MAIN.scale();

    private final BindModel[] models = new BindModel[ForestRangerYsm.APPEARANCES.size()];
    private final ItemRenderer itemRenderer;

    private RangerCorpseRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RangerCorpse.TYPE.get(), RangerCorpseRenderer::new);
        event.registerEntityRenderer(GoblinKnightCorpse.TYPE.get(), RangerCorpseRenderer::new);
        event.registerEntityRenderer(TowerGhastCorpse.TYPE.get(), RangerCorpseRenderer::new);
        event.registerEntityRenderer(TestGhast592Corpse.TYPE.get(), RangerCorpseRenderer::new);
    }

    @SubscribeEvent
    public static void replaceOriginal(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity() instanceof Mob ranger) || !ranger.isDeadOrDying() || !RangerDeathPose.usesRig(ranger))
            return;
        RangerDeathPose.observeDeath(ranger);
        if (DeathRagdoll.hasServerCorpse(ranger)) {
            event.setCanceled(true);
        }
    }

    @Override
    public void render(
            RagdollCorpseEntity entity,
            float yaw,
            float partialTick,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {
        Frame pose = entity.interpolatedPose(partialTick);
        if (pose == null) {
            return;
        }
        int appearance = pose.skeleton() == RagdollSkeleton.FOREST_RANGER ? appearance(pose) : 0;
        GeoModel geometry = geometry(pose);
        if (geometry == null) {
            return;
        }
        BindModel model = models[appearance];
        if (model == null || model.geometry != geometry) {
            model = bind(geometry, pose.skeleton());
            models[appearance] = model;
        }

        var rendered = RangerDeathPose.blend(entity, pose);
        pose = rendered.frame();
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity)));
        Vec3 offset = pose.root().subtract(entity.getPosition(partialTick));
        stack.pushPose();
        stack.translate(offset.x, offset.y, offset.z);
        for (BindPiece piece : model.pieces) {
            stack.pushPose();
            if (piece.apply(stack, rendered)) {
                int packedLight = piece.bone.geoBone().glow() ? LightTexture.pack(15, 15) : light;
                renderCubesOfBone(piece.bone, stack, buffer, packedLight, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            }
            stack.popPose();
        }
        renderHeldItem(
                entity,
                rendered,
                model.leftHand,
                entity.offhandItem(),
                ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                true,
                stack,
                buffers,
                light);
        renderHeldItem(
                entity,
                rendered,
                model.rightHand,
                entity.mainHandItem(),
                ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                false,
                stack,
                buffers,
                light);
        stack.popPose();
    }

    private void renderHeldItem(
            RagdollCorpseEntity entity,
            RangerDeathPose.ServerPose pose,
            HandLocator locator,
            ItemStack item,
            ItemDisplayContext context,
            boolean leftHand,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {
        if (locator == null || item.isEmpty()) {
            return;
        }
        stack.pushPose();
        if (!locator.apply(stack, pose)) {
            stack.popPose();
            return;
        }
        itemRenderer.renderStatic(
                null,
                item,
                context,
                leftHand,
                stack,
                buffers,
                entity.level(),
                light,
                OverlayTexture.NO_OVERLAY,
                entity.getId() + context.ordinal());
        stack.popPose();
    }

    static BindModel bind(GeoModel geometry, RagdollSkeleton skeleton) {
        AnimatedGeoModel animated = new AnimatedGeoModel(geometry);
        if (skeleton == RagdollSkeleton.TOWER_GHAST) TowerGhastRenderer.bindCorpse(animated);
        if (skeleton == RagdollSkeleton.TEST_GHAST_592) TestGhast592Pose.bindCorpse(animated);
        List<BindPiece> pieces = new ArrayList<>();
        PoseStack bind = new PoseStack();
        for (AnimatedGeoBone bone : animated.topLevelBones()) {
            collect(skeleton, bone, Segment.TORSO, bind, pieces);
        }
        return new BindModel(
                geometry,
                List.copyOf(pieces),
                locator(skeleton, animated.leftHandBones()),
                locator(skeleton, animated.rightHandBones()));
    }

    private static HandLocator locator(RagdollSkeleton skeleton, List<AnimatedGeoBone> hand) {
        if (hand.isEmpty()) {
            return null;
        }
        Segment owner = null;
        for (int i = hand.size() - 1; i >= 0 && owner == null; i--) {
            String name = hand.get(i).getName();
            for (int index = 0; index < skeleton.size(); index++) {
                String bone = skeleton.bone(index).bone();
                if (!bone.isEmpty() && bone.equals(name)) {
                    owner = skeleton.segment(index);
                    break;
                }
            }
        }
        if (owner == null) {
            return null;
        }
        PoseStack bind = new PoseStack();
        RenderUtils.prepMatrixForLocator(bind, hand);
        return new HandLocator(owner, new Matrix4f(bind.last().pose()), hand.getLast());
    }

    private static void collect(
            RagdollSkeleton skeleton, AnimatedGeoBone bone, Segment owner, PoseStack bind, List<BindPiece> pieces) {
        if (bone.isHidden() && bone.childBonesAreHiddenToo()) return;
        for (int index = 0; index < skeleton.size(); index++) {
            String name = skeleton.bone(index).bone();
            if (!name.isEmpty() && name.equals(bone.getName())) {
                owner = skeleton.segment(index);
                break;
            }
        }
        bind.pushPose();
        RenderUtils.prepMatrixForBone(bind, bone);
        if (bone.geoBone().cubes() != null && bone.geoBone().cubes().getCubeCount() != 0) {
            pieces.add(new BindPiece(bone, owner, new Matrix4f(bind.last().pose())));
        }
        for (AnimatedGeoBone child : bone.children()) {
            collect(skeleton, child, owner, bind, pieces);
        }
        bind.popPose();
    }

    private static int appearance(Frame pose) {
        return pose != null && pose.appearance() >= 0 && pose.appearance() < ForestRangerYsm.APPEARANCES.size()
                ? pose.appearance()
                : 0;
    }

    private static YsmPack ghastPack(RagdollSkeleton skeleton) {
        return YsmPacks.get(
                (skeleton == RagdollSkeleton.TEST_GHAST_592 ? TestGhast592Ysm.MAIN : TowerGhastYsm.MAIN).id());
    }

    static float bindScale(RagdollSkeleton skeleton) {
        return skeleton == RagdollSkeleton.GOBLIN_KNIGHT ? GoblinKnightYsm.SCALE : SCALE;
    }

    private static float scale(Frame pose) {
        return pose.skeleton().floatingHumanoid()
                ? ghastPack(pose.skeleton()).heightScale()
                : bindScale(pose.skeleton());
    }

    private static GeoModel geometry(Frame pose) {
        if (pose.skeleton() == RagdollSkeleton.GOBLIN_KNIGHT)
            return YsmPacks.geometry(
                    GoblinKnightYsm.appearance(pose.appearance()).geometry());
        if (!pose.skeleton().floatingHumanoid())
            return YsmPacks.geometry(
                    ForestRangerYsm.appearance(appearance(pose)).geometry());
        var pack = ghastPack(pose.skeleton());
        if (pack.model() == null || pack.texture() == null) return null;
        return YsmPacks.geometry(pack.model());
    }

    static boolean hasGeometry(Frame pose) {
        return geometry(pose) != null;
    }

    @Override
    public ResourceLocation getTextureLocation(RagdollCorpseEntity entity) {
        if (entity.skeleton() == RagdollSkeleton.GOBLIN_KNIGHT) {
            var pose = entity.currentPose();
            return GoblinKnightYsm.appearance(pose == null ? 0 : pose.appearance())
                    .texture();
        }
        if (entity.skeleton().floatingHumanoid())
            return ghastPack(entity.skeleton()).texture();
        return ForestRangerYsm.appearance(appearance(entity.currentPose())).texture();
    }

    @Override
    public MultiBufferSource getCurrentRTB() {
        return null;
    }

    private static void applyPart(PoseStack stack, Frame pose, Segment segment, Matrix4f bind) {
        Part part = pose.part(segment);
        RagdollSkeleton.Bone bone = pose.skeleton().bone(segment);
        stack.translate(part.x(), part.y(), part.z());
        stack.mulPose(new Quaternionf(part.rotation()));
        stack.translate(-bone.x(), -bone.y(), -bone.z());
        float scale = scale(pose);
        stack.scale(scale, scale, scale);
        stack.mulPose(bind);
    }

    record BindModel(GeoModel geometry, List<BindPiece> pieces, HandLocator leftHand, HandLocator rightHand) {}

    record BindPiece(AnimatedGeoBone bone, Segment segment, Matrix4f bind) {
        boolean apply(PoseStack stack, RangerDeathPose.ServerPose pose) {
            applyPart(stack, pose.frame(), segment, bind);
            return pose.applyPiece(stack, bone.getName());
        }
    }

    record HandLocator(Segment segment, Matrix4f bind, AnimatedGeoBone locator) {
        boolean apply(PoseStack stack, RangerDeathPose.ServerPose pose) {
            applyPart(stack, pose.frame(), segment, bind);
            if (!pose.applyLocator(stack, locator)) return false;
            stack.translate(0.0D, -0.0625D, -0.1D);
            stack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            return true;
        }
    }
}
