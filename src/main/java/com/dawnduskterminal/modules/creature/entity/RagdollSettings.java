package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.command.RagdollCorpseCommands;
import com.dawnduskterminal.modules.creature.network.RagdollClients;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;

import java.util.Locale;

public final class RagdollSettings extends SavedData {
    public enum Mode {
        CLIENT,
        SERVER,
        OFF;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    // 仅供原 ODE 对照 GameTest 使用。正式存档缺少 engine 时不得选择默认后端。
    static final boolean ODE_CONTROL = Boolean.getBoolean("ddt.ragdoll.odeControl") && !FMLEnvironment.production;

    public record Decision(Mode route, RagdollBackend backend) {
        public static final Decision DISABLED = new Decision(Mode.OFF, null);

        public Decision {
            if (!valid(route, backend)) throw new IllegalArgumentException("Invalid death route");
        }

        public static boolean valid(Mode route, RagdollBackend backend) {
            if (route == null) return false;
            if (backend == null) return route == Mode.OFF || (route == Mode.SERVER && ODE_CONTROL);
            return backend.supports(route);
        }

        public boolean matches(RagdollBackend engine, Mode mode) {
            return backend == engine && route == mode;
        }
    }

    private static final Factory<RagdollSettings> FACTORY = new Factory<>(
            () -> new RagdollSettings(Boolean.getBoolean("ddt.ragdoll.serverDefault") && !FMLEnvironment.production),
            (tag, registries) -> load(tag),
            null);
    private Mode mode;
    private String engine = "";
    private RagdollBackend verifiedServer;
    private String serverFailure;

    RagdollSettings(boolean developmentServer) {
        mode = developmentServer ? Mode.SERVER : Mode.CLIENT;
    }

    public static RagdollSettings get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "dawnduskterminal_ragdoll");
    }

    public Mode mode() {
        return mode;
    }

    public RagdollBackend selected() {
        for (var backend : RagdollBackend.values()) {
            if (backend.id().equals(engine)) return backend;
        }
        throw new IllegalStateException(
                engine.isEmpty() ? "missing engine; select one explicitly" : "unknown engine: " + engine);
    }

    public void select(MinecraftServer server, RagdollBackend backend) {
        switchTo(server, backend, mode);
    }

    public void switchTo(MinecraftServer server, RagdollBackend backend) {
        switchTo(server, backend, backend.defaultMode());
    }

    public void switchTo(MinecraftServer server, RagdollBackend backend, Mode next) {
        if (ODE_CONTROL) throw new IllegalStateException("isolated ODE4j control process");
        verify(server, backend, next);
        mode = next;
        engine = backend.id();
        setDirty();
    }

    public void setMode(MinecraftServer server, Mode next) {
        if (next != Mode.OFF) verify(server, selected(), next);
        mode = next;
        // 即使与默认值相同，也须保存管理员的明确选择。
        setDirty();
    }

    private void verify(MinecraftServer server, RagdollBackend backend, Mode next) {
        // 关闭时仍按旧指令的默认端验证引擎，但不启用模拟。
        Mode target = next == Mode.OFF ? backend.defaultMode() : next;
        backend.checkMode(target);
        RagdollPhysicsWorld.requireCompatible(server, backend, target);
        RagdollCorpseCommands.requireCompatible(server, backend, target);
        if (target == Mode.CLIENT) {
            RagdollClients.require(server, backend);
            return;
        }
        RagdollClients.requireCompatible(server, backend, target);
        try {
            backend.checkPlatform(System.getProperty("os.name"), System.getProperty("os.arch"));
            // 实际创建并释放目标世界，不能以类存在或平台名称代替初始化检查。
            try (var probe = backend.openServer(FMLPaths.GAMEDIR.get())) {
                probe.step();
            }
            verifiedServer = backend;
            serverFailure = null;
        } catch (RuntimeException | LinkageError failure) {
            String message = backend.id() + " initialization failed: " + failure;
            if (verifiedServer == backend) verifiedServer = null;
            if (verifiedServer == null) serverFailure = message;
            throw new IllegalStateException(message, failure);
        }
    }

    public String status(MinecraftServer server) {
        String prefix = "Ragdoll mode: " + mode.id() + "\nSelected engine: " + (engine.isEmpty() ? "none" : engine);
        String state;
        if (ODE_CONTROL) return prefix + "\nIsolated ODE4j control process";
        try {
            var backend = selected();
            verify(server, backend, mode);
            state = "available";
        } catch (IllegalStateException unavailable) {
            state = "unavailable: " + unavailable.getMessage();
        }
        return prefix + " (" + state + ")\nSolver for new deaths: "
                + (mode == Mode.OFF ? "none (simulation disabled)" : state.equals("available") ? engine : "none")
                + "\nJolt ReleaseDp: server or client, Windows x64 or Linux/macOS x64/arm64, "
                + RagdollBackend.JOLT.supportedKinds(Mode.SERVER) + "; no client fallback."
                + "\nRapier f64: server or client, Windows x64 or Linux (glibc)/macOS x64/arm64, "
                + RagdollBackend.RAPIER.supportedKinds(Mode.CLIENT) + "."
                + "\nFrostfleee: Java server or client, " + RagdollBackend.FROSTFLEEE.supportedKinds(Mode.CLIENT) + "."
                + "\nConflicting mods disable local simulation."
                + "\nOther skeletons retain original death. Load-bearing not verified.";
    }

    public Decision decide(MinecraftServer server, RagdollBackend.Kind kind) {
        if (mode == Mode.OFF) return Decision.DISABLED;
        boolean serverSkeleton = kind.serverSkeleton() != null;
        if (ODE_CONTROL && mode == Mode.SERVER && serverSkeleton) {
            if (!kind.supportsOdeControl()) throw new IllegalStateException("ODE control does not support " + kind);
            return new Decision(Mode.SERVER, null);
        }
        var backend = selected();
        Mode route = backend.requireRoute(mode, kind, serverSkeleton);
        if (route == Mode.CLIENT) {
            RagdollClients.require(server, backend);
        } else if (verifiedServer != backend) {
            throw new IllegalStateException(serverFailure == null ? "server engine not verified" : serverFailure);
        }
        return new Decision(route, backend);
    }

    public Decision direct(MinecraftServer server, RagdollSkeleton skeleton) {
        if (mode != Mode.SERVER) throw new IllegalStateException("corpse spawn requires server mode");
        for (var kind : RagdollBackend.Kind.values()) {
            if (kind.serverSkeleton() == skeleton) return decide(server, kind);
        }
        throw new IllegalStateException("unsupported server skeleton: " + skeleton.id());
    }

    static RagdollSettings load(CompoundTag tag) {
        RagdollSettings settings = new RagdollSettings(false);
        for (Mode mode : Mode.values()) {
            if (mode.id().equals(tag.getString("mode"))) settings.mode = mode;
        }
        settings.engine = tag.getString("engine");
        return settings;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("mode", mode.id());
        if (!engine.isEmpty()) tag.putString("engine", engine);
        return tag;
    }
}
