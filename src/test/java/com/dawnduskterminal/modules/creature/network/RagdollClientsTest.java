package com.dawnduskterminal.modules.creature.network;

import static com.dawnduskterminal.modules.creature.entity.RagdollBackend.FROSTFLEEE;
import static com.dawnduskterminal.modules.creature.network.RagdollClients.Result.AVAILABLE;

import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import com.dawnduskterminal.modules.creature.network.RagdollClients.Finished;
import com.dawnduskterminal.modules.creature.network.RagdollClients.Report;
import com.dawnduskterminal.modules.creature.network.RagdollClients.Result;
import com.dawnduskterminal.modules.creature.network.RagdollClients.Session;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.UUID;

public final class RagdollClientsTest {
    private RagdollClientsTest() {}

    public static void run() throws NoSuchMethodException {
        var respawn = RagdollClients.class.getDeclaredMethod("respawn", PlayerEvent.PlayerRespawnEvent.class);
        if (!respawn.isAnnotationPresent(SubscribeEvent.class)) {
            throw new AssertionError("missing respawn subscription");
        }
        var a = new Session(null, 0);
        var b = new Session(null, 0);
        var report = new Report(a.id, AVAILABLE);
        b.accept(report);
        reject(() -> b.require(FROSTFLEEE), "awaiting");
        b.accept(new Report(b.id, Result.CONFLICTING_MOD));
        b.accept(new Report(b.id, AVAILABLE));
        reject(() -> b.require(FROSTFLEEE), "CONFLICTING_MOD");
        var available = new Session(null, 0);
        available.accept(new Report(available.id, AVAILABLE));
        available.require(FROSTFLEEE);
        var unsupported = new Session(null, 0);
        unsupported.accept(new Report(unsupported.id, Result.UNSUPPORTED_PLATFORM));
        reject(() -> unsupported.require(FROSTFLEEE), "UNSUPPORTED_PLATFORM");
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
        try {
            buffer.writeUUID(a.id);
            try {
                a.accept(Report.CODEC.decode(buffer));
                throw new AssertionError("truncated capability report accepted");
            } catch (IndexOutOfBoundsException truncated) {
                reject(() -> a.require(FROSTFLEEE), "awaiting");
            }
            buffer.clear();
            Report.CODEC.encode(buffer, report);
            a.accept(Report.CODEC.decode(buffer));
            UUID ticket = a.reserve(FROSTFLEEE, 12, false);
            a.requireCompatible(FROSTFLEEE, Mode.CLIENT);
            reject(() -> a.requireCompatible(FROSTFLEEE, Mode.SERVER), "mutual collision");
            UUID another = a.reserve(FROSTFLEEE, 13, true);
            a.finish(new Finished(b.id, ticket, false));
            a.finish(new Finished(a.id, UUID.randomUUID(), true));
            reject(() -> a.requireCompatible(FROSTFLEEE, Mode.SERVER), "mutual collision");
            Finished finished = new Finished(a.id, ticket, false);
            Finished.CODEC.encode(buffer, finished);
            a.finish(Finished.CODEC.decode(buffer));
            a.finish(finished);
            reject(() -> a.requireCompatible(FROSTFLEEE, Mode.SERVER), "mutual collision");
            a.finish(new Finished(a.id, another, true));
            reject(() -> a.require(FROSTFLEEE), "SOLVER_FAILED");
            a.requireCompatible(FROSTFLEEE, Mode.SERVER);
        } finally {
            buffer.release();
        }
        var reconnect = new Session(null, 10);
        reconnect.accept(report);
        reject(() -> reconnect.require(FROSTFLEEE), "awaiting");
        reconnect.accept(new Report(reconnect.id, AVAILABLE));
        reconnect.require(FROSTFLEEE);
        UUID ticket = reconnect.reserve(FROSTFLEEE, 11, false);
        reconnect.tick(610);
        reject(() -> reconnect.requireCompatible(FROSTFLEEE, Mode.SERVER), "mutual collision");
        reconnect.tick(611);
        reconnect.finish(new Finished(reconnect.id, ticket, false));
        reject(() -> reconnect.require(FROSTFLEEE), "timed out");
        reject(() -> reconnect.requireCompatible(FROSTFLEEE, Mode.SERVER), "timed out");
        var floating = new Session(null, 0);
        floating.accept(new Report(floating.id, AVAILABLE));
        UUID flying = floating.reserve(FROSTFLEEE, 11, true);
        floating.tick(611);
        reject(() -> floating.requireCompatible(FROSTFLEEE, Mode.SERVER), "mutual collision");
        floating.finish(new Finished(floating.id, flying, false));
        floating.require(FROSTFLEEE);
        floating.reserve(FROSTFLEEE, 620, true);
        floating.tick(1619);
        reject(() -> floating.requireCompatible(FROSTFLEEE, Mode.SERVER), "mutual collision");
        floating.tick(1620);
        reject(() -> floating.requireCompatible(FROSTFLEEE, Mode.SERVER), "timed out");
        var failed = new Session(null, 0);
        failed.accept(new Report(failed.id, AVAILABLE));
        UUID broken = failed.reserve(FROSTFLEEE, 12, false);
        failed.finish(new Finished(failed.id, broken, true));
        reject(() -> failed.require(FROSTFLEEE), "SOLVER_FAILED");
        var late = new Session(null, 0);
        late.tick(400);
        late.accept(new Report(late.id, AVAILABLE));
        reject(() -> late.require(FROSTFLEEE), "timed out");
        var timeout = new Session(null, 0);
        timeout.accept(new Report(timeout.id, AVAILABLE));
        timeout.reserve(FROSTFLEEE, 11, false);
        timeout.tick(611);
        reject(() -> timeout.require(FROSTFLEEE), "timed out");
        reject(() -> timeout.requireCompatible(FROSTFLEEE, Mode.SERVER), "timed out");
        System.out.println("RAGDOLL_SESSIONS handshake, duplicate, conflict, failure, reconnect and timeout passed");
    }

    private static void reject(Runnable action, String message) {
        try {
            action.run();
            throw new AssertionError(message);
        } catch (IllegalStateException expected) {
            if (!expected.getMessage().contains(message)) throw expected;
        }
    }
}
