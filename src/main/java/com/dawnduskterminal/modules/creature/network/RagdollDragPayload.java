package com.dawnduskterminal.modules.creature.network;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 客户端按住右键拖拽遗体时每刻发送的心跳；携带固定段索引，缺少心跳 5 刻后服务端自动松开。 */
public record RagdollDragPayload(int entityId, int part) implements CustomPacketPayload {
    public static final Type<RagdollDragPayload> TYPE = new Type<>(DawnDuskTerminal.id("ragdoll_drag"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RagdollDragPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            RagdollDragPayload::entityId,
            ByteBufCodecs.VAR_INT,
            RagdollDragPayload::part,
            RagdollDragPayload::new);

    @Override
    public Type<RagdollDragPayload> type() {
        return TYPE;
    }

    public static void handle(RagdollDragPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            RagdollPhysicsWorld.dragHeartbeat(player, payload.entityId, payload.part);
        }
    }
}
