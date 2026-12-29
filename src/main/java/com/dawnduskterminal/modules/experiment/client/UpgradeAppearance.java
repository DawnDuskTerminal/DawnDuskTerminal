package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.content.Experiment037;
import com.dawnduskterminal.modules.experiment.content.Experiment038;
import com.dawnduskterminal.modules.experiment.content.Experiment040;
import com.dawnduskterminal.modules.experiment.content.Experiment041;
import com.dawnduskterminal.modules.experiment.upgrade.TowerGuard;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

public final class UpgradeAppearance implements IClientItemExtensions {
    private UpgradeAppearance() {}

    public static void hands(RegisterClientExtensionsEvent event) {
        event.registerItem(
                new UpgradeAppearance(),
                Experiment036.ITEM.get(),
                Experiment037.ITEM.get(),
                Experiment038.ITEM.get(),
                Experiment040.ITEM.get(),
                Experiment041.ITEM.get());
    }

    @Override
    public boolean applyForgeHandTransform(
            PoseStack pose,
            LocalPlayer player,
            HumanoidArm arm,
            ItemStack stack,
            float partialTick,
            float equipProgress,
            float swingProgress) {
        if (!guarding(player, arm, stack)) return false;
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float t = Mth.clamp((player.getTicksUsingItem() + partialTick) / 3.0F, 0.0F, 1.0F);
        pose.translate(side * (0.56F - t * 0.24F), -0.52F + t * 0.26F - equipProgress * 0.6F, -0.72F);
        // 抵消原版手持模型的侧转，使剑身横置于视野前方。
        pose.mulPose(Axis.YP.rotationDegrees(side * -12.0F * t));
        pose.mulPose(Axis.ZP.rotationDegrees(side * 94.0F * t));
        pose.mulPose(Axis.YP.rotationDegrees(side * 90.0F * t));
        return true;
    }

    private static boolean guarding(LivingEntity user, HumanoidArm arm, ItemStack stack) {
        return user.isUsingItem()
                && (arm == user.getMainArm()) == (user.getUsedItemHand() == InteractionHand.MAIN_HAND)
                && TowerGuard.enabled(stack);
    }

    public static void poseHeldItem(PoseStack pose, LivingEntity user, ItemStack stack, HumanoidArm arm) {
        if (guarding(user, arm, stack)) {
            pose.mulPose(Axis.ZP.rotationDegrees(arm == HumanoidArm.RIGHT ? 60.0F : -60.0F));
        }
    }
}
