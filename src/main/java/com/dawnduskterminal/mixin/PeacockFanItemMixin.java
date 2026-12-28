package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.equipment.item.DeadMansFeatherFanItem;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import twilightforest.item.PeacockFanItem;

import java.util.List;

@Mixin(PeacockFanItem.class)
abstract class PeacockFanItemMixin {
    /** 原型仅在分发云团粒子时遍历玩家。死人羽扇的粒子由射弹独立生成。 */
    @ModifyExpressionValue(
            method = "use",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;players()Ljava/util/List;"))
    private List<ServerPlayer> ddt$cloudRecipients(List<ServerPlayer> players) {
        return (Object) this instanceof DeadMansFeatherFanItem ? List.of() : players;
    }
}
