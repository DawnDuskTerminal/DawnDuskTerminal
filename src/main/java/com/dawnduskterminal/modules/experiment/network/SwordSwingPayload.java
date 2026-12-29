package com.dawnduskterminal.modules.experiment.network;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeCombat;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 客户端仅告知攻击意图。服务端重新核对主手、视线、射程与目标。 */
public record SwordSwingPayload() implements CustomPacketPayload {
    public static final SwordSwingPayload INSTANCE = new SwordSwingPayload();
    public static final Type<SwordSwingPayload> TYPE = new Type<>(DawnDuskTerminal.id("tower_swing"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SwordSwingPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<SwordSwingPayload> type() {
        return TYPE;
    }

    public static void handle(SwordSwingPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) UpgradeCombat.swing(player);
    }
}
