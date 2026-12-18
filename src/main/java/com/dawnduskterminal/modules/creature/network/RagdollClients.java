package com.dawnduskterminal.modules.creature.network;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.client.DeathRagdoll;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Decision;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;

/** 连接的能力与在途事件由服务端主线程维护。客户端只可确认本连接收到的票据。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class RagdollClients {
    public static final int LOCAL_LIFETIME = 200;
    public static final int FLOATING_LIFETIME = 600;
    private static final int REPLY_GRACE = 400;
    private static final Map<ServerGamePacketListenerImpl, Session> SESSIONS = new IdentityHashMap<>();

    private RagdollClients() {}

    public enum Result {
        AVAILABLE,
        CONFLICTING_MOD,
        UNSUPPORTED_PLATFORM,
        INITIALIZATION_FAILED,
        SOLVER_FAILED
    }

    public record Probe(UUID session, ResourceLocation dimension, boolean clear) implements CustomPacketPayload {
        public static final Type<Probe> TYPE = new Type<>(DawnDuskTerminal.id("ragdoll_probe"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Probe> CODEC = StreamCodec.of(
                (b, p) -> {
                    b.writeUUID(p.session);
                    b.writeResourceLocation(p.dimension);
                    b.writeBoolean(p.clear);
                },
                b -> new Probe(b.readUUID(), b.readResourceLocation(), b.readBoolean()));

        public static void handle(Probe probe, IPayloadContext context) {
            var level = context.player().level();
            if (level.dimension().location().equals(probe.dimension)) context.reply(DeathRagdoll.probe(level, probe));
        }

        @Override
        public Type<Probe> type() {
            return TYPE;
        }
    }

    public record Report(UUID session, Result rapier, Result frostfleee, Result jolt) implements CustomPacketPayload {
        public static final Type<Report> TYPE = new Type<>(DawnDuskTerminal.id("ragdoll_report"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Report> CODEC = StreamCodec.of(
                (b, p) -> {
                    b.writeUUID(p.session);
                    b.writeEnum(p.rapier);
                    b.writeEnum(p.frostfleee);
                    b.writeEnum(p.jolt);
                },
                b -> new Report(
                        b.readUUID(), b.readEnum(Result.class), b.readEnum(Result.class), b.readEnum(Result.class)));

        public static void handle(Report report, IPayloadContext context) {
            Session session = RagdollClients.session((ServerPlayer) context.player());
            if (session != null) session.accept(report);
        }

        @Override
        public Type<Report> type() {
            return TYPE;
        }
    }

    public record Finished(UUID session, UUID ticket, boolean failed) implements CustomPacketPayload {
        public static final Type<Finished> TYPE = new Type<>(DawnDuskTerminal.id("ragdoll_finished"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Finished> CODEC = StreamCodec.of(
                (b, p) -> {
                    b.writeUUID(p.session);
                    b.writeUUID(p.ticket);
                    b.writeBoolean(p.failed);
                },
                b -> new Finished(b.readUUID(), b.readUUID(), b.readBoolean()));

        public static void handle(Finished finished, IPayloadContext context) {
            Session session = RagdollClients.session((ServerPlayer) context.player());
            if (session != null) session.finish(finished);
        }

        @Override
        public Type<Finished> type() {
            return TYPE;
        }
    }

    private record Ticket(RagdollBackend backend, int tick, int timeout) {}

    static final class Session {
        final ServerLevel level;
        final UUID id = UUID.randomUUID();
        private final int start;
        private final Map<UUID, Ticket> tickets = new HashMap<>();
        private Report report;
        private boolean timedOut;

        Session(ServerLevel level, int start) {
            this.level = level;
            this.start = start;
        }

        void accept(Report reply) {
            if (!timedOut && report == null && id.equals(reply.session)) report = reply;
        }

        void require(RagdollBackend engine) {
            if (timedOut) throw new IllegalStateException("client timed out; reconnect or clear corpses");
            if (report == null) throw new IllegalStateException("awaiting client capability report");
            Result result = switch (engine) {
                case RAPIER -> report.rapier;
                case FROSTFLEEE -> report.frostfleee;
                case JOLT -> report.jolt;
            };
            if (result != Result.AVAILABLE) throw new IllegalStateException(engine.id() + ": " + result);
            requireCompatible(engine, Mode.CLIENT);
        }

        void requireCompatible(RagdollBackend engine, Mode mode) {
            if (timedOut && report != null)
                throw new IllegalStateException("client timed out; reconnect or clear corpses");
            for (Ticket ticket : tickets.values()) {
                if (mode != Mode.CLIENT || ticket.backend != engine)
                    throw new IllegalStateException("pending or active " + ticket.backend.id()
                            + " client corpses require mutual collision; wait for expiry or clear");
            }
        }

        UUID reserve(RagdollBackend engine, int tick, boolean floating) {
            require(engine);
            if (tickets.size() >= 1024) throw new IllegalStateException("too many outstanding local deaths");
            UUID ticket = UUID.randomUUID();
            int lifetime = floating ? FLOATING_LIFETIME : LOCAL_LIFETIME;
            tickets.put(ticket, new Ticket(engine, tick, lifetime + REPLY_GRACE));
            return ticket;
        }

        void finish(Finished reply) {
            if (!id.equals(reply.session)) return;
            Ticket ticket = tickets.remove(reply.ticket);
            if (ticket == null || !reply.failed) return;
            report = switch (ticket.backend) {
                case RAPIER -> new Report(id, Result.SOLVER_FAILED, report.frostfleee, report.jolt);
                case FROSTFLEEE -> new Report(id, report.rapier, Result.SOLVER_FAILED, report.jolt);
                case JOLT -> new Report(id, report.rapier, report.frostfleee, Result.SOLVER_FAILED);
            };
        }

        void tick(int tick) {
            // 即使客户端没有回执也不得将超时视作空闲。重连或显式清除后使用新的会话。
            if ((report == null && tick - start >= 400)
                    || tickets.values().stream().anyMatch(t -> tick - t.tick >= t.timeout)) {
                timedOut = true;
                tickets.clear();
            }
        }
    }

    private static Session session(ServerPlayer player) {
        Session session = SESSIONS.get(player.connection);
        return session != null && session.level == player.level() ? session : null;
    }

    // 服务端引擎不依赖客户端平台，但不得越过尚未结算的客户端死亡或在途票据。
    public static void requireCompatible(MinecraftServer server, RagdollBackend engine, Mode mode) {
        DeathMotionPayload.Pending.requireCompatible(server, engine, mode);
        for (Session session : SESSIONS.values()) {
            if (session.level.getServer() == server) session.requireCompatible(engine, mode);
        }
    }

    public static void require(MinecraftServer server, RagdollBackend engine) {
        var players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) throw new IllegalStateException("no online clients; availability unknown");
        for (ServerPlayer player : players) {
            Session session = session(player);
            if (session == null) throw new IllegalStateException("missing client handshake: " + player.getUUID());
            try {
                session.require(engine);
            } catch (IllegalStateException unavailable) {
                throw new IllegalStateException(player.getUUID() + ": " + unavailable.getMessage());
            }
        }
        DeathMotionPayload.Pending.requireCompatible(server, engine, Mode.CLIENT);
    }

    static void send(ServerPlayer player, LivingEntity source, Decision decision) {
        Session session = session(player);
        if (session == null || session.level != source.level()) return;
        var kind = source instanceof Mob mob ? RagdollBackend.Kind.of(mob) : null;
        if (decision.route() != Mode.CLIENT) throw new IllegalArgumentException("Not a local death");
        decision.backend().requireRoute(Mode.CLIENT, kind, false);
        UUID ticket = session.reserve(
                decision.backend(),
                session.level.getServer().getTickCount(),
                kind.serverSkeleton().floating());
        try {
            PacketDistributor.sendToPlayer(player, DeathMotionPayload.from(source, decision, session.id, ticket));
        } catch (RuntimeException | LinkageError failure) {
            session.tickets.remove(ticket);
            throw failure;
        }
    }

    private static void begin(ServerPlayer player, boolean clear) {
        Session session = new Session(
                player.serverLevel(), player.serverLevel().getServer().getTickCount());
        SESSIONS.put(player.connection, session);
        PacketDistributor.sendToPlayer(
                player, new Probe(session.id, player.level().dimension().location(), clear));
    }

    public static void clear(MinecraftServer server) {
        DeathMotionPayload.Pending.clear(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) begin(player, true);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) begin(player, false);
    }

    @SubscribeEvent
    public static void changeWorld(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) begin(player, false);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) SESSIONS.remove(player.connection);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (Session session : SESSIONS.values()) {
            if (session.level.getServer() == server) session.tick(server.getTickCount());
        }
        DeathMotionPayload.Pending.expire(server);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            SESSIONS.values().removeIf(session -> session.level == level);
            DeathMotionPayload.Pending.unload(level);
        }
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        SESSIONS.values().removeIf(session -> session.level.getServer() == event.getServer());
        DeathMotionPayload.Pending.clear(event.getServer());
    }
}
