package com.dawnduskterminal.modules.trophy.client;

import com.dawnduskterminal.modules.trophy.content.ArmorStatue;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.function.Function;

/** 静止与下落的雕像共用原版装备层。各关节与石质模型的旋转中心及角度一致。 */
final class ArmorStatueEquipment implements RenderLayerParent<ArmorStand, HumanoidModel<ArmorStand>> {
    // 底座高 3 像素，人形高 32 像素，两者一同缩放到两格以内。
    private static final float SCALE = 32.0F / 35.0F;
    private final HumanoidModel<ArmorStand> model;
    private final List<RenderLayer<ArmorStand, HumanoidModel<ArmorStand>>> layers;

    // 预览用的盔甲架从不加入世界。弱引用允许客户端在退出存档后释放原世界。
    private WeakReference<ArmorStand> preview = new WeakReference<>(null);

    ArmorStatueEquipment(EntityModelSet models, ItemInHandRenderer items, ModelManager manager) {
        model = new HumanoidModel<>(models.bakeLayer(ModelLayers.PLAYER));
        model.young = false;
        model.head.xRot = (float) Math.toRadians(12);
        model.hat.copyFrom(model.head);
        model.leftArm.xRot = model.rightArm.xRot = (float) Math.toRadians(-9);
        model.rightArm.zRot = (float) Math.toRadians(7);
        model.leftArm.zRot = -model.rightArm.zRot;
        layers = List.of(
                new HumanoidArmorLayer<>(
                        this,
                        new HumanoidModel<>(models.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                        new HumanoidModel<>(models.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                        manager),
                new ItemInHandLayer<>(this, items),
                new ElytraLayer<>(this, models),
                new CustomHeadLayer<>(this, models, items));
    }

    @Override
    public HumanoidModel<ArmorStand> getModel() {
        return model;
    }

    @Override
    public ResourceLocation getTextureLocation(ArmorStand entity) {
        return ArmorStandRenderer.DEFAULT_SKIN_LOCATION;
    }

    void render(
            Level level,
            Vec3 feet,
            BlockState state,
            Function<EquipmentSlot, ItemStack> equipment,
            float partialTick,
            PoseStack poses,
            MultiBufferSource buffers,
            int light) {
        ArmorStand stand = preview.get();
        if (stand == null || stand.level() != level) {
            stand = new ArmorStand(EntityType.ARMOR_STAND, level);
            preview = new WeakReference<>(stand);
        }
        boolean empty = true;
        for (EquipmentSlot slot : ArmorStatue.SLOTS) {
            ItemStack stack = equipment.apply(slot);
            if (stack != stand.getItemBySlot(slot)) {
                stand.setItemSlot(slot, stack);
            }
            empty &= stack.isEmpty();
        }
        if (empty) return;

        float yaw = state.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot();
        stand.moveTo(feet, yaw, 0);
        stand.tickCount = (int) level.getGameTime();
        poses.pushPose();
        poses.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        poses.scale(-SCALE, -SCALE, SCALE);
        poses.translate(0, -27.0 / 16.0, 0);
        for (var layer : layers) {
            layer.render(poses, buffers, light, stand, 0, 0, partialTick, stand.tickCount + partialTick, 0, 0);
        }
        poses.popPose();
    }
}
