package com.dawnduskterminal.modules.equipment.client;

import com.dawnduskterminal.modules.equipment.registry.EquipmentRegistry;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * 䤧护甲的翼冠、肩甲和腿饰。
 * 保留原版骨架、动作与分槽可见性，附加部件使用贴图右上角原帽层的区域。
 */
public final class FacetedArmorModel implements IClientItemExtensions {
    private final HumanoidModel<LivingEntity> outer = bake(false);
    private final HumanoidModel<LivingEntity> inner = bake(true);

    private FacetedArmorModel() {}

    public static void register(RegisterClientExtensionsEvent event) {
        Item[] armor = EquipmentRegistry.sets().get("hui").items().stream()
                .map(holder -> holder.get())
                .filter(ArmorItem.class::isInstance)
                .toArray(Item[]::new);
        event.registerItem(new FacetedArmorModel(), armor);
    }

    @Override
    public HumanoidModel<?> getHumanoidArmorModel(
            LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
        return slot == EquipmentSlot.LEGS ? inner : outer;
    }

    private static HumanoidModel<LivingEntity> bake(boolean leggings) {
        MeshDefinition mesh = HumanoidArmorModel.createBodyLayer(new CubeDeformation(leggings ? 0.5F : 1.0F));
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        if (!leggings) {
            jewel(root.getChild("head"), 0, -6.5F, -5.4F);
            jewel(root.getChild("body"), 0, 4.0F, -3.45F);
        }
        for (int sign : new int[] {-1, 1}) {
            String side = sign > 0 ? "left" : "right";
            PartDefinition leg = root.getChild(side + "_leg");
            if (leggings) {
                leg.addOrReplaceChild(
                        "knee",
                        CubeListBuilder.create().texOffs(50, 8).addBox(-2, -1, -1, 4, 3, 2),
                        PartPose.offsetAndRotation(sign * 0.2F, 4.6F, -2.45F, -0.18F, 0, 0));
                fin(leg, "hip", sign * 2.4F, 1, 0, sign, 0.34F);
                continue;
            }
            PartDefinition head = root.getChild("head");
            PartDefinition arm = root.getChild(side + "_arm");
            head.addOrReplaceChild(
                    side + "_crest",
                    CubeListBuilder.create().texOffs(32, 0).addBox(-1, -5, -1.5F, 2, 5, 3),
                    PartPose.offsetAndRotation(sign * 4.6F, -5.5F, -2, -0.35F, 0, sign * 0.44F));
            arm.addOrReplaceChild(
                    "pauldron",
                    CubeListBuilder.create().texOffs(32, 8).addBox(-2, -1.5F, -2, 4, 3, 4, new CubeDeformation(1.22F)),
                    PartPose.offsetAndRotation(sign * 1.5F, -0.9F, 0, 0, 0, sign * -0.26F));
            fin(head, side + "_wing", sign * 5.1F, -7.5F, 0, sign, 0.72F);
            fin(arm, "wing", sign * 4.3F, -2.0F, 0, sign, 0.45F);
            fin(leg, "spur", sign * 2.7F, 7, 0, sign, 0.36F);
        }
        return new HumanoidArmorModel<>(LayerDefinition.create(mesh, 64, 32).bakeRoot());
    }

    private static void jewel(PartDefinition part, float x, float y, float z) {
        part.addOrReplaceChild(
                "jewel",
                CubeListBuilder.create().texOffs(44, 0).addBox(-1.5F, -1.5F, -0.5F, 3, 3, 1),
                PartPose.offsetAndRotation(x, y, z, 0, 0, (float) Math.PI / 4));
    }

    private static void fin(PartDefinition part, String name, float x, float y, float z, int sign, float tilt) {
        part.addOrReplaceChild(
                name,
                CubeListBuilder.create().texOffs(52, 0).addBox(-1.5F, -1, -1, 3, 5, 2),
                PartPose.offsetAndRotation(x, y, z, -0.16F, 0, -sign * tilt));
    }
}
