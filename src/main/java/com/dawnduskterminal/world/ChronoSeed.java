package com.dawnduskterminal.world;

import com.dawnduskterminal.registry.DimensionRegistry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.OptionalLong;

/** 预设随存档保留，生效记录随晨昏线维度一起移走。 */
public final class ChronoSeed {
    private static final String PRESET = "serverconfig/dawnduskterminal-chrono-seed.txt";
    private static final String RECORD = "dawnduskterminal-chrono-seed.lock";

    private ChronoSeed() {}

    public static long load(MinecraftServer server) {
        try {
            return load(
                    server.getWorldPath(LevelResource.ROOT),
                    server.getWorldData().worldGenOptions().seed());
        } catch (IOException error) {
            throw new UncheckedIOException("无法确定晨昏线维度的生成种子。", error);
        }
    }

    static long load(Path root, long overworldSeed) throws IOException {
        Path dimension = DimensionType.getStorageFolder(DimensionRegistry.CHRONO, root);
        Path record = dimension.resolve(RECORD);
        OptionalLong previous = read(record, false);
        // 已有区块但没有记录的旧存档原本使用主世界种子，不能直接套用新预设。
        long seed = hasChunks(dimension.resolve("region"))
                ? previous.orElse(overworldSeed)
                : read(root.resolve(PRESET), true).orElse(overworldSeed);
        if (previous.isEmpty() || previous.getAsLong() != seed) {
            // 只有记录成功落盘后才允许首次生成，避免下次启动误判为旧存档。
            write(record, Long.toString(seed));
        }
        return seed;
    }

    public static OptionalLong requested(MinecraftServer server) throws IOException {
        return read(server.getWorldPath(LevelResource.ROOT).resolve(PRESET), true);
    }

    public static void configure(MinecraftServer server, OptionalLong seed) throws IOException {
        configure(server.getWorldPath(LevelResource.ROOT), seed);
    }

    static void configure(Path root, OptionalLong seed) throws IOException {
        write(root.resolve(PRESET), seed.isPresent() ? Long.toString(seed.getAsLong()) : "");
    }

    private static OptionalLong read(Path file, boolean allowBlank) throws IOException {
        if (Files.notExists(file, LinkOption.NOFOLLOW_LINKS)) {
            return OptionalLong.empty();
        }
        String text = Files.readString(file).strip();
        if (allowBlank && text.isEmpty()) {
            return OptionalLong.empty();
        }
        try {
            return OptionalLong.of(Long.parseLong(text));
        } catch (NumberFormatException error) {
            throw new IOException("种子必须是有符号的 64 位十进制整数：" + file, error);
        }
    }

    private static void write(Path file, String value) throws IOException {
        Path directory = Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(directory, "ddt-seed-", ".tmp");
        try {
            Files.writeString(temporary, value);
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException error) {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException cleanup) {
                error.addSuppressed(cleanup);
            }
            throw error;
        }
    }

    private static boolean hasChunks(Path region) throws IOException {
        if (Files.notExists(region, LinkOption.NOFOLLOW_LINKS)) {
            return false;
        }
        // 原版读取空区域时也可能创建文件。首个扇区的 1024 个位置项中，非零项才表示已有区块。
        try (var files = Files.newDirectoryStream(region, "r.*.*.mca")) {
            for (Path file : files) {
                if (!Files.isRegularFile(file)) {
                    throw new IOException("无法确认晨昏线区域文件的状态：" + file);
                }
                try (var input = Files.newInputStream(file)) {
                    byte[] locations = input.readNBytes(4096);
                    if (locations.length != 0 && locations.length != 4096) {
                        throw new IOException("晨昏线区域文件的区块位置表不完整：" + file);
                    }
                    for (byte value : locations) {
                        if (value != 0) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }
}
