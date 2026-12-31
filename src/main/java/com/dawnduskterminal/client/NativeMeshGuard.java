package com.dawnduskterminal.client;

import com.dawnduskterminal.DawnDuskTerminal;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** 目录锁串行化检查、创建与删除，运行标记上的独占锁则由所属进程持有至退出。 */
final class NativeMeshGuard implements AutoCloseable {
    private static final String LEGACY = "dawnduskterminal-native.crash-marker";
    private final Path config;
    private Path marker;
    // 运行期间通过此通道持有标记文件的锁，以便其他进程区分运行中的实例与崩溃后遗留的标记。
    private FileChannel owner;

    NativeMeshGuard(Path config) throws IOException {
        this.config = Files.createDirectories(config);
    }

    /** 返回阻止本次加载的标记路径；成功取得运行标记时返回 null。 */
    synchronized Path acquire(boolean force) throws IOException {
        try (var gate = openGate();
                var ignored = gate.lock()) {
            if (!force) {
                Path stale = findStaleMarker();
                if (stale != null) {
                    return stale;
                }
            }
            marker = Files.createTempFile(config, LEGACY + "-", ".run");
            owner = FileChannel.open(marker, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
            owner.lock();
            Runtime.getRuntime().addShutdownHook(new Thread(this::close, "ddt-native-marker"));
            return null;
        }
    }

    FileChannel openGate() throws IOException {
        // 锁文件不得删除，否则等待者与新进程可能分别锁定不同的文件。
        return FileChannel.open(
                config.resolve("dawnduskterminal-native.lock"),
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,
                LinkOption.NOFOLLOW_LINKS);
    }

    private Path findStaleMarker() throws IOException {
        Path legacy = config.resolve(LEGACY);
        if (!Files.notExists(legacy, LinkOption.NOFOLLOW_LINKS)) {
            return legacy;
        }
        try (var entries = Files.newDirectoryStream(config, LEGACY + "-*.run")) {
            for (Path path : entries) {
                try (var channel = FileChannel.open(path, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
                        var lock = channel.tryLock()) {
                    if (lock != null) {
                        return path;
                    }
                }
            }
        }
        return null;
    }

    @Override
    public synchronized void close() {
        if (marker == null) {
            return;
        }
        try (var gate = openGate();
                var ignored = gate.lock()) {
            if (owner != null) {
                owner.close();
            }
            Files.deleteIfExists(marker);
            marker = null;
        } catch (IOException | RuntimeException exception) {
            DawnDuskTerminal.LOGGER.warn("无法清理本进程的 native 运行标记 {}", marker, exception);
        }
    }
}
