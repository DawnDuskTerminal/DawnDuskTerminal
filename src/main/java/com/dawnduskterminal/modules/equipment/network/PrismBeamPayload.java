package com.dawnduskterminal.modules.equipment.network;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.client.PrismBeamParticles;
import com.dawnduskterminal.modules.equipment.item.PrismStaffItem;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * 棱镜权杖那一发的粒子**参数**：起点、主射线的终点与终点尘团的方块状态，以及每条分射线的同样两项
 *
 * <p>只发十来个点，线段上的光点与终点那团尘都由客户端自己生成（见 {@link PrismBeamParticles}）。
 * 走 {@code sendParticles} 的话一条主射线加五条分射线最多要几百颗粒子、就是几百个包，而且
 * {@code sendParticles} 只发给调用点 32 格内的玩家——射线打满 64 格时，连开枪的人自己都看不到
 * 终点那团尘。客户端自己铺就没有这两个问题
 *
 * <p>方块状态只发注册表 id（与 {@code BlockParticleOption} 的 stream codec 同一个做法），
 * 两边按同步过的注册表还原；0 是空气，客户端据此不画
 */
public record PrismBeamPayload(Vec3 origin, Ray main, List<Ray> splits) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<PrismBeamPayload> TYPE =
            new CustomPacketPayload.Type<>(DawnDuskTerminal.id("prism_beam"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PrismBeamPayload> STREAM_CODEC =
            codec(StreamCodec.of(PrismBeamPayload::writeVec, PrismBeamPayload::readVec));

    /** 双方均支持此消息时，射线坐标保留双精度。 */
    public record Precise(PrismBeamPayload beam) implements CustomPacketPayload {
        public static final Type<Precise> TYPE = new Type<>(DawnDuskTerminal.id("prism_beam_precise"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Precise> STREAM_CODEC = codec(
                        StreamCodec.of(RegistryFriendlyByteBuf::writeVec3, RegistryFriendlyByteBuf::readVec3))
                .map(Precise::new, Precise::beam);

        @Override
        public Type<Precise> type() {
            return TYPE;
        }
    }

    /** 一条射线的终点与终点尘团要用的方块状态 id */
    public record Ray(Vec3 end, int blockStateId) {}

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PrismBeamPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> PrismBeamParticles.spawn(payload));
    }

    private static StreamCodec<RegistryFriendlyByteBuf, PrismBeamPayload> codec(
            StreamCodec<RegistryFriendlyByteBuf, Vec3> position) {
        return StreamCodec.of((buf, beam) -> beam.encode(buf, position), buf -> decode(buf, position));
    }

    private void encode(RegistryFriendlyByteBuf buf, StreamCodec<RegistryFriendlyByteBuf, Vec3> position) {
        position.encode(buf, origin);
        writeRay(buf, position, main);
        buf.writeByte(splits.size());
        for (Ray ray : splits) {
            writeRay(buf, position, ray);
        }
    }

    private static PrismBeamPayload decode(
            RegistryFriendlyByteBuf buf, StreamCodec<RegistryFriendlyByteBuf, Vec3> position) {
        Vec3 origin = position.decode(buf);
        Ray main = readRay(buf, position, origin);
        int count = buf.readUnsignedByte();
        if (count > PrismStaffItem.MAX_SUB_RAYS) {
            throw new DecoderException("Invalid prism beam split count: " + count);
        }
        List<Ray> splits = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            splits.add(readRay(buf, position, main.end()));
        }
        return new PrismBeamPayload(origin, main, List.copyOf(splits));
    }

    private static void writeRay(
            RegistryFriendlyByteBuf buf, StreamCodec<RegistryFriendlyByteBuf, Vec3> position, Ray ray) {
        position.encode(buf, ray.end());
        buf.writeVarInt(ray.blockStateId());
    }

    private static Ray readRay(
            RegistryFriendlyByteBuf buf, StreamCodec<RegistryFriendlyByteBuf, Vec3> position, Vec3 start) {
        Vec3 end = position.decode(buf);
        int stateId = buf.readVarInt();
        // 广播半径大于任一线段的长度，可容纳旧协议的舍入误差。非有限坐标也无法通过此检查。
        double distanceSqr = start.distanceToSqr(end);
        if (!Double.isFinite(distanceSqr)
                || distanceSqr > PrismStaffItem.PARTICLE_RADIUS * PrismStaffItem.PARTICLE_RADIUS
                || stateId < 0) {
            throw new DecoderException("Invalid prism beam ray");
        }
        return new Ray(end, stateId);
    }

    private static void writeVec(RegistryFriendlyByteBuf buf, Vec3 vec) {
        buf.writeFloat((float) vec.x);
        buf.writeFloat((float) vec.y);
        buf.writeFloat((float) vec.z);
    }

    private static Vec3 readVec(RegistryFriendlyByteBuf buf) {
        return new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat());
    }
}
