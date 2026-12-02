package com.dawnduskterminal.modules.equipment.client;

import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/** 沿用长矛举起时的三段动作，持续引导期间保持前伸姿态。 */
public final class TearsOfBloodPose implements IClientItemExtensions {
    private static float progress(LivingEntity user, float partial) {
        return Mth.clamp((user.getTicksUsingItem() + partial) / 10F, 0F, 1F);
    }

    private static float phase(float progress, float start, float end) {
        return Mth.clamp((progress - start) / (end - start), 0F, 1F);
    }

    @Override
    public boolean applyForgeHandTransform(
            PoseStack pose,
            LocalPlayer player,
            HumanoidArm arm,
            ItemStack stack,
            float partial,
            float equip,
            float swing) {
        HumanoidArm activeArm = player.getUsedItemHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        if (!player.isUsingItem() || arm != activeArm || !player.getUseItem().is(Weapons.TEARS_OF_BLOOD.get()))
            return false;
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float t = progress(player, partial);
        float first = phase(t, 0, 0.5F);
        float middle = phase(t, 0.5F, 0.8F);
        float last = phase(t, 0.8F, 1);
        pose.translate(
                side * (0.56F + t * 0.15F - last * 0.05F),
                -0.52F - equip * 0.6F - t * 0.075F + middle * 0.075F,
                -0.72F + 0.05F * (first - last));
        float u = 2 * t - (t < 0.5F ? 0 : 2);
        float back = t < 0.5F ? u * u * (3.59491F * u - 2.59491F) / 2 : (u * u * (3.59491F * u + 2.59491F) + 2) / 2;
        pose.rotateAround(Axis.XP.rotationDegrees(-65 * back), 0, 0.1F, 0);
        pose.rotateAround(Axis.YN.rotationDegrees(-side * 90 * phase(t, 0.5F, 0.55F)), side * 0.15F, 0, 0);
        return true;
    }

    public static void poseArm(HumanoidModel<?> model, LivingEntity entity, float partial) {
        if (!entity.getUseItem().is(Weapons.TEARS_OF_BLOOD.get())) return;
        boolean right =
                (entity.getMainArm() == HumanoidArm.RIGHT) == (entity.getUsedItemHand() == InteractionHand.MAIN_HAND);
        ModelPart arm = right ? model.rightArm : model.leftArm;
        float t = progress(entity, partial);
        arm.yRot = Mth.clamp(model.head.yRot + (right ? -0.1F : 0.1F), -Mth.PI / 3, Mth.PI / 3);
        arm.xRot = Mth.clamp(model.head.xRot - Mth.HALF_PI + 0.8F, -2 * Mth.PI / 3, Mth.PI / 6)
                + Mth.DEG_TO_RAD * (-40 * phase(t, 0, 0.5F) + 30 * phase(t, 0.5F, 0.8F) - 20 * phase(t, 0.8F, 1));
    }

    public static void poseHeldItem(
            PoseStack pose, LivingEntity entity, ItemStack stack, HumanoidArm arm, float partial) {
        if (entity.getUseItem() != stack || !stack.is(Weapons.TEARS_OF_BLOOD.get())) return;
        float t = progress(entity, partial);
        pose.translate(0, 0, -0.35F * t);
        pose.rotateAround(Axis.XN.rotationDegrees(70 * t), 0, -0.03125F, 0.125F);
        pose.rotateAround(Axis.YP.rotationDegrees((arm == HumanoidArm.RIGHT ? 90 : -90) * t), 0, 0, 0.125F);
    }
}
