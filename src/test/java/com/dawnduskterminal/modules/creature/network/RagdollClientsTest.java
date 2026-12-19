package com.dawnduskterminal.modules.creature.network;

import static com.dawnduskterminal.modules.creature.entity.RagdollBackend.FROSTFLEEE;
import static com.dawnduskterminal.modules.creature.entity.RagdollBackend.JOLT;
import static com.dawnduskterminal.modules.creature.entity.RagdollBackend.RAPIER;
import static com.dawnduskterminal.modules.creature.network.RagdollClients.Result.AVAILABLE;

import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import com.dawnduskterminal.modules.creature.network.RagdollClients.Finished;
import com.dawnduskterminal.modules.creature.network.RagdollClients.Report;
import com.dawnduskterminal.modules.creature.network.RagdollClients.Result;
import com.dawnduskterminal.modules.creature.network.RagdollClients.Session;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.UUID;

public final class RagdollClientsTest {
    private RagdollClientsTest() {}

    public static void run() {
        var a = new Session(null, 0);
        var b = new Session(null, 0);
        var report = new Report(a.id, AVAILABLE, AVAILABLE, AVAILABLE);
        b.accept(report);
        reject(() -> b.require(RAPIER), "awaiting");
        b.accept(new Report(b.id, Result.UNSUPPORTED_PLATFORM, AVAILABLE, Result.CONFLICTING_MOD));
        b.accept(new Report(b.id, AVAILABLE, AVAILABLE, AVAILABLE));
        reject(() -> b.require(JOLT), "CONFLICTING_MOD");
        reject(() -> b.require(RAPIER), "UNSUPPORTED_PLATFORM");
        b.require(FROSTFLEEE);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
        try {
            buffer.writeUUID(a.id);
            buffer.writeEnum(AVAILABLE);
            buffer.writeEnum(AVAILABLE);
            try {
                a.accept(Report.CODEC.decode(buffer));
                throw new AssertionError("v4 capability report accepted");
            } catch (IndexOutOfBoundsException truncated) {
                reject(() -> a.require(JOLT), "awaiting");
            }
            buffer.clear();
            RagdollClients.Report.CODEC.encode(buffer, report);
            a.accept(RagdollClients.Report.CODEC.decode(buffer));
            UUID jolt = a.reserve(JOLT, 11, false);
            reject(() -> a.require(RAPIER), "mutual collision");
            reject(() -> a.requireCompatible(JOLT, Mode.SERVER), "mutual collision");
            a.finish(new Finished(a.id, jolt, true));
            reject(() -> a.require(JOLT), "SOLVER_FAILED");
            UUID ticket = a.reserve(RAPIER, 12, false);
            a.requireCompatible(RAPIER, Mode.CLIENT);
            reject(() -> a.requireCompatible(RAPIER, Mode.SERVER), "mutual collision");
            UUID another = a.reserve(RAPIER, 13, true);
            a.finish(new Finished(b.id, ticket, false));
            a.finish(new Finished(a.id, UUID.randomUUID(), true));
            reject(() -> a.require(FROSTFLEEE), "mutual collision");
            reject(() -> a.requireCompatible(JOLT, Mode.SERVER), "mutual collision");
            Finished finished = new Finished(a.id, ticket, false);
            Finished.CODEC.encode(buffer, finished);
            a.finish(Finished.CODEC.decode(buffer));
            a.finish(finished);
            reject(() -> a.require(FROSTFLEEE), "mutual collision");
            reject(() -> a.requireCompatible(JOLT, Mode.SERVER), "mutual collision");
            a.finish(new Finished(a.id, another, true));
            a.requireCompatible(JOLT, Mode.SERVER);
            a.requireCompatible(RAPIER, Mode.SERVER);
            reject(() -> a.require(RAPIER), "SOLVER_FAILED");
            a.require(FROSTFLEEE);
        } finally {
            buffer.release();
        }
        var reconnect = new Session(null, 10);
        reconnect.accept(report);
        reject(() -> reconnect.require(RAPIER), "awaiting");
        reject(() -> reconnect.require(JOLT), "awaiting");
        reconnect.accept(new Report(reconnect.id, AVAILABLE, AVAILABLE, AVAILABLE));
        reconnect.require(JOLT);
        UUID ticket = reconnect.reserve(RAPIER, 11, false);
        reconnect.tick(610);
        reject(() -> reconnect.require(FROSTFLEEE), "mutual collision");
        reconnect.tick(611);
        reconnect.finish(new Finished(reconnect.id, ticket, false));
        reject(() -> reconnect.require(FROSTFLEEE), "timed out");
        reject(() -> reconnect.requireCompatible(JOLT, Mode.SERVER), "timed out");
        var floating = new Session(null, 0);
        floating.accept(new Report(floating.id, AVAILABLE, AVAILABLE, AVAILABLE));
        UUID flying = floating.reserve(FROSTFLEEE, 11, true);
        floating.tick(611);
        reject(() -> floating.requireCompatible(JOLT, Mode.SERVER), "mutual collision");
        reject(() -> floating.requireCompatible(FROSTFLEEE, Mode.SERVER), "mutual collision");
        floating.finish(new Finished(floating.id, flying, false));
        floating.require(RAPIER);
        floating.reserve(RAPIER, 620, true);
        floating.tick(1619);
        reject(() -> floating.require(FROSTFLEEE), "mutual collision");
        floating.tick(1620);
        reject(() -> floating.requireCompatible(JOLT, Mode.SERVER), "timed out");
        UUID failed = b.reserve(FROSTFLEEE, 12, false);
        b.finish(new Finished(b.id, failed, true));
        reject(() -> b.require(FROSTFLEEE), "SOLVER_FAILED");
        reject(() -> b.require(RAPIER), "UNSUPPORTED_PLATFORM");
        var late = new Session(null, 0);
        late.tick(400);
        late.accept(new Report(late.id, AVAILABLE, AVAILABLE, AVAILABLE));
        reject(() -> late.require(JOLT), "timed out");
        var timeout = new Session(null, 0);
        timeout.accept(new Report(timeout.id, AVAILABLE, AVAILABLE, AVAILABLE));
        timeout.reserve(JOLT, 11, false);
        timeout.tick(611);
        reject(() -> timeout.require(JOLT), "timed out");
        reject(() -> timeout.requireCompatible(JOLT, Mode.SERVER), "timed out");
        reject(() -> late.require(RAPIER), "timed out");
        System.out.println(
                "RAGDOLL_SESSIONS handshake, mixed capability, conflict, duplicate, failure, reconnect and timeout passed");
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
