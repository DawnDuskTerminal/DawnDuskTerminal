package com.dawnduskterminal.modules.creature.network;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.client.DeathRagdoll;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import com.dawnduskterminal.registry.ModAttachments;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record DeathMotionPayload(int id, UUID uuid, Vec3 position, Vec3 velocity, Mode mode)
        implements CustomPacketPayload {
    public static final class Pending {
        private final LivingDeathEvent event;
        private final Mode mode;
        private boolean sent;

        private Pending(LivingDeathEvent event, Mode mode) {
            this.event = event;
            this.mode = mode;
        }

        public static boolean capture(Mob source, LivingDeathEvent event, Mode mode) {
            // NeoForge 在原版检查 dead 之前发布死亡事件，重复调用 die 不得改变既有决策。
            Pending previous = source.getExistingDataOrNull(ModAttachments.PENDING_DEATH.get());
            if (previous != null && !previous.event.isCanceled()) return false;
            source.setData(ModAttachments.PENDING_DEATH, new Pending(event, mode));
            return true;
        }
    }

    public static final Type<DeathMotionPayload> TYPE = new Type<>(DawnDuskTerminal.id("death_motion"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DeathMotionPayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.id);
                b.writeUUID(p.uuid);
                b.writeVec3(p.position);
                b.writeVec3(p.velocity);
                b.writeEnum(p.mode);
            },
            b -> new DeathMotionPayload(
                    b.readVarInt(), b.readUUID(), b.readVec3(), b.readVec3(), b.readEnum(Mode.class)));

    public static void send(LivingEntity source, Mode mode) {
        PacketDistributor.sendToPlayersTrackingEntity(
                source,
                new DeathMotionPayload(
                        source.getId(), source.getUUID(), source.position(), source.getDeltaMovement(), mode));
    }

    // 攻击者可能在 hurt 返回后追加击退。若实体在自身刻内死亡，下一刻开始时 deathTime 可能已递增。
    public static void beforeTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob mob)
                || mob.level().isClientSide
                || !mob.hasData(ModAttachments.PENDING_DEATH)) return;
        Pending pending = mob.getData(ModAttachments.PENDING_DEATH);
        if (pending.event.isCanceled() || !mob.isDeadOrDying() || mob.isRemoved()) {
            mob.removeData(ModAttachments.PENDING_DEATH);
        } else if (!pending.sent && pending.mode != Mode.SERVER) {
            pending.sent = true;
            send(mob, pending.mode);
        }
    }

    public static void handle(DeathMotionPayload p, IPayloadContext context) {
        if (context.player().level().getEntity(p.id) instanceof Mob mob
                && mob.getUUID().equals(p.uuid)) {
            DeathRagdoll.start(mob, p.position, p.velocity, p.mode);
        }
    }

    @Override
    public Type<DeathMotionPayload> type() {
        return TYPE;
    }
}
