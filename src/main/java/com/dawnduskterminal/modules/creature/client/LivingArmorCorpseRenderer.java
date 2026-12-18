package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.LivingArmorCorpse;
import com.dawnduskterminal.modules.creature.entity.LivingArmorEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Quaternionf;

import java.util.List;

/**
 * 活体盔甲尸体的渲染：把人形护甲模型按十段摆到刚体姿态上。
 *
 * <h2>与森林游侠尸体的差别</h2>
 * 森林游侠有 {@code geo/forest_ranger*.geo.json}，每个骨点都能对上物理段，因此逐骨渲染即可。
 * 活体盔甲没有自己的几何：它的外观来自原版人形护甲层（{@code HumanoidArmorLayer}），
 * 护甲件只有头、身、双臂、双腿六个部件，而物理是十段。对应关系如下：
 *
 * <ul>
 *   <li>头盔 → 头段；胸甲 → 躯干段与两条上臂段；护腿 → 躯干段与两条大腿段；靴子 → 两条大腿段
 *   <li>护臂与护腿在原版是覆盖整条肢体的单一部件，因此前臂段与小腿段由所属的上臂段、大腿段一并画出
 * </ul>
 *
 * 姿态静止时肘与膝接近伸直，上述合并与真实段位相差不到一个甲片厚度。
 *
 * <h2>坐标</h2>
 * 原版人形模型经 {@code scale(-1, -1, 1)} 与 {@code translate(0, -1.501, 0)} 进入世界坐标，
 * 这里照抄同一顺序，于是模型部件的枢轴即骨架锚点，无需额外的镜像表。
 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID, value = Dist.CLIENT)
public final class LivingArmorCorpseRenderer extends EntityRenderer<RagdollCorpseEntity> {
    private static final RagdollSkeleton SKELETON = RagdollSkeleton.LIVING_ARMOR;
    /** 原版人形模型的纵向基准：模型原点在脚底上方 1.501 格。 */
    private static final float MODEL_ORIGIN = 1.501F;

    private static final ResourceLocation FALLBACK = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    /** 一个待渲染的护甲部件：模型部件与它代表的物理段。枢轴由模型部件自身携带。 */
    private record Piece(ModelPart part, Segment segment) {}

    private final HumanoidModel<LivingEntity> outer;
    private final HumanoidModel<LivingEntity> inner;
    private final ItemRenderer itemRenderer;

    private LivingArmorCorpseRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.outer = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
        this.inner = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
        this.itemRenderer = context.getItemRenderer();
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(LivingArmorCorpse.TYPE.get(), LivingArmorCorpseRenderer::new);
    }

    /** 尸体已同步到可渲染的姿态时，抑制原实体的原版倒地表现。 */
    @SubscribeEvent
    public static void replaceOriginal(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof LivingArmorEntity armor
                && armor.isDeadOrDying()
                && DeathRagdoll.mayReplaceOriginal(armor)
                && DeathRagdoll.hasServerCorpse(armor, 24)) {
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
        Vec3 offset = pose.root().subtract(entity.getPosition(partialTick));
        stack.pushPose();
        stack.translate(offset.x, offset.y, offset.z);
        renderSlot(stack, buffers, light, pose, entity.armor(EquipmentSlot.HEAD), EquipmentSlot.HEAD);
        renderSlot(stack, buffers, light, pose, entity.armor(EquipmentSlot.CHEST), EquipmentSlot.CHEST);
        renderSlot(stack, buffers, light, pose, entity.armor(EquipmentSlot.LEGS), EquipmentSlot.LEGS);
        renderSlot(stack, buffers, light, pose, entity.armor(EquipmentSlot.FEET), EquipmentSlot.FEET);
        renderHeldItem(entity, pose, stack, buffers, light, entity.mainHandItem(), HumanoidArm.RIGHT);
        renderHeldItem(entity, pose, stack, buffers, light, entity.offhandItem(), HumanoidArm.LEFT);
        stack.popPose();
    }

    private void renderHeldItem(
            RagdollCorpseEntity entity,
            Frame pose,
            PoseStack stack,
            MultiBufferSource buffers,
            int light,
            ItemStack item,
            HumanoidArm arm) {
        if (item.isEmpty()) {
            return;
        }
        // 护甲的手臂部件由一个模型部件覆盖整条手臂，因此手持物沿用同一上臂段与模型坐标系。
        Segment segment = arm == HumanoidArm.RIGHT ? Segment.RIGHT_ARM : Segment.LEFT_ARM;
        Part part = pose.part(segment);
        RagdollSkeleton.Bone bone = SKELETON.bone(segment);
        boolean left = arm == HumanoidArm.LEFT;
        ItemDisplayContext context =
                left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        stack.pushPose();
        stack.translate(part.x(), part.y(), part.z());
        stack.mulPose(new Quaternionf(part.rotation()));
        stack.translate(-bone.x(), MODEL_ORIGIN - bone.y(), -bone.z());
        stack.scale(-1, -1, 1);
        (left ? outer.leftArm : outer.rightArm).translateAndRotate(stack);
        // 以下三步偏移与旋转照抄原版 ItemInHandLayer#renderArmWithItem。
        stack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        stack.mulPose(Axis.YP.rotationDegrees(180.0F));
        stack.translate((left ? -1 : 1) / 16.0F, 0.125F, -0.625F);
        itemRenderer.renderStatic(
                null,
                item,
                context,
                left,
                stack,
                buffers,
                entity.level(),
                light,
                OverlayTexture.NO_OVERLAY,
                entity.getId() + context.ordinal());
        stack.popPose();
    }

    private void renderSlot(
            PoseStack stack,
            MultiBufferSource buffers,
            int light,
            Frame pose,
            ItemStack stackItem,
            EquipmentSlot slot) {
        if (!(stackItem.getItem() instanceof ArmorItem armor)) {
            return;
        }
        ResourceLocation texture = texture(armor, slot);
        if (texture == null) {
            return;
        }
        HumanoidModel<LivingEntity> model = slot == EquipmentSlot.LEGS ? inner : outer;
        VertexConsumer buffer = buffers.getBuffer(RenderType.armorCutoutNoCull(texture));
        for (Piece piece : pieces(model, slot)) {
            renderPiece(piece, pose, stack, buffer, light);
        }
    }

    /**
     * 护甲件覆盖的模型部件。胸甲与护腿都要画躯干，而躯干部件的子节点是双臂，
     * 因此画躯干之前先按原版 {@code setPartVisibility} 的口径隐藏双臂，双臂另行单独绘制。
     */
    private static List<Piece> pieces(HumanoidModel<LivingEntity> model, EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> List.of(new Piece(model.head, Segment.HEAD));
            case CHEST ->
                List.of(
                        new Piece(model.body, Segment.TORSO),
                        new Piece(model.rightArm, Segment.RIGHT_ARM),
                        new Piece(model.leftArm, Segment.LEFT_ARM));
            case LEGS ->
                List.of(
                        new Piece(model.body, Segment.TORSO),
                        new Piece(model.rightLeg, Segment.RIGHT_THIGH),
                        new Piece(model.leftLeg, Segment.LEFT_THIGH));
            case FEET ->
                List.of(new Piece(model.rightLeg, Segment.RIGHT_THIGH), new Piece(model.leftLeg, Segment.LEFT_THIGH));
            default -> List.of();
        };
    }

    private static void renderPiece(Piece piece, Frame pose, PoseStack stack, VertexConsumer buffer, int light) {
        Part part = pose.part(piece.segment);
        RagdollSkeleton.Bone bone = SKELETON.bone(piece.segment);
        // 躯干部件的子节点是双臂，二者属于别的物理段，画躯干时先摘掉。
        boolean[] arms = hideArms(piece.part);
        stack.pushPose();
        stack.translate(part.x(), part.y(), part.z());
        stack.mulPose(new Quaternionf(part.rotation()));
        stack.translate(-bone.x(), MODEL_ORIGIN - bone.y(), -bone.z());
        stack.scale(-1, -1, 1);
        piece.part.render(stack, buffer, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
        restoreArms(arms, piece.part);
    }

    private static final String[] ARM_CHILDREN = {"right_arm", "left_arm"};

    private static boolean[] hideArms(ModelPart part) {
        boolean[] state = new boolean[ARM_CHILDREN.length];
        for (int i = 0; i < ARM_CHILDREN.length; i++) {
            if (!part.hasChild(ARM_CHILDREN[i])) continue;
            ModelPart child = part.getChild(ARM_CHILDREN[i]);
            state[i] = child.visible;
            child.visible = false;
        }
        return state;
    }

    private static void restoreArms(boolean[] state, ModelPart part) {
        for (int i = 0; i < ARM_CHILDREN.length; i++) {
            if (!part.hasChild(ARM_CHILDREN[i])) continue;
            part.getChild(ARM_CHILDREN[i]).visible = state[i];
        }
    }

    /** 与 {@code HumanoidArmorLayer} 同源：护甲材质的第一层，护腿用内层贴图。 */
    private static ResourceLocation texture(ArmorItem armor, EquipmentSlot slot) {
        var layers = armor.getMaterial().value().layers();
        return layers.isEmpty() ? null : layers.getFirst().texture(slot == EquipmentSlot.LEGS);
    }

    @Override
    public ResourceLocation getTextureLocation(RagdollCorpseEntity entity) {
        return FALLBACK;
    }
}
