package com.dawnduskterminal.mixin.ragdoll;

import com.dawnduskterminal.modules.creature.client.DeathRagdoll;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class RagdollLocalPlayerInputMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void ddt$sendRagdollInput(CallbackInfo ci) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (self.connection != null && self.input != null && DeathRagdoll.shouldSendInput(self)) {
            self.connection.send(
                    new ServerboundPlayerInputPacket(self.xxa, self.zza, self.input.jumping, self.input.shiftKeyDown));
        }
    }
}
