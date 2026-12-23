package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.LivingArmorCorpse;
import com.dawnduskterminal.modules.creature.entity.HumanoidAppearance;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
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
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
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
 * 活体盔甲、原版僵尸和暮色森林忠诚僵尸共用十段人形骨架。
 * 原版模型的四肢各只有一个部件，绘制时按关节位置分段，手持物跟随前臂。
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

    private static final ResourceLocation ZOMBIE =
            ResourceLocation.withDefaultNamespace("textures/entity/zombie/zombie.png");
    private static final ResourceLocation FALLBACK = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    /** 一个待渲染的护甲部件：模型部件与它代表的物理段。枢轴由模型部件自身携带。 */
    private record Piece(ModelPart part, Segment segment) {}

    private final HumanoidModel<LivingEntity> zombie;
    private final HumanoidModel<LivingEntity> outer;
    private final HumanoidModel<LivingEntity> inner;
    private final ItemRenderer itemRenderer;
    private static LocalZombie localZombie;

    private LivingArmorCorpseRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.zombie = new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE));
        this.outer = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
        this.inner = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
        this.itemRenderer = context.getItemRenderer();
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(LivingArmorCorpse.TYPE.get(), LivingArmorCorpseRenderer::new);
    }

    @SubscribeEvent
    public static void bakeLocal(EntityRenderersEvent.AddLayers event) {
        localZombie = new LocalZombie(event.getContext());
    }

    /** 尸体已同步到可渲染的姿态时，抑制原实体的原版倒地表现。 */
    @SubscribeEvent
    public static void replaceOriginal(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity() instanceof Mob mob)) return;
        var kind = RagdollBackend.Kind.of(mob);
        if (kind == null || kind.serverSkeleton() != SKELETON) return;
        if (kind.standardZombie() && DeathRagdoll.active(mob)) {
            localZombie.render(mob, kind, event);
            event.setCanceled(true);
        } else if (mob.isDeadOrDying() && DeathRagdoll.hasServerCorpse(mob)) {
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
        var appearance = HumanoidAppearance.decode(pose.appearance());
        if (appearance == null) return;
        Vec3 offset = pose.root().subtract(entity.getPosition(partialTick));
        stack.pushPose();
        stack.translate(offset.x, offset.y, offset.z);
        if (appearance != HumanoidAppearance.ARMOR) {
            // 暮色森林的 LoyalZombieModel 将红色和蓝色通道乘以 0.25。
            int tint = zombieTint(appearance.kind);
            var buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(ZOMBIE));
            renderPiece(new Piece(zombie.head, Segment.HEAD), pose, stack, buffer, light, tint);
            renderPiece(new Piece(zombie.hat, Segment.HEAD), pose, stack, buffer, light, tint);
            for (Piece piece : pieces(zombie, EquipmentSlot.CHEST))
                renderPiece(piece, pose, stack, buffer, light, tint);
            for (Piece piece : pieces(zombie, EquipmentSlot.FEET)) renderPiece(piece, pose, stack, buffer, light, tint);
        }
        renderSlot(stack, buffers, light, pose, entity.armor(EquipmentSlot.HEAD), EquipmentSlot.HEAD);
        renderSlot(stack, buffers, light, pose, entity.armor(EquipmentSlot.CHEST), EquipmentSlot.CHEST);
        renderSlot(stack, buffers, light, pose, entity.armor(EquipmentSlot.LEGS), EquipmentSlot.LEGS);
        renderSlot(stack, buffers, light, pose, entity.armor(EquipmentSlot.FEET), EquipmentSlot.FEET);
        HumanoidArm main = appearance.leftHanded ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
        renderHeldItem(entity, pose, stack, buffers, light, entity.mainHandItem(), main);
        renderHeldItem(entity, pose, stack, buffers, light, entity.offhandItem(), main.getOpposite());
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
        Segment segment = arm == HumanoidArm.RIGHT ? Segment.RIGHT_FOREARM : Segment.LEFT_FOREARM;
        stack.pushPose();
        transform(stack, pose, segment);
        held(itemRenderer, entity, outer, stack, buffers, light, item, arm);
        stack.popPose();
    }

    private static void held(
            ItemRenderer itemRenderer,
            Entity entity,
            HumanoidModel<?> model,
            PoseStack stack,
            MultiBufferSource buffers,
            int light,
            ItemStack item,
            HumanoidArm arm) {
        if (item.isEmpty()) return;
        boolean left = arm == HumanoidArm.LEFT;
        ItemDisplayContext context =
                left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        stack.pushPose();
        (left ? model.leftArm : model.rightArm).translateAndRotate(stack);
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

    static int zombieTint(RagdollBackend.Kind kind) {
        return kind == RagdollBackend.Kind.LOYAL_ZOMBIE ? 0xff3fff3f : -1;
    }

    static void transformHeadItem(ModelPart head, PoseStack stack) {
        head.translateAndRotate(stack);
        CustomHeadLayer.translateToHead(stack, false);
    }

    // 本地骨架没有肘、膝分段。模型与服务端遗体分开，避免局部旋转污染十段模型。
    private static final class LocalZombie {
        private final HumanoidModel<LivingEntity> model, outer, inner;
        private final ItemRenderer items;
        private final ItemInHandRenderer headItems;

        LocalZombie(EntityRendererProvider.Context context) {
            model = new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE));
            // 只有按完整模型渲染的皮肤会自动应用幼体缩放。
            model.young = false;
            outer = new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR));
            inner = new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE_INNER_ARMOR));
            items = context.getItemRenderer();
            headItems = context.getItemInHandRenderer();
        }

        void render(Mob mob, RagdollBackend.Kind kind, RenderLivingEvent.Pre<?, ?> event) {
            var body = DeathRagdoll.pose(mob, event.getPartialTick());
            var gear = body.gear();
            var stack = event.getPoseStack();
            var buffers = event.getMultiBufferSource();
            int light = event.getPackedLight();
            stack.pushPose();
            try {
                body.transform(mob, stack);
                stack.scale(-1, -1, 1);
                stack.translate(0, -MODEL_ORIGIN, 0);
                body.apply(model);
                model.renderToBuffer(
                        stack,
                        buffers.getBuffer(RenderType.entityCutoutNoCull(ZOMBIE)),
                        light,
                        OverlayTexture.NO_OVERLAY,
                        zombieTint(kind));
                for (var slot :
                        List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
                    var item = gear.slots().get(slot);
                    if (!(item.getItem() instanceof ArmorItem armor)) {
                        if (slot == EquipmentSlot.HEAD && !item.isEmpty()) {
                            stack.pushPose();
                            try {
                                transformHeadItem(model.head, stack);
                                headItems.renderItem(mob, item, ItemDisplayContext.HEAD, false, stack, buffers, light);
                            } finally {
                                stack.popPose();
                            }
                        }
                        continue;
                    }
                    var texture = texture(armor, slot);
                    if (texture == null) continue;
                    var layer = slot == EquipmentSlot.LEGS ? inner : outer;
                    model.copyPropertiesTo(layer);
                    var buffer = ItemRenderer.getArmorFoilBuffer(
                            buffers, RenderType.armorCutoutNoCull(texture), item.hasFoil());
                    for (var piece : pieces(layer, slot))
                        piece.part.render(stack, buffer, light, OverlayTexture.NO_OVERLAY);
                }
                var main = gear.leftHanded() ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
                held(items, mob, model, stack, buffers, light, gear.slots().get(EquipmentSlot.MAINHAND), main);
                held(
                        items,
                        mob,
                        model,
                        stack,
                        buffers,
                        light,
                        gear.slots().get(EquipmentSlot.OFFHAND),
                        main.getOpposite());
            } finally {
                stack.popPose();
            }
        }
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
        VertexConsumer buffer =
                ItemRenderer.getArmorFoilBuffer(buffers, RenderType.armorCutoutNoCull(texture), stackItem.hasFoil());
        for (Piece piece : pieces(model, slot)) {
            renderPiece(piece, pose, stack, buffer, light, -1);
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

    private static void transform(PoseStack stack, Frame pose, Segment segment) {
        Part part = pose.part(segment);
        RagdollSkeleton.Bone bone = SKELETON.bone(segment);
        stack.translate(part.x(), part.y(), part.z());
        stack.mulPose(new Quaternionf(part.rotation()));
        stack.translate(-bone.x(), MODEL_ORIGIN - bone.y(), -bone.z());
        stack.scale(-1, -1, 1);
    }

    private static void renderPiece(
            Piece piece, Frame pose, PoseStack stack, VertexConsumer buffer, int light, int tint) {
        Segment upper = piece.segment;
        Segment lower = null;
        if (upper == Segment.RIGHT_ARM) lower = Segment.RIGHT_FOREARM;
        if (upper == Segment.LEFT_ARM) lower = Segment.LEFT_FOREARM;
        if (upper == Segment.RIGHT_THIGH) lower = Segment.RIGHT_SHIN;
        if (upper == Segment.LEFT_THIGH) lower = Segment.LEFT_SHIN;
        stack.pushPose();
        transform(stack, pose, upper);
        if (lower == null) {
            boolean[] arms = hideArms(piece.part);
            piece.part.render(stack, buffer, light, OverlayTexture.NO_OVERLAY, tint);
            restoreArms(arms, piece.part);
        } else {
            var proximal = stack.last().copy();
            stack.popPose();
            stack.pushPose();
            transform(stack, pose, lower);
            float joint = MODEL_ORIGIN
                    - (SKELETON.bone(upper).y() + SKELETON.bone(lower).y()) / 2;
            var limb = new HumanoidLimbVertices(buffer, proximal, stack.last(), joint);
            piece.part.render(new PoseStack(), limb, light, OverlayTexture.NO_OVERLAY, tint);
        }
        stack.popPose();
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
