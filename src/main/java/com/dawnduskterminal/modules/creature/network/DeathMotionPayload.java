package com.dawnduskterminal.modules.creature.network;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.client.DeathRagdoll;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Decision;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import com.dawnduskterminal.registry.AttachmentRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;

public record DeathMotionPayload(
        int id,
        UUID uuid,
        Vec3 position,
        Vec3 velocity,
        ResourceLocation dimension,
        Mode mode,
        RagdollBackend backend,
        UUID session,
        UUID ticket,
        ZombieGear gear)
        implements CustomPacketPayload {
    public DeathMotionPayload {
        if (!Decision.valid(mode, backend)
                || (session == null) != (ticket == null)
                || (mode == Mode.CLIENT) != (ticket != null)
                || (gear != null && mode != Mode.CLIENT)) {
            throw new IllegalArgumentException("Invalid death route");
        }
    }

    // 在死亡事件返回后从服务端实体读取最终速度（格/刻），以计入攻击者追加的击退。
    // 与原版 LivingEntity.travel 的移动条件一致，不继承禁用 AI 时积累的挤压速度。
    public static Vec3 effectiveVelocity(LivingEntity source) {
        if (!source.isControlledByLocalInstance()) return Vec3.ZERO;
        Vec3 velocity = source.getDeltaMovement();
        return Double.isFinite(velocity.lengthSqr()) ? velocity : Vec3.ZERO;
    }

    static DeathMotionPayload from(LivingEntity source, Decision decision, UUID session, UUID ticket) {
        Pending pending = source.getExistingDataOrNull(AttachmentRegistry.PENDING_DEATH.get());
        return new DeathMotionPayload(
                source.getId(),
                source.getUUID(),
                source.position(),
                effectiveVelocity(source),
                source.level().dimension().location(),
                decision.route(),
                decision.backend(),
                session,
                ticket,
                pending != null && pending.decision.equals(decision) ? pending.gear : null);
    }

    public static final class Pending {
        private static final Map<Mob, Pending> LOCAL = new IdentityHashMap<>();
        private final LivingDeathEvent event;
        private final ServerLevel level;
        private final Decision decision;
        private final int tick;
        private final ZombieGear gear;
        private boolean sent;

        private Pending(LivingDeathEvent event, ServerLevel level, Decision decision, ZombieGear gear) {
            this.gear = gear;
            this.event = event;
            this.level = level;
            this.decision = decision;
            tick = level.getServer().getTickCount();
        }

        static void requireCompatible(MinecraftServer server, RagdollBackend engine, Mode mode) {
            for (Pending pending : LOCAL.values()) {
                if (pending.level.getServer() == server && !pending.decision.matches(engine, mode)) {
                    throw new IllegalStateException("pending local death requires mutual collision");
                }
            }
        }

        static void expire(MinecraftServer server) {
            LOCAL.entrySet().removeIf(entry -> {
                Mob source = entry.getKey();
                Pending p = entry.getValue();
                return p.level.getServer() == server
                        && (source.isRemoved()
                                || source.level() != p.level
                                || p.event.isCanceled()
                                || server.getTickCount() - p.tick >= 40);
            });
        }

        static void clear(MinecraftServer server) {
            LOCAL.values().removeIf(p -> p.level.getServer() == server);
        }

        static void unload(ServerLevel level) {
            LOCAL.values().removeIf(p -> p.level == level);
        }

        public static Decision capture(Mob source, LivingDeathEvent event, RagdollBackend.Kind kind) {
            // NeoForge 在原版检查 dead 之前发布死亡事件，重复调用 die 不得改变既有决策。
            Pending previous = source.getExistingDataOrNull(AttachmentRegistry.PENDING_DEATH.get());
            if (previous != null && !previous.event.isCanceled()) return null;
            LOCAL.remove(source);
            ServerLevel level = (ServerLevel) source.level();
            Decision decision;
            try {
                decision = RagdollSettings.get(level.getServer()).decide(level.getServer(), kind);
            } catch (IllegalStateException unavailable) {
                DawnDuskTerminal.LOGGER.warn("世界 {} 拒绝死亡模拟：{}", level.dimension(), unavailable.getMessage());
                decision = Decision.DISABLED;
            }
            ZombieGear gear =
                    decision.route() == Mode.CLIENT && kind.standardZombie() ? ZombieGear.capture(source) : null;
            Pending pending = new Pending(event, level, decision, gear);
            source.setData(AttachmentRegistry.PENDING_DEATH, pending);
            if (decision.route() == Mode.CLIENT) LOCAL.put(source, pending);
            return decision;
        }
    }

    public static final Type<DeathMotionPayload> TYPE = new Type<>(DawnDuskTerminal.id("death_motion"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DeathMotionPayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.id);
                b.writeUUID(p.uuid);
                b.writeVec3(p.position);
                b.writeVec3(p.velocity);
                b.writeResourceLocation(p.dimension);
                b.writeEnum(p.mode);
                b.writeNullable(p.backend, (buf, engine) -> buf.writeEnum(engine));
                if (p.mode == Mode.CLIENT) {
                    b.writeUUID(p.session);
                    b.writeUUID(p.ticket);
                    b.writeBoolean(p.gear != null);
                    if (p.gear != null) ZombieGear.CODEC.encode(b, p.gear);
                }
            },
            b -> {
                int id = b.readVarInt();
                UUID uuid = b.readUUID();
                Vec3 position = b.readVec3();
                Vec3 velocity = b.readVec3();
                ResourceLocation dimension = b.readResourceLocation();
                Mode mode = b.readEnum(Mode.class);
                return new DeathMotionPayload(
                        id,
                        uuid,
                        position,
                        velocity,
                        dimension,
                        mode,
                        b.readNullable(buf -> buf.readEnum(RagdollBackend.class)),
                        mode == Mode.CLIENT ? b.readUUID() : null,
                        mode == Mode.CLIENT ? b.readUUID() : null,
                        mode == Mode.CLIENT && b.readBoolean() ? ZombieGear.CODEC.decode(b) : null);
            });

    public static void send(LivingEntity source, Decision decision) {
        ServerLevel level = (ServerLevel) source.level();
        if (decision.route() != Mode.CLIENT) {
            PacketDistributor.sendToPlayersTrackingEntity(source, from(source, decision, null, null));
            return;
        }
        for (var player : level.getChunkSource().chunkMap.getPlayersWatching(source)) {
            try {
                RagdollClients.send(player, source, decision);
            } catch (RuntimeException | LinkageError failure) {
                DawnDuskTerminal.LOGGER.warn(
                        "世界 {} 的 {} 死亡通知未能送达 {}。", level.dimension(), decision.backend(), player.getUUID(), failure);
            }
        }
    }

    // 攻击者可能在 hurt 返回后追加击退。若实体在自身刻内死亡，下一刻开始时 deathTime 可能已递增。
    public static void beforeTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob mob)
                || mob.level().isClientSide
                || !mob.hasData(AttachmentRegistry.PENDING_DEATH)) return;
        Pending pending = mob.getData(AttachmentRegistry.PENDING_DEATH);
        if (pending.event.isCanceled() || !mob.isDeadOrDying() || mob.isRemoved() || mob.level() != pending.level) {
            Pending.LOCAL.remove(mob);
            mob.removeData(AttachmentRegistry.PENDING_DEATH);
        } else if (!pending.sent && pending.decision.route() != Mode.SERVER) {
            pending.sent = true;
            if (pending.decision.route() == Mode.CLIENT && !Pending.LOCAL.remove(mob, pending)) return;
            send(mob, pending.decision);
        }
    }

    public static void handle(DeathMotionPayload p, IPayloadContext context) {
        var level = context.player().level();
        // 原实体消失后，遗体仍可能持有票据。查找实体或回复完成之前须先检查票据。
        if (p.mode == Mode.CLIENT && !DeathRagdoll.acceptsLocal(level, p)) return;
        if (level.dimension().location().equals(p.dimension)
                && level.getEntity(p.id) instanceof Mob mob
                && mob.getUUID().equals(p.uuid)) {
            DeathRagdoll.start(mob, p);
        } else if (p.mode == Mode.CLIENT) {
            context.reply(new RagdollClients.Finished(p.session, p.ticket, false));
        }
    }

    @Override
    public Type<DeathMotionPayload> type() {
        return TYPE;
    }
}
