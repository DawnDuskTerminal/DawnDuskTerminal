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

    public record Decision(Mode route, RagdollBackend backend) {
        public static final Decision DISABLED = new Decision(Mode.OFF, null);

        public Decision {
            if (!valid(route, backend)) throw new IllegalArgumentException("Invalid death route");
        }

        public static boolean valid(Mode route, RagdollBackend backend) {
            if (route == null) return false;
            if (backend == null) return route == Mode.OFF;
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
        throw new IllegalStateException(engine.isEmpty() ? "缺少引擎，须显式选择" : "未知引擎：" + engine);
    }

    public void select(MinecraftServer server, RagdollBackend backend) {
        switchTo(server, backend, mode);
    }

    public void switchTo(MinecraftServer server, RagdollBackend backend) {
        switchTo(server, backend, backend.defaultMode());
    }

    public void switchTo(MinecraftServer server, RagdollBackend backend, Mode next) {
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
            String message = backend.id() + " 初始化失败：" + failure;
            if (verifiedServer == backend) verifiedServer = null;
            if (verifiedServer == null) serverFailure = message;
            throw new IllegalStateException(message, failure);
        }
    }

    public String status(MinecraftServer server) {
        String prefix = "布娃娃模式：" + mode.id() + "\n已选引擎：" + (engine.isEmpty() ? "无" : engine);
        String state;
        boolean available;
        try {
            var backend = selected();
            verify(server, backend, mode);
            state = "可用";
            available = true;
        } catch (IllegalStateException unavailable) {
            state = "不可用：" + unavailable.getMessage();
            available = false;
        }
        return prefix + "（" + state + "）\n新死亡求解端："
                + (mode == Mode.OFF ? "无（模拟已关闭）" : available ? engine : "无")
                + "\nJolt ReleaseDp：支持服务端或客户端，平台为 Windows x64 或 Linux/macOS x64/arm64，支持："
                + RagdollBackend.JOLT.supportedKinds(Mode.SERVER) + "；无客户端回退。"
                + "\nRapier f64：支持服务端或客户端，平台为 Windows x64 或 Linux（glibc）/macOS x64/arm64，支持："
                + RagdollBackend.RAPIER.supportedKinds(Mode.CLIENT) + "。"
                + "\nFrostfleee：Java 服务端或客户端，支持：" + RagdollBackend.FROSTFLEEE.supportedKinds(Mode.CLIENT)
                + "。"
                + "\n存在冲突模组时禁用本地模拟。"
                + "\n其他骨架保留原版死亡。未验证承重。";
    }

    public Decision decide(MinecraftServer server, RagdollBackend.Kind kind) {
        if (mode == Mode.OFF) return Decision.DISABLED;
        var backend = selected();
        Mode route = backend.requireRoute(mode, kind, kind.serverSkeleton() != null);
        if (route == Mode.CLIENT) {
            RagdollClients.require(server, backend);
        } else if (verifiedServer != backend) {
            throw new IllegalStateException(serverFailure == null ? "服务端引擎尚未验证" : serverFailure);
        }
        return new Decision(route, backend);
    }

    public Decision direct(MinecraftServer server, RagdollSkeleton skeleton) {
        if (mode != Mode.SERVER) throw new IllegalStateException("投放遗体需要服务端模式");
        for (var kind : RagdollBackend.Kind.values()) {
            if (kind.serverSkeleton() == skeleton) return decide(server, kind);
        }
        throw new IllegalStateException("不支持的服务端骨架：" + skeleton.id());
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
