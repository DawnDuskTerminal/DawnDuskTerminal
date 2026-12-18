package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.YsmAssets;
import com.dawnduskterminal.client.animation.YsmPacks;
import com.dawnduskterminal.geckolib3.geo.IGeoRenderer;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.render.built.GeoModel;
import com.dawnduskterminal.geckolib3.util.RenderUtils;
import com.dawnduskterminal.modules.creature.content.Ghasbigail;
import com.dawnduskterminal.modules.creature.content.GhasbigailCorpse;
import com.dawnduskterminal.modules.creature.content.GhastElite;
import com.dawnduskterminal.modules.creature.content.GhastEliteCorpse;
import com.dawnduskterminal.modules.creature.content.Ghayelliupiter;
import com.dawnduskterminal.modules.creature.content.GhayelliupiterCorpse;
import com.dawnduskterminal.modules.creature.entity.GhastEliteEntity;
import com.dawnduskterminal.modules.creature.entity.GhayelliupiterEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Ghast;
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
import java.util.Map;

/**
 * 使用固定几何的恶魂遗体共用分段渲染流程，各自保留独立的模型、贴图与面部薄片名称。
 * 未单独指定刚体的骨骼随最近的上级刚体移动。
 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID, value = Dist.CLIENT)
public final class GhastEliteCorpseRenderer extends EntityRenderer<RagdollCorpseEntity>
        implements IGeoRenderer<RagdollCorpseEntity> {
    private record Model(ResourceLocation geometry, ResourceLocation texture, List<String> hidden) {
        Model(String id, String... hidden) {
            this(YsmAssets.geometry(id), YsmAssets.texture(id), List.of(hidden));
        }
    }

    private static final Map<RagdollSkeleton, Model> MODELS = Map.of(
            RagdollSkeleton.GHAST_ELITE, new Model(GhastElite.ID, "annoyed", "atack"),
            RagdollSkeleton.GHASBIGAIL, new Model(Ghasbigail.ID, "annoyed", "attack"),
            RagdollSkeleton.GHAYELLIUPITER, new Model(Ghayelliupiter.ID, "feuer"));

    private final List<BindPiece> pieces = new ArrayList<>();
    private GeoModel bound;

    private GhastEliteCorpseRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(GhastEliteCorpse.TYPE.get(), GhastEliteCorpseRenderer::new);
        event.registerEntityRenderer(GhasbigailCorpse.TYPE.get(), GhastEliteCorpseRenderer::new);
        event.registerEntityRenderer(GhayelliupiterCorpse.TYPE.get(), GhastEliteCorpseRenderer::new);
    }

    /** 尸体已同步到可渲染的姿态时，抑制原实体的原版倒地表现。 */
    @SubscribeEvent
    public static void replaceOriginal(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof Ghast ghast
                && (ghast instanceof GhastEliteEntity || ghast instanceof GhayelliupiterEntity)
                && ghast.isDeadOrDying()
                && DeathRagdoll.hasServerCorpse(ghast)) {
            event.setCanceled(true);
        }
    }

    static boolean hasGeometry(Frame pose) {
        return YsmPacks.geometry(MODELS.get(pose.skeleton()).geometry()) != null;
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
        RagdollSkeleton skeleton = pose.skeleton();
        Model model = MODELS.get(skeleton);
        GeoModel geometry = YsmPacks.geometry(model.geometry());
        if (geometry == null) {
            return;
        }
        if (bound != geometry) {
            pieces.clear();
            PoseStack bind = new PoseStack();
            for (AnimatedGeoBone bone : new AnimatedGeoModel(geometry).topLevelBones()) {
                collect(skeleton, bone, skeleton.segment(0), bind);
            }
            bound = geometry;
        }
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(model.texture()));
        Vec3 offset = pose.root().subtract(entity.getPosition(partialTick));
        stack.pushPose();
        stack.translate(offset.x, offset.y, offset.z);
        for (BindPiece piece : pieces) {
            Part part = pose.part(piece.segment);
            RagdollSkeleton.Bone bone = skeleton.bone(piece.segment);
            stack.pushPose();
            stack.translate(part.x(), part.y(), part.z());
            stack.mulPose(new Quaternionf(part.rotation()));
            stack.translate(-bone.x(), -bone.y(), -bone.z());
            stack.mulPose(piece.bind);
            renderCubesOfBone(
                    piece.bone,
                    stack,
                    buffer,
                    piece.bone.geoBone().glow() ? LightTexture.pack(15, 15) : light,
                    OverlayTexture.NO_OVERLAY,
                    1,
                    1,
                    1,
                    1);
            stack.popPose();
        }
        stack.popPose();
    }

    private void collect(RagdollSkeleton skeleton, AnimatedGeoBone bone, Segment owner, PoseStack bind) {
        if (MODELS.get(skeleton).hidden().contains(bone.getName())) {
            return;
        }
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
            collect(skeleton, child, owner, bind);
        }
        bind.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(RagdollCorpseEntity entity) {
        return MODELS.get(entity.skeleton()).texture();
    }

    @Override
    public MultiBufferSource getCurrentRTB() {
        return null;
    }

    private record BindPiece(AnimatedGeoBone bone, Segment segment, Matrix4f bind) {}
}
