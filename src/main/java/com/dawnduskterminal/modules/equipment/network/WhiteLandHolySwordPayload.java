package com.dawnduskterminal.modules.equipment.network;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.client.WhiteLandHolySwordPose;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import javax.annotation.Nullable;

/** 每条消息对应一把短剑，起点与终点是此次刺击选定的世界坐标。 */
public record WhiteLandHolySwordPayload(
        int entityId,
        int number,
        Vec3 start,
        Vec3 end,
        boolean foil,
        @Nullable Impact impact) implements CustomPacketPayload {
    /** 命中时记录方块状态，以便观察者在飞行结束时播放对应材质的反馈。 */
    public record Impact(BlockPos pos, Direction face, BlockState state, float fraction) {
        private static void encode(FriendlyByteBuf buffer, Impact impact) {
            buffer.writeBlockPos(impact.pos);
            buffer.writeEnum(impact.face);
            buffer.writeVarInt(Block.getId(impact.state));
            buffer.writeFloat(impact.fraction);
        }

        private static Impact decode(FriendlyByteBuf buffer) {
            return new Impact(
                    buffer.readBlockPos(),
                    buffer.readEnum(Direction.class),
                    Block.stateById(buffer.readVarInt()),
                    buffer.readFloat());
        }
    }

    public static final Type<WhiteLandHolySwordPayload> TYPE =
            new Type<>(DawnDuskTerminal.id("white_land_holy_sword_thrust"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WhiteLandHolySwordPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.entityId);
                buffer.writeVarInt(payload.number);
                buffer.writeVec3(payload.start);
                buffer.writeVec3(payload.end);
                buffer.writeBoolean(payload.foil);
                buffer.writeNullable(payload.impact, Impact::encode);
            },
            buffer -> new WhiteLandHolySwordPayload(
                    buffer.readVarInt(),
                    buffer.readVarInt(),
                    buffer.readVec3(),
                    buffer.readVec3(),
                    buffer.readBoolean(),
                    buffer.readNullable(Impact::decode)));

    public static void send(Player player, Vec3 start, Vec3 end, int number, @Nullable Impact impact) {
        var blade = new WhiteLandHolySwordPayload(
                player.getId(), number, start, end, player.getUseItem().hasFoil(), impact);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, blade);
    }

    public static void handle(WhiteLandHolySwordPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> WhiteLandHolySwordPose.spawn(payload));
    }

    @Override
    public Type<WhiteLandHolySwordPayload> type() {
        return TYPE;
    }
}
