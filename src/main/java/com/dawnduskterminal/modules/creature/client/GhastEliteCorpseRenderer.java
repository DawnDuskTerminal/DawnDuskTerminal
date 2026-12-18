package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.YsmAssets;
import com.dawnduskterminal.client.animation.YsmPacks;
import com.dawnduskterminal.geckolib3.geo.IGeoRenderer;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.render.built.GeoModel;
import com.dawnduskterminal.geckolib3.util.RenderUtils;
import com.dawnduskterminal.modules.creature.content.GhastElite;
import com.dawnduskterminal.modules.creature.content.GhastEliteCorpse;
import com.dawnduskterminal.modules.creature.entity.GhastEliteEntity;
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

/**
 * 大恶魂尸体的渲染：把 {@code geo/ghast_elite.geo.json} 的骨点按刚体姿态分段摆放。
 *
 * <p>几何按 1:1 绘制，不做缩放。每个带立方体的骨对应骨架的一段，段的锚点即该骨在站立姿势下
 * 所画立方体的中心，因此逐段渲染与绑定时画出的形状重合。
 *
 * <p>两片面部薄片 {@code annoyed} 与 {@code atack} 不参与渲染：死亡时实体状态已回到平静，
 * 原渲染器此时同样隐藏这两片薄片。带 {@code ribbonphy_} 前缀的骨没有立方体，只提供骨骼层级。
 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID, value = Dist.CLIENT)
public final class GhastEliteCorpseRenderer extends EntityRenderer<RagdollCorpseEntity>
        implements IGeoRenderer<RagdollCorpseEntity> {
    private static final ResourceLocation GEOMETRY = YsmAssets.geometry(GhastElite.ID);
    private static final ResourceLocation TEXTURE = YsmAssets.texture(GhastElite.ID);
    private static final RagdollSkeleton SKELETON = RagdollSkeleton.GHAST_ELITE;
    /** 面部薄片：由活体渲染器按同步的面部状态决定是否可见，尸体一律不画。 */
    private static final List<String> HIDDEN = List.of("annoyed", "atack");

    private final List<BindPiece> pieces = new ArrayList<>();
    private GeoModel bound;

    private GhastEliteCorpseRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(GhastEliteCorpse.TYPE.get(), GhastEliteCorpseRenderer::new);
    }

    /** 尸体已同步到可渲染的姿态时，抑制原实体的原版倒地表现。 */
    @SubscribeEvent
    public static void replaceOriginal(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof GhastEliteEntity elite
                && elite.isDeadOrDying()
                && DeathRagdoll.mayReplaceOriginal(elite)
                && YsmPacks.geometry(GEOMETRY) != null
                && DeathRagdoll.hasServerCorpse(elite, 32)) {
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
        GeoModel geometry = YsmPacks.geometry(GEOMETRY);
        if (geometry == null) {
            return;
        }
        if (bound != geometry) {
            pieces.clear();
            PoseStack bind = new PoseStack();
            for (AnimatedGeoBone bone : new AnimatedGeoModel(geometry).topLevelBones()) {
                collect(bone, Segment.BODY, bind, pieces);
            }
            bound = geometry;
        }
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        Vec3 offset = pose.root().subtract(entity.getPosition(partialTick));
        stack.pushPose();
        stack.translate(offset.x, offset.y, offset.z);
        for (BindPiece piece : pieces) {
            Part part = pose.part(piece.segment);
            RagdollSkeleton.Bone bone = SKELETON.bone(piece.segment);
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

    private static void collect(AnimatedGeoBone bone, Segment owner, PoseStack bind, List<BindPiece> pieces) {
        if (HIDDEN.contains(bone.getName())) {
            return;
        }
        for (int index = 0; index < SKELETON.size(); index++) {
            String name = SKELETON.bone(index).bone();
            if (!name.isEmpty() && name.equals(bone.getName())) {
                owner = SKELETON.segment(index);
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

    @Override
    public ResourceLocation getTextureLocation(RagdollCorpseEntity entity) {
        return TEXTURE;
    }

    @Override
    public MultiBufferSource getCurrentRTB() {
        return null;
    }

    private record BindPiece(AnimatedGeoBone bone, Segment segment, Matrix4f bind) {}
}
