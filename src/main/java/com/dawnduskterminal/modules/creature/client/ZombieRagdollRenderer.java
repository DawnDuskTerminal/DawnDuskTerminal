package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.util.List;

@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID, value = Dist.CLIENT)
public final class ZombieRagdollRenderer {
    private static final ResourceLocation ZOMBIE =
            ResourceLocation.withDefaultNamespace("textures/entity/zombie/zombie.png");
    private static ZombieRagdollRenderer renderer;
    private final HumanoidModel<LivingEntity> model, outer, inner;
    private final ItemRenderer items;
    private final ItemInHandRenderer headItems;

    private ZombieRagdollRenderer(EntityRendererProvider.Context context) {
        model = new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE));
        model.young = false;
        outer = new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR));
        inner = new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE_INNER_ARMOR));
        items = context.getItemRenderer();
        headItems = context.getItemInHandRenderer();
    }

    @SubscribeEvent
    public static void bakeLocal(EntityRenderersEvent.AddLayers event) {
        renderer = new ZombieRagdollRenderer(event.getContext());
    }

    static boolean ready() {
        return renderer != null;
    }

    @SubscribeEvent
    public static void replaceOriginal(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity() instanceof Mob mob) || !DeathRagdoll.active(mob)) return;
        var body = DeathRagdoll.pose(mob, event.getPartialTick());
        if (body.gear() == null) return;
        renderer.render(mob, body, event);
        event.setCanceled(true);
    }

    static int zombieTint(RagdollKind kind) {
        return kind == RagdollKind.LOYAL_ZOMBIE ? 0xff3fff3f : -1;
    }

    static void transformHeadItem(ModelPart head, PoseStack stack) {
        head.translateAndRotate(stack);
        CustomHeadLayer.translateToHead(stack, false);
    }

    private void render(Mob mob, DeathRagdoll body, RenderLivingEvent.Pre<?, ?> event) {
        var gear = body.gear();
        var stack = event.getPoseStack();
        var buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        stack.pushPose();
        try {
            body.transform(mob, stack);
            stack.scale(-1, -1, 1);
            stack.translate(0, -1.501F, 0);
            body.apply(model);
            model.renderToBuffer(
                    stack,
                    buffers.getBuffer(RenderType.entityCutoutNoCull(ZOMBIE)),
                    light,
                    OverlayTexture.NO_OVERLAY,
                    zombieTint(RagdollKind.of(mob)));
            for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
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
                var layers = armor.getMaterial().value().layers();
                if (layers.isEmpty()) continue;
                var texture = layers.getFirst().texture(slot == EquipmentSlot.LEGS);
                var layer = slot == EquipmentSlot.LEGS ? inner : outer;
                model.copyPropertiesTo(layer);
                var buffer =
                        ItemRenderer.getArmorFoilBuffer(buffers, RenderType.armorCutoutNoCull(texture), item.hasFoil());
                for (var piece : pieces(layer, slot)) piece.render(stack, buffer, light, OverlayTexture.NO_OVERLAY);
            }
            var main = gear.leftHanded() ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
            held(mob, stack, buffers, light, gear.slots().get(EquipmentSlot.MAINHAND), main);
            held(mob, stack, buffers, light, gear.slots().get(EquipmentSlot.OFFHAND), main.getOpposite());
        } finally {
            stack.popPose();
        }
    }

    private static List<ModelPart> pieces(HumanoidModel<LivingEntity> model, EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> List.of(model.head);
            case CHEST -> List.of(model.body, model.rightArm, model.leftArm);
            case LEGS -> List.of(model.body, model.rightLeg, model.leftLeg);
            case FEET -> List.of(model.rightLeg, model.leftLeg);
            default -> List.of();
        };
    }

    private void held(Mob mob, PoseStack stack, MultiBufferSource buffers, int light, ItemStack item, HumanoidArm arm) {
        if (item.isEmpty()) return;
        boolean left = arm == HumanoidArm.LEFT;
        ItemDisplayContext context =
                left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        stack.pushPose();
        try {
            (left ? model.leftArm : model.rightArm).translateAndRotate(stack);
            stack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            stack.mulPose(Axis.YP.rotationDegrees(180.0F));
            stack.translate((left ? -1 : 1) / 16.0F, 0.125F, -0.625F);
            items.renderStatic(
                    null,
                    item,
                    context,
                    left,
                    stack,
                    buffers,
                    mob.level(),
                    light,
                    OverlayTexture.NO_OVERLAY,
                    mob.getId() + context.ordinal());
        } finally {
            stack.popPose();
        }
    }
}
