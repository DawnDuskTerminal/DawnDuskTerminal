package com.dawnduskterminal.modules.experiment.network;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.client.TowerToolTrapSound;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 服务端确认远程操作后，通知附近玩家延长该工具的循环音效。 */
public record TowerToolPulsePayload(int playerId) implements CustomPacketPayload {
    public static final Type<TowerToolPulsePayload> TYPE = new Type<>(DawnDuskTerminal.id("tower_tool_pulse"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TowerToolPulsePayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, TowerToolPulsePayload::playerId, TowerToolPulsePayload::new);

    @Override
    public Type<TowerToolPulsePayload> type() {
        return TYPE;
    }

    public static void handle(TowerToolPulsePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> TowerToolTrapSound.pulse(payload.playerId()));
    }
}
