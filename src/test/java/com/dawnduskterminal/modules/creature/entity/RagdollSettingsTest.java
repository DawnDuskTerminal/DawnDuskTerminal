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
        var settings = new RagdollSettings();
        check(settings.mode() == Mode.SERVER && !settings.isDirty(), "default");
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
                reject(() -> restored.decide(null, RagdollBackend.Kind.FOREST_RANGER), "尚未验证");
                reject(() -> restored.decide(null, RagdollBackend.Kind.STRING_SMALL), "尚未验证");
                reject(() -> restored.decide(null, RagdollBackend.Kind.STRING_LARGE), "尚未验证");
                reject(() -> restored.decide(null, RagdollBackend.Kind.TOWER_GHAST), "尚未验证");
                reject(() -> restored.decide(null, RagdollBackend.Kind.GHAYELLIUPITER), "尚未验证");
                reject(() -> restored.decide(null, RagdollBackend.Kind.GHASBIGAIL), "尚未验证");
                reject(() -> restored.decide(null, RagdollBackend.Kind.GHASLIME), "尚未验证");
                reject(() -> restored.decide(null, RagdollBackend.Kind.GHASLIME_HATCHLING), "尚未验证");
            }
        }
        check(RagdollSettings.load(new CompoundTag()).mode() == Mode.SERVER, "missing mode");
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        var event = new RegisterCommandsEvent(dispatcher, Commands.CommandSelection.ALL, null);
        DdtCommands.register(event);
        RagdollCorpseCommands.register(event);
        var root = dispatcher.getRoot().getChild("ddt");
        var ragdoll = root.getChild("ragdoll");
        check(root.getChild("corpse") == null, "corpse command merged into ragdoll");
        for (String name : new String[] {"spawn", "lifetime", "persist", "clear", "count", "help"}) {
            check(ragdoll.getChild(name) != null, name + " command");
            check(ragdoll.getChild(name).canUse(mergedSource(2)), name + " permission");
            check(!ragdoll.getChild(name).canUse(mergedSource(1)), name + " low permission");
        }
        check(
                ragdoll.getChild("spawn")
                                .getChild("entity")
                                .getChild("count")
                                .getChild("engine")
                                .getCommand()
                        != null,
                "spawn leaf");
        check(ragdoll.getChild("lifetime").getChild("seconds").getCommand() != null, "lifetime leaf");
        check(ragdoll.getChild("clear").getCommand() != null, "clear leaf");
        check(ragdoll.getChild("count").getCommand() != null, "count leaf");
        check(ragdoll.getChild("help").getCommand() != null, "help leaf");
        check(
                ragdoll.getChild("persist")
                                .getChild("target")
                                .getChild("enabled")
                                .getCommand()
                        != null,
                "persist command");
        check(ragdoll.getChild("drag") == null, "drag command removed");
        check(ragdoll.getChild("release") == null, "release command removed");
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
            var side = Mode.SERVER;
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
                if (backend == RagdollBackend.RAPIER) reject(() -> original.setMode(null, side), "Unsupported Rapier");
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
            var source = mergedSource(level);
            check((root.canUse(source) && ragdoll.canUse(source)) == (level >= 2), "permission " + level);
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
        check(initial.contains("（可用）"), initial);
        var decision = settings.decide(null, kind);
        String arch = System.getProperty("os.arch");
        try {
            System.setProperty("os.arch", "unsupported-test-arch");
            reject(() -> settings.switchTo(null, RagdollBackend.RAPIER, Mode.SERVER), "rapier 初始化失败");
            check(settings.decide(null, kind).equals(decision), "failed switch revoked Jolt");
            String status = settings.status(null);
            check(status.contains("不可用：jolt 初始化失败") && status.contains("unsupported-test-arch"), status);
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

    private static CommandSourceStack mergedSource(int permission) {
        return new CommandSourceStack(
                CommandSource.NULL, Vec3.ZERO, Vec2.ZERO, null, permission, "test", Component.empty(), null, null);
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
        var settings = new RagdollSettings();
        String client = settings.status(null);
        check(client.startsWith("布娃娃模式：server\n") && client.contains("不可用：缺少引擎"), "default server mode");
        check(
                client.contains("Jolt ReleaseDp：支持服务端或客户端")
                        && client.contains("无客户端回退")
                        && client.contains("Rapier f64：支持服务端或客户端，平台为 Windows x64 或 Linux（glibc）/macOS x64/arm64")
                        && client.contains("Frostfleee：Java 服务端或客户端")
                        && client.contains("未验证承重"),
                "capability limits");
        var lines = client.lines()
                .filter(line -> line.contains("x64") || line.startsWith("Frostfleee："))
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
        reject(() -> settings.setMode(null, Mode.CLIENT), "缺少引擎");
        var server = new RagdollSettings();
        reject(() -> server.decide(null, RagdollBackend.Kind.FOREST_RANGER), "缺少引擎");
        reject(() -> server.direct(null, RagdollSkeleton.FOREST_RANGER), "缺少引擎");
        reject(() -> server.setMode(null, Mode.SERVER), "缺少引擎");
        check(!server.isDirty(), "rejected engine selection");
        check(!settings.isDirty(), "read-only status and rejected selections");
        var legacy = new CompoundTag();
        legacy.putString("mode", "server");
        var missing = RagdollSettings.load(legacy);
        check(missing.status(null).contains("缺少引擎"), "legacy save must not auto-select");
        reject(() -> missing.direct(null, RagdollSkeleton.FOREST_RANGER), "缺少引擎");
        legacy.putString("engine", "foreign");
        var unknown = RagdollSettings.load(legacy);
        check(unknown.status(null).contains("未知引擎：foreign"), "diagnose unrecognized engine");
        reject(() -> unknown.decide(null, RagdollBackend.Kind.FOREST_RANGER), "未知引擎：foreign");
        unknown.setMode(null, Mode.OFF);
        check(RagdollSettings.Decision.DISABLED.equals(unknown.decide(null, RagdollBackend.Kind.FOREST_RANGER)), "off");
        check(
                unknown.status(null).contains("无（模拟已关闭）")
                        && unknown.save(new CompoundTag(), null)
                                .getString("engine")
                                .equals("foreign"),
                "off preserves unknown choice");
        legacy.putString("engine", "rapier");
        var rapier = RagdollSettings.load(legacy);
        check(rapier.mode() == Mode.SERVER && rapier.selected() == RagdollBackend.RAPIER, "stored Rapier server");
        reject(() -> rapier.decide(null, RagdollBackend.Kind.ZOMBIE), "尚未验证");
        legacy.putString("engine", "frostfleee");
        var frostfleee = RagdollSettings.load(legacy);
        check(
                frostfleee.mode() == Mode.SERVER
                        && frostfleee.selected() == RagdollBackend.FROSTFLEEE
                        && !frostfleee.isDirty(),
                "stored Frostfleee server");
        reject(() -> frostfleee.decide(null, RagdollBackend.Kind.ZOMBIE), "尚未验证");
        legacy.putString("mode", "invalid");
        check(RagdollSettings.load(legacy).mode() == Mode.SERVER, "invalid mode");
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
