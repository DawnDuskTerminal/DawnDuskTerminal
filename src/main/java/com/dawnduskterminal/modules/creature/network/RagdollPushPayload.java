package com.dawnduskterminal.modules.creature.network;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 接触在世界刻末结算。玩家的客户端速度可能已经包含服务端不再保留的原版击退。 */
public record RagdollPushPayload(float x, float z) implements CustomPacketPayload {
    public static final Type<RagdollPushPayload> TYPE = new Type<>(DawnDuskTerminal.id("ragdoll_push"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RagdollPushPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT,
            RagdollPushPayload::x,
            ByteBufCodecs.FLOAT,
            RagdollPushPayload::z,
            RagdollPushPayload::new);

    @Override
    public Type<RagdollPushPayload> type() {
        return TYPE;
    }

    public static void send(ServerPlayer player, Vec3 impulse) {
        if (player.hurtMarked) {
            // 原版仍有待发的整份速度。立即同步合并结果，避免下一刻玩家移动覆盖击退或重复发送增量。
            player.serverLevel()
                    .getChunkSource()
                    .broadcastAndSend(player, new ClientboundSetEntityMotionPacket(player));
            player.hurtMarked = false;
        } else {
            PacketDistributor.sendToPlayer(player, new RagdollPushPayload((float) impulse.x, (float) impulse.z));
        }
    }

    public static void handle(RagdollPushPayload payload, IPayloadContext context) {
        context.player().push(payload.x, 0, payload.z);
    }
}
