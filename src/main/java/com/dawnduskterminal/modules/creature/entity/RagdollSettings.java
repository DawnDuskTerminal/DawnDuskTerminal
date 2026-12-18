package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.fml.loading.FMLEnvironment;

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

    private static final Factory<RagdollSettings> FACTORY = new Factory<>(
            () -> new RagdollSettings(Boolean.getBoolean("ddt.ragdoll.serverDefault") && !FMLEnvironment.production),
            (tag, registries) -> load(tag),
            null);
    private Mode mode;

    RagdollSettings(boolean developmentServer) {
        mode = developmentServer ? Mode.SERVER : Mode.CLIENT;
    }

    public static RagdollSettings get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "dawnduskterminal_ragdoll");
    }

    public Mode mode() {
        return mode;
    }

    public Mode route(boolean serverSkeleton) {
        return mode == Mode.SERVER && !serverSkeleton ? Mode.CLIENT : mode;
    }

    public void setMode(Mode mode) {
        this.mode = mode;
        // 即使与默认值相同，也须保存管理员的明确选择。
        setDirty();
    }

    static RagdollSettings load(CompoundTag tag) {
        RagdollSettings settings = new RagdollSettings(false);
        for (Mode mode : Mode.values()) {
            if (mode.id().equals(tag.getString("mode"))) settings.mode = mode;
        }
        return settings;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("mode", mode.id());
        return tag;
    }
}
