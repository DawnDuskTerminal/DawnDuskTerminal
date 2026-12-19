package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.command.DdtCommands;
import com.dawnduskterminal.command.RagdollCorpseCommands;
import com.dawnduskterminal.mixin.ragdoll.RagdollServerInputMixin;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import com.dawnduskterminal.modules.creature.network.DeathMotionPayload;
import com.dawnduskterminal.modules.creature.network.RagdollClientsTest;
import com.mojang.brigadier.CommandDispatcher;
import io.netty.buffer.Unpooled;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

public final class RagdollSettingsTest {
    public static void main(String[] args) throws Exception {
        var settings = new RagdollSettings(false);
        check(settings.mode() == Mode.CLIENT && !settings.isDirty(), "default");
        check(new RagdollSettings(true).mode() == Mode.SERVER, "development default");
        settings.setMode(null, Mode.OFF);
        check(settings.isDirty(), "explicit choice must persist");
        for (Mode mode : Mode.values()) {
            var stored = new CompoundTag();
            stored.putString("mode", mode.id());
            var backend = mode == Mode.SERVER ? RagdollBackend.JOLT : RagdollBackend.RAPIER;
            stored.putString("engine", backend.id());
            settings = RagdollSettings.load(stored);
            var captured = new DeathMotionPayload(
                    42,
                    UUID.randomUUID(),
                    Vec3.ZERO,
                    new Vec3(1, 2, 3),
                    Level.NETHER.location(),
                    mode,
                    mode == Mode.OFF ? null : backend,
                    mode == Mode.CLIENT ? UUID.randomUUID() : null,
                    mode == Mode.CLIENT ? UUID.randomUUID() : null,
                    null);
            reject(
                    () -> RagdollBackend.FROSTFLEEE.requireRoute(Mode.SERVER, RagdollBackend.Kind.STRING_SMALL, false),
                    "missing server skeleton");
            CompoundTag tag = settings.save(new CompoundTag(), null);
            settings.setMode(null, Mode.OFF);
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
            try {
                DeathMotionPayload.CODEC.encode(buffer, captured);
                var received = DeathMotionPayload.CODEC.decode(buffer);
                check(
                        received.equals(captured) && received.mode() == mode && settings.mode() == Mode.OFF,
                        "switch " + mode);
            } finally {
                buffer.release();
            }
            var restored = RagdollSettings.load(tag);
            check(restored.mode() == mode && restored.selected() == backend, "reload " + mode);
            if (mode == Mode.SERVER) {
                reject(() -> restored.decide(null, RagdollBackend.Kind.FOREST_RANGER), "not verified");
                reject(() -> restored.decide(null, RagdollBackend.Kind.STRING_SMALL), "not verified");
                reject(() -> restored.decide(null, RagdollBackend.Kind.STRING_LARGE), "not verified");
                reject(() -> restored.decide(null, RagdollBackend.Kind.TOWER_GHAST), "not verified");
                reject(() -> restored.decide(null, RagdollBackend.Kind.GHAYELLIUPITER), "not verified");
                reject(() -> restored.decide(null, RagdollBackend.Kind.GHASBIGAIL), "not verified");
                reject(() -> restored.decide(null, RagdollBackend.Kind.GHASLIME), "not verified");
                reject(() -> restored.decide(null, RagdollBackend.Kind.GHASLIME_HATCHLING), "not verified");
            }
        }
        check(RagdollSettings.load(new CompoundTag()).mode() == Mode.CLIENT, "missing mode");
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        var event = new RegisterCommandsEvent(dispatcher, Commands.CommandSelection.ALL, null);
        DdtCommands.register(event);
        RagdollCorpseCommands.register(event);
        var root = dispatcher.getRoot().getChild("ddt");
        var ragdoll = root.getChild("ragdoll");
        check(root.getChild("corpse") != null, "corpse command");
        var corpse = root.getChild("corpse");
        check(
                corpse.getChild("persist")
                                .getChild("target")
                                .getChild("enabled")
                                .getCommand()
                        != null,
                "persist command");
        check(corpse.getChild("drag").getChild("target").getChild("segment").getCommand() != null, "drag segment");
        check(corpse.getChild("release").getCommand() != null, "release own grip");
        for (var kind : new RagdollBackend.Kind[] {RagdollBackend.Kind.ZOMBIE, RagdollBackend.Kind.LOYAL_ZOMBIE}) {
            check(kind.serverSkeleton() == RagdollSkeleton.LIVING_ARMOR, "standard humanoid " + kind);
            check(RagdollBackend.JOLT.requireRoute(Mode.SERVER, kind, true) == Mode.SERVER, "Jolt " + kind);
            for (var engine : RagdollBackend.values()) {
                check(engine.requireRoute(Mode.CLIENT, kind, false) == Mode.CLIENT, engine + " " + kind);
            }
            for (boolean left : new boolean[] {false, true}) {
                var appearance = HumanoidAppearance.decode(HumanoidAppearance.encode(kind, left));
                check(appearance.kind == kind && appearance.leftHanded == left, "appearance " + kind);
            }
        }
        check(ragdoll.getChild("status").getCommand() != null, "status");
        check(ragdoll.getChild("off").getCommand() != null, "off");
        rejectPacket(Mode.SERVER, null, false);
        rejectPacket(Mode.OFF, RagdollBackend.JOLT, false);
        rejectPacket(Mode.CLIENT, RagdollBackend.RAPIER, false);
        rejectPacket(Mode.SERVER, RagdollBackend.JOLT, true);
        for (Mode mode : Mode.values()) {
            check(ragdoll.getChild("mode").getChild(mode.id()).getCommand() != null, mode.id());
        }
        for (var backend : RagdollBackend.values()) {
            check(ragdoll.getChild("engine").getChild(backend.id()).getCommand() != null, backend.id());
            check(ragdoll.getChild("switch").getChild(backend.id()).getCommand() != null, "switch " + backend);
            var side = backend == RagdollBackend.JOLT ? Mode.SERVER : Mode.CLIENT;
            var other = side == Mode.SERVER ? Mode.CLIENT : Mode.SERVER;
            check(backend.defaultMode() == side, "legacy switch " + backend);
            check(backend.capabilities(side).skeletons().size() == 14, "coverage " + backend);
            check(backend.capabilities(Mode.CLIENT).skeletons().size() == 14, "local coverage " + backend);
            backend.checkMode(other);
            check(new RagdollSettings.Decision(other, backend).matches(backend, other), "second route " + backend);
            check(backend.capabilities(other).skeletons().size() == 14, "second route coverage " + backend);
            rejectPacket(other, backend, other == Mode.SERVER);
            var decision = new RagdollSettings.Decision(side, backend);
            check(decision.matches(backend, side) && !decision.matches(backend, other), "exclusive route " + backend);
            var stored = new CompoundTag();
            stored.putString("engine", backend.id());
            stored.putString("mode", side.id());
            var original = RagdollSettings.load(stored);
            // 六种组合均已有实现。使用不支持的平台验证初始化失败时的原子性。
            String arch = System.setProperty("os.arch", "unsupported");
            try {
                reject(() -> original.switchTo(null, RagdollBackend.RAPIER, Mode.SERVER), "Unsupported Rapier");
                if (side == Mode.SERVER)
                    reject(() -> original.select(null, RagdollBackend.RAPIER), "Unsupported Rapier");
                if (backend == RagdollBackend.RAPIER) reject(() -> original.setMode(null, other), "Unsupported Rapier");
            } finally {
                System.setProperty("os.arch", arch);
            }
            check(!original.isDirty() && stored.equals(original.save(new CompoundTag(), null)), "atomic " + backend);
            for (var kind : RagdollBackend.Kind.values()) {
                check(backend.requireRoute(Mode.CLIENT, kind, false) == Mode.CLIENT, kind.name());
                check(
                        kind.serverSkeleton() != null && backend.requireRoute(Mode.SERVER, kind, true) == Mode.SERVER,
                        kind.name());
                reject(() -> backend.requireRoute(Mode.SERVER, kind, false), "missing server skeleton");
            }
            reject(() -> backend.requireRoute(side, null, true), "skeleton");
            backend.checkMode(Mode.OFF);
            backend.checkMode(side);
        }
        for (int level : new int[] {1, 2}) {
            var source = new CommandSourceStack(
                    CommandSource.NULL, Vec3.ZERO, Vec2.ZERO, null, level, "test", Component.empty(), null, null);
            check((root.canUse(source) && ragdoll.canUse(source)) == (level >= 2), "permission " + level);
            check(corpse.canUse(source) == (level >= 2), "corpse permission " + level);
            var parsed = dispatcher.parse("ddt ragdoll switch jolt", source);
            check((parsed.getContext().getCommand() != null) == (level >= 2), "switch permission " + level);
            for (var engine : RagdollBackend.values()) {
                for (var side : new Mode[] {Mode.CLIENT, Mode.SERVER}) {
                    String command = "ddt ragdoll switch " + engine.id() + " " + side.id();
                    var explicit = dispatcher.parse(command, source);
                    check(
                            (!explicit.getReader().canRead()
                                            && explicit.getContext().getCommand() != null)
                                    == (level >= 2),
                            command);
                }
            }
        }
        checkStatus();
        RagdollClientsTest.run();
        checkBindPoseRate();
        checkServerInputThread();
        checkServerRevalidation();
    }

    private static void checkServerRevalidation() throws Exception {
        FMLPaths.loadAbsolutePaths(
                Files.createDirectories(Path.of("build", "ragdollModeCheck").toAbsolutePath()));
        var stored = new CompoundTag();
        stored.putString("mode", Mode.SERVER.id());
        stored.putString("engine", RagdollBackend.JOLT.id());
        var settings = RagdollSettings.load(stored);
        var kind = RagdollBackend.Kind.FOREST_RANGER;
        String initial = settings.status(null);
        check(initial.contains("(available)"), initial);
        var decision = settings.decide(null, kind);
        String arch = System.getProperty("os.arch");
        try {
            System.setProperty("os.arch", "unsupported-test-arch");
            reject(() -> settings.switchTo(null, RagdollBackend.RAPIER, Mode.SERVER), "rapier initialization failed");
            check(settings.decide(null, kind).equals(decision), "failed switch revoked Jolt");
            String status = settings.status(null);
            check(
                    status.contains("unavailable: jolt initialization failed")
                            && status.contains("unsupported-test-arch"),
                    status);
            reject(() -> settings.decide(null, kind), "unsupported-test-arch");
            reject(() -> settings.direct(null, kind.serverSkeleton()), "unsupported-test-arch");
            check(!settings.isDirty() && stored.equals(settings.save(new CompoundTag(), null)), "changed settings");
        } finally {
            if (arch == null) System.clearProperty("os.arch");
            else System.setProperty("os.arch", arch);
        }
        check(settings.status(null).equals(initial), "Jolt revalidation failed");
        check(settings.direct(null, kind.serverSkeleton()).equals(decision), "Jolt authorization not restored");
    }

    private static void rejectPacket(Mode mode, RagdollBackend backend, boolean local) {
        UUID token = local ? UUID.randomUUID() : null;
        try {
            new DeathMotionPayload(
                    1,
                    UUID.randomUUID(),
                    Vec3.ZERO,
                    Vec3.ZERO,
                    Level.NETHER.location(),
                    mode,
                    backend,
                    token,
                    token,
                    null);
            throw new AssertionError("invalid packet accepted: " + mode + "/" + backend);
        } catch (IllegalArgumentException expected) {
            check(expected.getMessage().equals("Invalid death route"), expected.toString());
        }
    }

    private static void checkStatus() {
        var settings = new RagdollSettings(false);
        String client = settings.status(null);
        check(
                client.startsWith("Ragdoll mode: client\n") && client.contains("unavailable: missing engine"),
                "client mode");
        check(
                client.contains("Jolt ReleaseDp: server or client")
                        && client.contains("no client fallback")
                        && client.contains("Rapier f64: server or client, Windows x64 or Linux (glibc)/macOS x64/arm64")
                        && client.contains("Frostfleee: Java server or client")
                        && client.contains("Load-bearing not verified"),
                "capability limits");
        var lines = client.lines()
                .filter(line -> line.contains("x64") || line.startsWith("Frostfleee:"))
                .toList();
        check(lines.size() == 3, "status backends");
        for (String line : lines) {
            check(line.contains("tower_ghast") && line.contains("string_large") && line.contains("string_small"), line);
            check(
                    line.contains("ghayelliupiter")
                            && line.contains("ghasbigail")
                            && line.matches(".*\\bghaslime\\b.*")
                            && line.contains("ghaslime_hatchling"),
                    line);
            check(line.contains("minecraft:zombie") && line.contains("loyal_zombie"), line);
        }
        reject(() -> settings.setMode(null, Mode.CLIENT), "missing engine");
        var server = new RagdollSettings(true);
        reject(() -> server.decide(null, RagdollBackend.Kind.FOREST_RANGER), "missing engine");
        reject(() -> server.direct(null, RagdollSkeleton.FOREST_RANGER), "missing engine");
        reject(() -> server.setMode(null, Mode.SERVER), "missing engine");
        check(!server.isDirty(), "rejected engine selection");
        check(!settings.isDirty(), "read-only status and rejected selections");
        var legacy = new CompoundTag();
        legacy.putString("mode", "server");
        var missing = RagdollSettings.load(legacy);
        check(missing.status(null).contains("missing engine"), "legacy save must not auto-select");
        reject(() -> missing.direct(null, RagdollSkeleton.FOREST_RANGER), "missing engine");
        legacy.putString("engine", "foreign");
        var unknown = RagdollSettings.load(legacy);
        check(unknown.status(null).contains("unknown engine: foreign"), "diagnose unrecognized engine");
        reject(() -> unknown.decide(null, RagdollBackend.Kind.FOREST_RANGER), "unknown engine: foreign");
        unknown.setMode(null, Mode.OFF);
        check(RagdollSettings.Decision.DISABLED.equals(unknown.decide(null, RagdollBackend.Kind.FOREST_RANGER)), "off");
        check(
                unknown.status(null).contains("none (simulation disabled)")
                        && unknown.save(new CompoundTag(), null)
                                .getString("engine")
                                .equals("foreign"),
                "off preserves unknown choice");
        legacy.putString("engine", "rapier");
        var rapier = RagdollSettings.load(legacy);
        check(rapier.mode() == Mode.SERVER && rapier.selected() == RagdollBackend.RAPIER, "stored Rapier server");
        reject(() -> rapier.decide(null, RagdollBackend.Kind.ZOMBIE), "not verified");
        legacy.putString("engine", "frostfleee");
        var frostfleee = RagdollSettings.load(legacy);
        check(
                frostfleee.mode() == Mode.SERVER
                        && frostfleee.selected() == RagdollBackend.FROSTFLEEE
                        && !frostfleee.isDirty(),
                "stored Frostfleee server");
        reject(() -> frostfleee.decide(null, RagdollBackend.Kind.ZOMBIE), "not verified");
        legacy.putString("mode", "invalid");
        check(RagdollSettings.load(legacy).mode() == Mode.CLIENT, "invalid mode");
    }

    private static void reject(Runnable action, String message) {
        try {
            action.run();
            throw new AssertionError("expected rejection: " + message);
        } catch (IllegalStateException expected) {
            check(expected.getMessage().contains(message), expected.toString());
        }
    }

    private static void checkBindPoseRate() {
        check(
                RangerRagdollPose.localRate(RangerRagdollPose.BIND, Segment.BODY) == 0,
                "bind pose must not query ranger skeleton for the ghast body");
        check(
                RangerRagdollPose.localRate(RangerRagdollPose.BIND, Segment.LEFT_TENTACLE_1) == 0,
                "bind pose must not query ranger skeleton for ghast tentacles");
    }

    private static void checkServerInputThread() throws Exception {
        var method = RagdollServerInputMixin.class.getDeclaredMethod(
                "ddt$recordRagdollInput", ServerboundPlayerInputPacket.class, CallbackInfo.class);
        Inject inject = method.getAnnotation(Inject.class);
        check(
                inject != null && inject.at().length == 1 && "TAIL".equals(inject.at()[0].value()),
                "server input must be recorded after main-thread scheduling");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
