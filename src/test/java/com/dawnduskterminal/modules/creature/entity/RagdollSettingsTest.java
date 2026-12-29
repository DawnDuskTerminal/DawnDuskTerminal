package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.command.DdtCommands;
import com.dawnduskterminal.command.RagdollCorpseCommands;
import com.dawnduskterminal.mixin.ragdoll.RagdollServerInputMixin;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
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
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

public final class RagdollSettingsTest {
    public static void main(String[] args) throws Exception {
        FMLPaths.loadAbsolutePaths(
                Files.createDirectories(Path.of("build", "ragdollModeCheck").toAbsolutePath()));
        var defaults = new RagdollSettings();
        check(defaults.mode() == Mode.SERVER && !defaults.isDirty(), "default");
        reject(() -> defaults.decide(null, RagdollBackend.Kind.FOREST_RANGER), "尚未验证");
        defaults.setMode(null, Mode.OFF);
        check(defaults.isDirty(), "explicit choice must persist");
        defaults.setMode(null, Mode.SERVER);
        check(
                defaults.decide(null, RagdollBackend.Kind.FOREST_RANGER)
                        .matches(RagdollBackend.FROSTFLEEE, Mode.SERVER),
                "verify");
        for (Mode mode : Mode.values()) {
            var stored = new CompoundTag();
            stored.putString("mode", mode.id());
            stored.putString("engine", mode == Mode.OFF ? "foreign" : RagdollBackend.FROSTFLEEE.id());
            var settings = RagdollSettings.load(stored);
            var backend = mode == Mode.OFF ? null : RagdollBackend.FROSTFLEEE;
            var captured = new DeathMotionPayload(
                    42,
                    UUID.randomUUID(),
                    Vec3.ZERO,
                    new Vec3(1, 2, 3),
                    Level.NETHER.location(),
                    mode,
                    backend,
                    mode == Mode.CLIENT ? UUID.randomUUID() : null,
                    mode == Mode.CLIENT ? UUID.randomUUID() : null,
                    null);
            reject(
                    () -> RagdollBackend.FROSTFLEEE.requireRoute(Mode.SERVER, RagdollBackend.Kind.VIRTUAL_IMAGE, false),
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
            check(restored.mode() == mode && !tag.contains("engine"), "reload " + mode);
            if (mode == Mode.SERVER) {
                reject(() -> restored.decide(null, RagdollBackend.Kind.FOREST_RANGER), "尚未验证");
                reject(() -> restored.decide(null, RagdollBackend.Kind.VIRTUAL_IMAGE), "尚未验证");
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
        check(ragdoll.getChild("spawn").getChild("entity").getChild("count").getCommand() != null, "spawn leaf");
        check(
                ragdoll.getChild("spawn").getChild("entity").getChild("count").getChild("engine") == null,
                "spawn engine argument removed");
        check(ragdoll.getChild("engine") == null, "engine command removed");
        check(ragdoll.getChild("switch") == null, "switch command removed");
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
            check(RagdollBackend.FROSTFLEEE.requireRoute(Mode.SERVER, kind, true) == Mode.SERVER, "server " + kind);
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
        rejectPacket(Mode.SERVER, null);
        rejectPacket(Mode.OFF, RagdollBackend.FROSTFLEEE);
        rejectPacket(Mode.CLIENT, RagdollBackend.FROSTFLEEE);
        rejectPacket(Mode.SERVER, RagdollBackend.FROSTFLEEE);
        for (Mode mode : Mode.values()) {
            check(ragdoll.getChild("mode").getChild(mode.id()).getCommand() != null, mode.id());
        }
        for (var backend : RagdollBackend.values()) {
            var side = Mode.SERVER;
            var other = Mode.CLIENT;
            check(backend.defaultMode() == side, "default mode " + backend);
            var expectedKinds = java.util.EnumSet.allOf(RagdollBackend.Kind.class);
            check(backend.capabilities(side).skeletons().equals(expectedKinds), "coverage " + backend);
            check(backend.capabilities(Mode.CLIENT).skeletons().equals(expectedKinds), "local coverage " + backend);
            backend.checkMode(other);
            check(new RagdollSettings.Decision(other, backend).matches(backend, other), "second route " + backend);
            rejectPacket(other, backend);
            var decision = new RagdollSettings.Decision(side, backend);
            check(decision.matches(backend, side) && !decision.matches(backend, other), "exclusive route " + backend);
            var stored = new CompoundTag();
            stored.putString("engine", "jolt");
            stored.putString("mode", side.id());
            var original = RagdollSettings.load(stored);
            check(!original.isDirty(), "loaded settings dirty");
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
            for (var side : new Mode[] {Mode.CLIENT, Mode.SERVER, Mode.OFF}) {
                String command = "ddt ragdoll mode " + side.id();
                var parsed = dispatcher.parse(command, source);
                check(
                        (!parsed.getReader().canRead() && parsed.getContext().getCommand() != null) == (level >= 2),
                        command);
            }
        }
        checkStatus();
        checkArchiveBounds();
        RagdollClientsTest.run();
        checkBindPoseRate();
        checkServerInputThread();
    }

    private static CommandSourceStack mergedSource(int permission) {
        return new CommandSourceStack(
                CommandSource.NULL, Vec3.ZERO, Vec2.ZERO, null, permission, "test", Component.empty(), null, null);
    }

    private static void rejectPacket(Mode mode, RagdollBackend backend) {
        UUID token = mode == Mode.CLIENT ? null : UUID.randomUUID();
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
        check(client.startsWith("布娃娃模式：server（可用）\n"), "default server mode");
        check(client.contains("新死亡求解端：frostfleee"), "default solver");
        check(
                client.contains("Frostfleee：Java 服务端或客户端") && !client.contains("Jolt") && client.contains("未验证承重"),
                "capability limits");
        var lines =
                client.lines().filter(line -> line.startsWith("Frostfleee：")).toList();
        check(lines.size() == 1, "status backends");
        for (String line : lines) {
            check(
                    line.contains("tower_ghast")
                            && line.contains("test_ghast_592")
                            && line.contains("goblin_knight")
                            && !line.contains("string"),
                    line);
            check(
                    line.contains("ghayelliupiter")
                            && line.contains("ghasbigail")
                            && line.matches(".*\\bghaslime\\b.*")
                            && line.contains("ghaslime_hatchling"),
                    line);
            check(line.contains("minecraft:zombie") && line.contains("loyal_zombie"), line);
        }
        var server = new RagdollSettings();
        reject(() -> server.decide(null, RagdollBackend.Kind.FOREST_RANGER), "尚未验证");
        reject(() -> server.direct(null, RagdollSkeleton.FOREST_RANGER), "尚未验证");
        check(!server.isDirty(), "unverified decisions keep settings clean");
        var legacy = new CompoundTag();
        legacy.putString("mode", "server");
        var missing = RagdollSettings.load(legacy);
        check(missing.mode() == Mode.SERVER && !missing.status(null).contains("缺少引擎"), "legacy save");
        legacy.putString("engine", "jolt");
        var jolt = RagdollSettings.load(legacy);
        check(jolt.mode() == Mode.SERVER && jolt.status(null).contains("（可用）"), "legacy jolt save ignored");
        check(
                jolt.decide(null, RagdollBackend.Kind.FOREST_RANGER).matches(RagdollBackend.FROSTFLEEE, Mode.SERVER),
                "legacy jolt save uses frostfleee");
        legacy.putString("engine", "foreign");
        var foreign = RagdollSettings.load(legacy);
        check(foreign.mode() == Mode.SERVER && foreign.status(null).contains("（可用）"), "foreign engine ignored");
        check(!foreign.save(new CompoundTag(), null).contains("engine"), "engine key no longer written");
        foreign.setMode(null, Mode.OFF);
        check(RagdollSettings.Decision.DISABLED.equals(foreign.decide(null, RagdollBackend.Kind.FOREST_RANGER)), "off");
        check(foreign.status(null).contains("无（模拟已关闭）"), "off status");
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

    private static void checkArchiveBounds() {
        var level = LevelHeightAccessor.create(-64, 384);
        double top = level.getMaxBuildHeight() + 64;
        double bottom = level.getMinBuildHeight() - 8;
        var source = UUID.randomUUID();
        var records = new CompoundTag();
        var record = new CompoundTag();
        records.put(source.toString(), record);
        var archive = new RagdollArchive(records);
        var parts = List.of(new Part(0, 0, 0, new Quaternionf()));
        for (var root : List.of(new Vec3(-Level.MAX_LEVEL_SIZE, bottom, 0), new Vec3(0, top, 0))) {
            var frame = new Frame(RagdollSkeleton.GHASLIME_HATCHLING, root, parts, source, 0, true);
            archive.update(level, frame);
            check(record.getCompound("pose").equals(frame.encode()), "rejected archive boundary: " + root);
        }
        var snapshot = record.copy();
        for (var root : List.of(
                new Vec3(0, Math.nextUp(top), 0),
                new Vec3(0, Math.nextDown(bottom), 0),
                new Vec3(Level.MAX_LEVEL_SIZE, 0, 0),
                new Vec3(0, 0, Math.nextDown(-Level.MAX_LEVEL_SIZE)),
                new Vec3(Double.NaN, 0, 0),
                new Vec3(0, Double.POSITIVE_INFINITY, 0))) {
            archive.update(level, new Frame(RagdollSkeleton.GHASLIME_HATCHLING, root, parts, source, 0, true));
            check(record.equals(snapshot), "invalid root overwrote archive: " + root);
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
