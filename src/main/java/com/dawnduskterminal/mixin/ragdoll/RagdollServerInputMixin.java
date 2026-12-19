package com.dawnduskterminal.mixin.ragdoll;

import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class RagdollServerInputMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "handlePlayerInput", at = @At("TAIL"))
    private void ddt$recordRagdollInput(ServerboundPlayerInputPacket packet, CallbackInfo ci) {
        RagdollPhysicsWorld.recordInput(
                this.player, packet.getXxa(), packet.getZza(), packet.isJumping(), packet.isShiftKeyDown());
    }
}
