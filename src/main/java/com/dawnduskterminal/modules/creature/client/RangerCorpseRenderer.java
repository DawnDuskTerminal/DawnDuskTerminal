package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.YsmPacks;
import com.dawnduskterminal.geckolib3.geo.IGeoRenderer;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.render.built.GeoModel;
import com.dawnduskterminal.geckolib3.util.RenderUtils;
import com.dawnduskterminal.modules.creature.content.RangerCorpse;
import com.dawnduskterminal.modules.creature.content.TowerGhastCorpse;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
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
    private static final ResourceLocation[] GEOMETRY = {
        DawnDuskTerminal.id("geo/forest_ranger.geo.json"),
        DawnDuskTerminal.id("geo/forest_ranger2.geo.json"),
        DawnDuskTerminal.id("geo/forest_ranger3.geo.json")
    };
    static final ResourceLocation[] TEXTURE = {
        DawnDuskTerminal.id("textures/entity/forest_ranger.png"),
        DawnDuskTerminal.id("textures/entity/forest_ranger2.png"),
        DawnDuskTerminal.id("textures/entity/forest_ranger3.png")
    };
    static final float SCALE = 0.7F;

    private final BindModel[] models = new BindModel[GEOMETRY.length];
    private final ItemRenderer itemRenderer;

    private RangerCorpseRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RangerCorpse.TYPE.get(), RangerCorpseRenderer::new);
        event.registerEntityRenderer(TowerGhastCorpse.TYPE.get(), RangerCorpseRenderer::new);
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
        int appearance = appearance(pose);
        GeoModel geometry = geometry(pose);
        if (geometry == null) {
            return;
        }
        BindModel model = models[appearance];
        if (model == null || model.geometry != geometry) {
            AnimatedGeoModel animated = new AnimatedGeoModel(geometry);
            if (pose.skeleton() == RagdollSkeleton.TOWER_GHAST) TowerGhastRenderer.bindCorpse(animated);
            List<BindPiece> pieces = new ArrayList<>();
            PoseStack bind = new PoseStack();
            for (AnimatedGeoBone bone : animated.topLevelBones()) {
                collect(bone, Segment.TORSO, bind, pieces);
            }
            model = new BindModel(
                    geometry,
                    List.copyOf(pieces),
                    locator(animated.leftHandBones()),
                    locator(animated.rightHandBones()));
            models[appearance] = model;
        }

        pose = RangerDeathPose.blend(entity, pose);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity)));
        Vec3 offset = pose.root().subtract(entity.getPosition(partialTick));
        stack.pushPose();
        stack.translate(offset.x, offset.y, offset.z);
        float scale = scale(pose);
        for (BindPiece piece : model.pieces) {
            Segment segment = piece.segment;
            Part part = pose.part(segment);
            RagdollSkeleton.Bone bone = RagdollSkeleton.FOREST_RANGER.bone(segment);
            stack.pushPose();
            stack.translate(part.x(), part.y(), part.z());
            stack.mulPose(new Quaternionf(part.rotation()));
            stack.translate(-bone.x(), -bone.y(), -bone.z());
            stack.scale(scale, scale, scale);
            stack.mulPose(piece.bind);
            int packedLight = piece.bone.geoBone().glow() ? LightTexture.pack(15, 15) : light;
            renderCubesOfBone(piece.bone, stack, buffer, packedLight, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            stack.popPose();
        }
        renderHeldItem(
                entity,
                pose,
                model.leftHand,
                entity.offhandItem(),
                ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                true,
                stack,
                buffers,
                light);
        renderHeldItem(
                entity,
                pose,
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
            Frame pose,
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
        Part part = pose.part(locator.segment);
        RagdollSkeleton.Bone bone = RagdollSkeleton.FOREST_RANGER.bone(locator.segment);
        stack.pushPose();
        stack.translate(part.x(), part.y(), part.z());
        stack.mulPose(new Quaternionf(part.rotation()));
        stack.translate(-bone.x(), -bone.y(), -bone.z());
        float scale = scale(pose);
        stack.scale(scale, scale, scale);
        stack.mulPose(locator.bind);
        stack.translate(0.0D, -0.0625D, -0.1D);
        stack.mulPose(Axis.XP.rotationDegrees(-90.0F));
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

    private static HandLocator locator(List<AnimatedGeoBone> hand) {
        if (hand.isEmpty()) {
            return null;
        }
        Segment owner = null;
        for (int i = hand.size() - 1; i >= 0 && owner == null; i--) {
            String name = hand.get(i).getName();
            for (int index = 0; index < RagdollSkeleton.FOREST_RANGER.size(); index++) {
                String bone = RagdollSkeleton.FOREST_RANGER.bone(index).bone();
                if (!bone.isEmpty() && bone.equals(name)) {
                    owner = RagdollSkeleton.FOREST_RANGER.segment(index);
                    break;
                }
            }
        }
        if (owner == null) {
            return null;
        }
        PoseStack bind = new PoseStack();
        RenderUtils.prepMatrixForLocator(bind, hand);
        return new HandLocator(owner, new Matrix4f(bind.last().pose()));
    }

    private static void collect(AnimatedGeoBone bone, Segment owner, PoseStack bind, List<BindPiece> pieces) {
        if (bone.isHidden() && bone.childBonesAreHiddenToo()) return;
        for (int index = 0; index < RagdollSkeleton.FOREST_RANGER.size(); index++) {
            String name = RagdollSkeleton.FOREST_RANGER.bone(index).bone();
            if (!name.isEmpty() && name.equals(bone.getName())) {
                owner = RagdollSkeleton.FOREST_RANGER.segment(index);
                break;
            }
        }
        bind.pushPose();
        RenderUtils.prepMatrixForBone(bind, bone);
        if (bone.geoBone().cubes() != null && bone.geoBone().cubes().getCubeCount() != 0) {
            pieces.add(new BindPiece(bone, owner, new Matrix4f(bind.last().pose())));
        }
        for (AnimatedGeoBone child : bone.children()) {
            collect(child, owner, bind, pieces);
        }
        bind.popPose();
    }

    private static int appearance(Frame pose) {
        return pose != null && pose.appearance() >= 0 && pose.appearance() < GEOMETRY.length ? pose.appearance() : 0;
    }

    private static float scale(Frame pose) {
        return pose.skeleton() == RagdollSkeleton.TOWER_GHAST
                ? YsmPacks.get(TowerGhastRenderer.PACK).heightScale()
                : SCALE;
    }

    private static GeoModel geometry(Frame pose) {
        if (pose.skeleton() != RagdollSkeleton.TOWER_GHAST) return YsmPacks.geometry(GEOMETRY[appearance(pose)]);
        var pack = YsmPacks.get(TowerGhastRenderer.PACK);
        if (pack.model() == null || pack.texture() == null) return null;
        return YsmPacks.geometry(pack.model());
    }

    static boolean hasGeometry(Frame pose) {
        return geometry(pose) != null;
    }

    @Override
    public ResourceLocation getTextureLocation(RagdollCorpseEntity entity) {
        if (entity.skeleton() == RagdollSkeleton.TOWER_GHAST)
            return YsmPacks.get(TowerGhastRenderer.PACK).texture();
        return TEXTURE[appearance(entity.currentPose())];
    }

    @Override
    public MultiBufferSource getCurrentRTB() {
        return null;
    }

    private record BindModel(GeoModel geometry, List<BindPiece> pieces, HandLocator leftHand, HandLocator rightHand) {}

    private record BindPiece(AnimatedGeoBone bone, Segment segment, Matrix4f bind) {}

    private record HandLocator(Segment segment, Matrix4f bind) {}
}
