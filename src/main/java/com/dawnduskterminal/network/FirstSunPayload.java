package com.dawnduskterminal.network;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.ChronoMusic;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 服务端仅向首次进入极昼群系的玩家发送此通知。 */
public record FirstSunPayload() implements CustomPacketPayload {
    public static final FirstSunPayload INSTANCE = new FirstSunPayload();
    public static final Type<FirstSunPayload> TYPE = new Type<>(DawnDuskTerminal.id("first_sun"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FirstSunPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<FirstSunPayload> type() {
        return TYPE;
    }

    public static void handle(FirstSunPayload payload, IPayloadContext context) {
        context.enqueueWork(ChronoMusic::firstDawn);
    }
}
