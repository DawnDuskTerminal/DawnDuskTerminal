package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.trophy.block.ArmorStatueBlock;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 保留原版方块和实体的遮挡，只在交互距离内补充盔甲雕像上半身的选取。 */
@Mixin(GameRenderer.class)
public abstract class GameRendererArmorStatueMixin {
    @ModifyReturnValue(
            method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;",
            at = @At("RETURN"))
    private HitResult ddt$pickArmorStatue(
            HitResult original, Entity camera, double blockReach, double entityReach, float partialTick) {
        Vec3 eye = camera.getEyePosition(partialTick);
        Vec3 end = original.getLocation();
        if (eye.distanceToSqr(end) > blockReach * blockReach) {
            end = eye.add(camera.getViewVector(partialTick).scale(blockReach));
        }
        return ArmorStatueBlock.pick(camera.level(), eye, end, original);
    }
}
