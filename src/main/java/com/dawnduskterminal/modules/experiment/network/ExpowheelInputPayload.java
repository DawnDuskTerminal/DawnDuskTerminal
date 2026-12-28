package com.dawnduskterminal.modules.experiment.network;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.entity.ExpowheelRingEntity;
import com.dawnduskterminal.modules.experiment.item.ExpowheelRingItem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 客户端只报告攻击键状态。持物、轨道和伤害均由服务端确定。 */
public enum ExpowheelInputPayload implements CustomPacketPayload {
    PRESS,
    HOLD,
    RELEASE;

    public static final Type<ExpowheelInputPayload> TYPE = new Type<>(DawnDuskTerminal.id("expowheel_input"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ExpowheelInputPayload> CODEC = StreamCodec.of(
            (buffer, state) -> buffer.writeEnum(state), buffer -> buffer.readEnum(ExpowheelInputPayload.class));

    @Override
    public Type<ExpowheelInputPayload> type() {
        return TYPE;
    }

    public static void handle(ExpowheelInputPayload state, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        if (state == RELEASE) {
            var ring = ExpowheelRingEntity.active(player);
            if (ring != null) ring.setHeld(false);
        } else {
            ExpowheelRingItem.attack(player, state == HOLD);
        }
    }
}
