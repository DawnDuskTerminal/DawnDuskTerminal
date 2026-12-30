package com.dawnduskterminal.modules.experiment.network;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.client.TowerToolTrapSound;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Map;
import java.util.WeakHashMap;

/** 服务端确认远程操作后，通知附近玩家延长该工具的循环音效。 */
public record TowerToolPulsePayload(int playerId) implements CustomPacketPayload {
    private static final Map<ServerPlayer, Integer> LAST_PULSE = new WeakHashMap<>();
    public static final Type<TowerToolPulsePayload> TYPE = new Type<>(DawnDuskTerminal.id("tower_tool_pulse"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TowerToolPulsePayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, TowerToolPulsePayload::playerId, TowerToolPulsePayload::new);

    @Override
    public Type<TowerToolPulsePayload> type() {
        return TYPE;
    }

    /** 同一刻挖掘方块并牵引多件掉落物时只需续播一次。 */
    public static void send(ServerPlayer player) {
        if (player.isSilent()) return;
        Integer last = LAST_PULSE.put(player, player.tickCount);
        if (last != null && last == player.tickCount) return;
        PacketDistributor.sendToPlayersNear(
                player.serverLevel(),
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                20.0D,
                new TowerToolPulsePayload(player.getId()));
    }

    public static void handle(TowerToolPulsePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> TowerToolTrapSound.pulse(payload.playerId()));
    }
}
