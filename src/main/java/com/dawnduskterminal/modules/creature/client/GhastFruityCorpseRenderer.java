package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.YsmAssets;
import com.dawnduskterminal.client.animation.YsmPacks;
import com.dawnduskterminal.geckolib3.geo.IGeoRenderer;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.render.built.GeoModel;
import com.dawnduskterminal.geckolib3.util.RenderUtils;
import com.dawnduskterminal.modules.creature.content.GhastFruity;
import com.dawnduskterminal.modules.creature.content.GhastFruityCorpse;
import com.dawnduskterminal.modules.creature.entity.GhastFruityEntity;
import com.dawnduskterminal.modules.creature.entity.GhastFruityEntity.HeldBlock;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.experiment.block.Experiment052Block;
import com.dawnduskterminal.modules.experiment.content.Experiment052;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * 恶果尸体的渲染：把 {@code geo/ghastfruity.geo.json} 或 {@code ghastfruity_hasblock.geo.json}
 * 的骨点按刚体姿态分段摆放。
 *
 * <p>同步帧的 appearance 低 8 位为 {@link HeldBlock} 序号，第 9 位为实验 052 的点燃标志：
 * 非 {@code NONE} 变体选持块几何，并在主体前方画出真实方块；实验 052 点燃后使用 {@code ACTIVE} 方块状态。
 * 两套几何都以 1:1 绘制，不做缩放，锚点与几何骨点对齐。
 *
 * <p>两片面部薄片 {@code annoyed} 与 {@code attack} 不参与渲染：死亡时实体状态已回到平静。
 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID, value = Dist.CLIENT)
public final class GhastFruityCorpseRenderer extends EntityRenderer<RagdollCorpseEntity>
        implements IGeoRenderer<RagdollCorpseEntity> {
    private static final ResourceLocation MODEL = YsmAssets.geometry(GhastFruity.ID);
    private static final ResourceLocation MODEL_HELD =
            YsmAssets.geometry(GhastFruity.ID + GhastFruityRenderer.HELD_SUFFIX);
    private static final ResourceLocation TEXTURE = YsmAssets.texture(GhastFruity.ID);
    private static final RagdollSkeleton SKELETON = RagdollSkeleton.GHAST_FRUITY;
    /** 面部薄片：由活体渲染器按同步的面部状态决定是否可见，尸体一律不画。 */
    private static final List<String> HIDDEN = List.of("annoyed", "attack");

    private final Map<GeoModel, List<BindPiece>> boundModels = new IdentityHashMap<>();
    private final Map<HeldBlock, BlockState> heldStates = new EnumMap<>(HeldBlock.class);

    private GhastFruityCorpseRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(GhastFruityCorpse.TYPE.get(), GhastFruityCorpseRenderer::new);
    }

    /** 尸体已同步到可渲染的姿态时，抑制原实体的原版倒地表现。 */
    @SubscribeEvent
    public static void replaceOriginal(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof GhastFruityEntity fruity
                && fruity.isDeadOrDying()
                && DeathRagdoll.hasServerCorpse(fruity)) {
            event.setCanceled(true);
        }
    }

    static boolean hasGeometry(Frame pose) {
        return YsmPacks.geometry(geometryFor(pose.appearance())) != null;
    }

    private static ResourceLocation geometryFor(int appearance) {
        return GhastFruityEntity.heldBlockFromAppearance(appearance) == HeldBlock.NONE ? MODEL : MODEL_HELD;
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
        GeoModel geometry = YsmPacks.geometry(geometryFor(pose.appearance()));
        if (geometry == null) {
            return;
        }
        List<BindPiece> pieces = boundModels.get(geometry);
        if (pieces == null) {
            pieces = bind(geometry);
            boundModels.put(geometry, pieces);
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
        renderHeldBlock(pose, stack, buffers, light);
        stack.popPose();
    }

    private static List<BindPiece> bind(GeoModel geometry) {
        List<BindPiece> pieces = new ArrayList<>();
        PoseStack bind = new PoseStack();
        for (AnimatedGeoBone bone : new AnimatedGeoModel(geometry).topLevelBones()) {
            collect(bone, Segment.BODY, bind, pieces);
        }
        return List.copyOf(pieces);
    }

    private void renderHeldBlock(Frame pose, PoseStack stack, MultiBufferSource buffers, int light) {
        HeldBlock held = GhastFruityEntity.heldBlockFromAppearance(pose.appearance());
        if (held == HeldBlock.NONE) {
            return;
        }
        boolean ignited = GhastFruityEntity.isIgnitedAppearance(pose.appearance());
        BlockState state = heldState(held, ignited);
        if (state.isAir()) {
            return;
        }
        Part body = pose.part(Segment.BODY);
        RagdollSkeleton.Bone bone = SKELETON.bone(Segment.BODY);
        stack.pushPose();
        stack.translate(body.x(), body.y(), body.z());
        stack.mulPose(new Quaternionf(body.rotation()));
        stack.translate(0, -bone.y(), 0);
        stack.translate(0, GhastFruityRenderer.HELD_HEIGHT, 0);
        stack.translate(0, 0, -GhastFruityRenderer.HELD_FORWARD);
        stack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        stack.translate(-0.5D, -0.5D, -0.5D);
        Minecraft.getInstance()
                .getBlockRenderer()
                .renderSingleBlock(state, stack, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        stack.popPose();
    }

    private BlockState heldState(HeldBlock held, boolean ignited) {
        BlockState base = heldStates.computeIfAbsent(held, key -> {
            Block block = key.block();
            return block == null ? Blocks.AIR.defaultBlockState() : block.defaultBlockState();
        });
        if (base.is(Experiment052.BLOCK.get())) {
            return base.setValue(Experiment052Block.ACTIVE, ignited);
        }
        return base;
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
