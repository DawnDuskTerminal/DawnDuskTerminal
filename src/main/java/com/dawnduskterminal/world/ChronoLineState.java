package com.dawnduskterminal.world;

import com.dawnduskterminal.config.DdtConfig;
import com.dawnduskterminal.config.DdtConfig.ChronoConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

public final class ChronoLineState extends SavedData {
    private static final String DATA_NAME = "dawnduskterminal_chrono_line";
    private static volatile ChronoLine serverLine;
    public static final ClientSession CLIENT = new ClientSession();

    private ChronoLine line;

    public ChronoLineState(long seed) {
        this.line = ChronoLine.create(RandomSource.create(seed));
        setDirty();
    }

    public ChronoLineState(ChronoLine line) {
        this.line = Objects.requireNonNull(line);
    }

    public ChronoLine line() {
        return this.line;
    }

    public void setLine(ChronoLine line) {
        if (!line.equals(this.line)) {
            this.line = Objects.requireNonNull(line);
            setDirty();
        }
    }

    public static ChronoLineState load(CompoundTag tag, HolderLookup.Provider registries) {
        return new ChronoLineState(ChronoLine.CODEC
                .parse(NbtOps.INSTANCE, tag.getCompound("line"))
                .getOrThrow(error -> new IllegalStateException("Invalid saved chrono line: " + error)));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(
                "line",
                ChronoLine.CODEC
                        .encodeStart(NbtOps.INSTANCE, this.line)
                        .getOrThrow(error -> new IllegalStateException("Cannot save chrono line: " + error)));
        return tag;
    }

    public static ChronoLineState get(ServerLevel anyLevel) {
        ServerLevel overworld = anyLevel.getServer().overworld();
        Path dataFile = overworld
                .getServer()
                .getWorldPath(LevelResource.ROOT)
                .resolve("data")
                .resolve(DATA_NAME + ".dat");
        return get(overworld.getDataStorage(), overworld.getSeed(), dataFile);
    }

    static ChronoLineState get(DimensionDataStorage storage, long seed, Path dataFile) {
        return storage.computeIfAbsent(
                new SavedData.Factory<>(
                        () -> {
                            // 原版会捕获读档异常并尝试创建数据；仅在确认文件不存在时允许创建。
                            if (!Files.notExists(dataFile)) {
                                throw new IllegalStateException("Cannot load chrono line from " + dataFile
                                        + "; refusing to replace existing or inaccessible saved data");
                            }
                            return new ChronoLineState(seed);
                        },
                        ChronoLineState::load,
                        null),
                DATA_NAME);
    }

    public static ChronoLine serverLine() {
        ChronoLine line = serverLine;
        return line != null ? line : ChronoLine.fallback();
    }

    public static boolean hasServerLine() {
        return serverLine != null;
    }

    public static void setServerLine(ChronoLine line) {
        serverLine = line;
    }

    /** 仅在服务端世界生成任务全部结束后清除快照。 */
    public static void resetServerLine() {
        serverLine = null;
    }

    public static ChronoLine clientLine() {
        return CLIENT.view().line();
    }

    public static void setClientLine(ChronoLine line) {
        CLIENT.view = new ClientView(line, CLIENT.view.remoteConfig());
    }

    public static void resetClientLine() {
        CLIENT.logout(null);
    }

    /** 光照线程一次读取同一连接的线与配置，避免换服时混用两份数据。 */
    public record ClientView(ChronoLine remoteLine, ChronoConfig remoteConfig) {
        private static final ClientView EMPTY = new ClientView(null, null);

        public ChronoLine line() {
            return remoteLine != null ? remoteLine : serverLine();
        }

        public ChronoConfig config() {
            return remoteConfig != null ? remoteConfig : DdtConfig.chronoConfig();
        }
    }

    /** 连接身份仅由客户端主线程检查；渲染与光照线程只读取已发布的快照。 */
    public static final class ClientSession {
        private Connection connection;
        private volatile ClientView view = ClientView.EMPTY;

        public void login(Connection connection) {
            if (this.connection != connection) {
                this.connection = connection;
                view = ClientView.EMPTY;
            }
        }

        public void logout(Connection connection) {
            if (connection == null || this.connection == connection) {
                this.connection = null;
                view = ClientView.EMPTY;
            }
        }

        void acceptLine(Connection source, ChronoLine line) {
            if (connection != null && connection == source) {
                view = new ClientView(line, view.remoteConfig());
            }
        }

        void acceptConfig(Connection source, ChronoConfig config) {
            if (connection != null && connection == source) {
                view = new ClientView(view.remoteLine(), config);
            }
        }

        public ClientView view() {
            return view;
        }
    }
}
