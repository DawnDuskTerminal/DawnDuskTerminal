package com.dawnduskterminal.mixin;

import com.dawnduskterminal.film.FilmShared;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 拍摄期间把指定物品实体的自转改为 2 秒一圈。 */
@Mixin(ItemEntityRenderer.class)
public abstract class FilmItemSpinMixin {
    @Redirect(
            method = "render",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;getSpin(F)F"))
    private float ddtfilm$spin(ItemEntity entity, float partialTicks) {
        if (FilmShared.active && entity.getId() == FilmShared.spinEntityId) {
            return (entity.getAge() + partialTicks) * ((float) (Math.PI * 2.0) / 40.0F);
        }
        return entity.getSpin(partialTicks);
    }
}
