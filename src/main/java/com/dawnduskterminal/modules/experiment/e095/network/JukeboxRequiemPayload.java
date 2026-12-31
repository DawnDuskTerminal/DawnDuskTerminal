package com.dawnduskterminal.modules.experiment.e095.network;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.e095.client.JukeboxRequiemSounds;
import com.dawnduskterminal.modules.experiment.registry.JukeboxSongRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import javax.annotation.Nullable;

/** 唱片机定期通报起始曲目，后续曲目仍由各客户端独立选择。 */
public record JukeboxRequiemPayload(ResourceKey<Level> dimension, BlockPos pos, int track)
        implements CustomPacketPayload {
    public static final Type<JukeboxRequiemPayload> TYPE = new Type<>(DawnDuskTerminal.id("jukebox_requiem"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JukeboxRequiemPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ResourceKey.streamCodec(Registries.DIMENSION),
                    JukeboxRequiemPayload::dimension,
                    BlockPos.STREAM_CODEC,
                    JukeboxRequiemPayload::pos,
                    ByteBufCodecs.VAR_INT,
                    JukeboxRequiemPayload::track,
                    JukeboxRequiemPayload::new);

    @Nullable
    public static JukeboxRequiemPayload snapshot(JukeboxBlockEntity jukebox) {
        if (!(jukebox.getLevel() instanceof ServerLevel level)
                || !jukebox.getSongPlayer().isPlaying()) {
            return null;
        }
        int track = level.registryAccess()
                .registryOrThrow(Registries.JUKEBOX_SONG)
                .getResourceKey(jukebox.getSongPlayer().getSong())
                .map(JukeboxSongRegistry::trackOf)
                .orElse(-1);
        return track < 0 ? null : new JukeboxRequiemPayload(level.dimension(), jukebox.getBlockPos(), track);
    }

    @Override
    public Type<JukeboxRequiemPayload> type() {
        return TYPE;
    }

    public static void handle(JukeboxRequiemPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> JukeboxRequiemSounds.refresh(payload, context.connection()));
    }
}
