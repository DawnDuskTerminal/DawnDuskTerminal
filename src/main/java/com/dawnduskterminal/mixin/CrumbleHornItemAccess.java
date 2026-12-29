package com.dawnduskterminal.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import twilightforest.item.CrumbleHornItem;

/** 大号角只复用方块粉碎逻辑，吹奏声由客户端连续播放。 */
@Mixin(CrumbleHornItem.class)
public interface CrumbleHornItemAccess {
    @Invoker("doCrumble")
    void ddt$doCrumble(ServerLevel level, LivingEntity user, ItemStack stack);
}
