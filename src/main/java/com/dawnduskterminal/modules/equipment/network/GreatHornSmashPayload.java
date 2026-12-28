package com.dawnduskterminal.modules.equipment.network;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.item.SmashParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/** 每次吹奏仅同步实际命中目标的落点，同一方块上的多个目标共用一次重锤效果。 */
public record GreatHornSmashPayload(List<BlockPos> impacts) implements CustomPacketPayload {
    public static final Type<GreatHornSmashPayload> TYPE = new Type<>(DawnDuskTerminal.id("great_horn_smash"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GreatHornSmashPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()),
                    GreatHornSmashPayload::impacts,
                    GreatHornSmashPayload::new);

    @Override
    public Type<GreatHornSmashPayload> type() {
        return TYPE;
    }

    public static void handle(GreatHornSmashPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (payload.impacts.isEmpty()) return;
            // 大号角每秒发动四次。多个落点分摊粒子数量，避免连续命中时遮挡视野。
            int power = Math.max(24, 180 / payload.impacts.size());
            for (BlockPos ground : payload.impacts) {
                SmashParticles.spawn(context.player().level(), ground, power);
            }
        });
    }
}
