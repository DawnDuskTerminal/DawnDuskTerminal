package com.dawnduskterminal.modules.creature.network;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.client.DeathRagdoll;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record DeathMotionPayload(int id, UUID uuid, Vec3 position, Vec3 velocity) implements CustomPacketPayload {
    public static final Type<DeathMotionPayload> TYPE = new Type<>(DawnDuskTerminal.id("death_motion"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DeathMotionPayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.id);
                b.writeUUID(p.uuid);
                b.writeVec3(p.position);
                b.writeVec3(p.velocity);
            },
            b -> new DeathMotionPayload(b.readVarInt(), b.readUUID(), b.readVec3(), b.readVec3()));

    // 攻击者可能在 hurt 返回后追加击退。首次死亡刻开始时，移动与阻力尚未消耗这部分速度。
    public static void beforeTick(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Mob mob
                && !mob.level().isClientSide
                && mob.deathTime == 0
                && mob.isDeadOrDying()
                && BuiltInRegistries.ENTITY_TYPE
                        .getKey(mob.getType())
                        .getNamespace()
                        .equals(DawnDuskTerminal.MOD_ID)) {
            PacketDistributor.sendToPlayersTrackingEntity(
                    mob, new DeathMotionPayload(mob.getId(), mob.getUUID(), mob.position(), mob.getDeltaMovement()));
        }
    }

    public static void handle(DeathMotionPayload p, IPayloadContext context) {
        if (context.player().level().getEntity(p.id) instanceof Mob mob
                && mob.getUUID().equals(p.uuid)) {
            DeathRagdoll.start(mob, p.position, p.velocity);
        }
    }

    @Override
    public Type<DeathMotionPayload> type() {
        return TYPE;
    }
}
