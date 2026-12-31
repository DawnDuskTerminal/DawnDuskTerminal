package com.dawnduskterminal.modules.experiment.e056.network;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.e056.client.Experiment056NoteSound;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 一个发声音符的位置、时值、音源、播放音高与音量。
 */
public record Experiment056NotePayload(BlockPos pos, int ticks, Holder<SoundEvent> sound, float pitch, float volume)
        implements CustomPacketPayload {
    public static final Type<Experiment056NotePayload> TYPE = new Type<>(DawnDuskTerminal.id("experiment_056_note"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Experiment056NotePayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC,
                    Experiment056NotePayload::pos,
                    ByteBufCodecs.VAR_INT,
                    Experiment056NotePayload::ticks,
                    SoundEvent.STREAM_CODEC,
                    Experiment056NotePayload::sound,
                    ByteBufCodecs.FLOAT,
                    Experiment056NotePayload::pitch,
                    ByteBufCodecs.FLOAT,
                    Experiment056NotePayload::volume,
                    Experiment056NotePayload::new);

    @Override
    public Type<Experiment056NotePayload> type() {
        return TYPE;
    }

    public static void handle(Experiment056NotePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> Experiment056NoteSound.handle(payload));
    }
}
