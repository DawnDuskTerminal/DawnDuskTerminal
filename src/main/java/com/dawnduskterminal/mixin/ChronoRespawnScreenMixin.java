package com.dawnduskterminal.mixin;

import com.dawnduskterminal.registry.DimensionRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** 死亡后跨越晨昏线重生时，等待目标区块的界面沿用切换世界时所选的画面。 */
@Mixin(ClientPacketListener.class)
public abstract class ChronoRespawnScreenMixin {
    @ModifyArgs(
            method = "handleRespawn",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;startWaitingForNewLevel("
                                    + "Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/client/multiplayer/ClientLevel;"
                                    + "Lnet/minecraft/client/gui/screens/ReceivingLevelScreen$Reason;"
                                    + "Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/resources/ResourceKey;)V",
                            remap = false))
    private void ddt$keepChronoRespawnScreen(Args args) {
        if (args.get(3) != null || args.get(4) != null) {
            return;
        }
        ClientLevel destination = args.get(1);
        ResourceKey<Level> from = Minecraft.getInstance().player.level().dimension();
        ResourceKey<Level> to = destination.dimension();
        if (to != from && (from == DimensionRegistry.CHRONO || to == DimensionRegistry.CHRONO)) {
            args.set(3, to);
            args.set(4, from);
        }
    }
}
