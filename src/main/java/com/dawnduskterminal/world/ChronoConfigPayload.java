package com.dawnduskterminal.world;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.config.DdtConfig.ChronoConfig;
import com.dawnduskterminal.config.DdtConfig.SkyLightConfig;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ChronoConfigPayload(ChronoConfig config) implements CustomPacketPayload {
    public static final Type<ChronoConfigPayload> TYPE = new Type<>(DawnDuskTerminal.id("chrono_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChronoConfigPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                ChronoConfig config = payload.config();
                SkyLightConfig light = config.skyLight();
                buffer.writeDouble(config.maxDistance());
                buffer.writeDouble(config.sunAngleMax());
                buffer.writeBoolean(light.byDistance());
                buffer.writeByte(light.day());
                buffer.writeByte(light.center());
                buffer.writeByte(light.night());
            },
            buffer -> {
                double distance = buffer.readDouble();
                double angle = buffer.readDouble();
                int byDistance = buffer.readUnsignedByte();
                if (byDistance > 1) {
                    throw new DecoderException("Invalid sky light mode");
                }
                try {
                    SkyLightConfig light = new SkyLightConfig(
                            byDistance == 1,
                            buffer.readUnsignedByte(),
                            buffer.readUnsignedByte(),
                            buffer.readUnsignedByte());
                    return new ChronoConfigPayload(new ChronoConfig(distance, angle, light));
                } catch (IllegalArgumentException error) {
                    throw new DecoderException("Rejected invalid chrono configuration from the server", error);
                }
            });

    @Override
    public Type<ChronoConfigPayload> type() {
        return TYPE;
    }

    public static void handle(ChronoConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ChronoLineState.CLIENT.acceptConfig(context.connection(), payload.config()));
    }
}
