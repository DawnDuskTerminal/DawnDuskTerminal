package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.modules.creature.entity.RagdollBackend;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;

/** 两端共享 JNI 符号与缓存，不引用客户端专属类型。每个场景仅允许所属线程访问。 */
public final class RapierNative {
    // 关节的第 19 项为类型。母体的每个球关节均须携带此标记，原生端会核对整具拓扑。
    public static final int MOTHER_BALL = 3;

    private static boolean loaded;

    private RapierNative() {}

    public static synchronized void load(Path cache) {
        String library = RagdollBackend.rapierLibrary(System.getProperty("os.name"), System.getProperty("os.arch"));
        if (loaded) return;
        try {
            byte[] bytes = verifiedBytes(library);
            Path file = extract(cache, library, bytes);
            System.load(file.toAbsolutePath().toString());
            verifyAbi(abi());
            loaded = true;
        } catch (IOException | LinkageError e) {
            throw new IllegalStateException("Rapier JNI initialization failed: " + e, e);
        }
    }

    // Windows 不允许删除已映射的 DLL。按摘要分目录复用文件，并在每次加载前校验实际内容。
    static Path extract(Path cache, String library, byte[] bytes) throws IOException {
        Path directory = Files.createDirectories(cache.resolve(sha256(bytes)));
        Path file = directory.resolve(library.substring(library.lastIndexOf('/') + 1));
        if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
            Path temporary = Files.createTempFile(directory, "rapier-", ".tmp");
            try {
                Files.write(temporary, bytes);
                Files.move(temporary, file);
            } catch (FileAlreadyExistsException concurrent) {
                // 另一进程已发布文件，仍须校验实际内容。
            } finally {
                Files.deleteIfExists(temporary);
            }
        }
        if (!matchesCache(file, bytes)) throw new IOException("Rapier JNI cache mismatch: " + file);
        return file;
    }

    private static boolean matchesCache(Path file, byte[] bytes) throws IOException {
        var attributes = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!attributes.isRegularFile() || attributes.size() != bytes.length) return false;
        try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            byte[] buffer = new byte[8192];
            int offset = 0;
            while (offset < bytes.length) {
                int length = Math.min(buffer.length, bytes.length - offset);
                if (input.readNBytes(buffer, 0, length) != length) return false;
                if (!Arrays.equals(bytes, offset, offset + length, buffer, 0, length)) return false;
                offset += length;
            }
            return input.read() == -1;
        }
    }

    static byte[] verifiedBytes(String name) throws IOException {
        try (var lib = RapierNative.class.getResourceAsStream(name);
                var digest = RapierNative.class.getResourceAsStream(name + ".sha256")) {
            if (lib == null || digest == null) throw new IOException("Missing Rapier JNI library or digest: " + name);
            byte[] bytes = lib.readAllBytes();
            if (bytes.length == 0
                    || !sha256(bytes).equals(new String(digest.readAllBytes(), StandardCharsets.US_ASCII))) {
                throw new IOException("Rapier JNI checksum mismatch");
            }
            return bytes;
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    static void verifyAbi(int abi) {
        if (abi != 308) throw new IllegalStateException("Rapier JNI requires ABI 3, f64 (308); received " + abi);
    }

    private static native int abi();

    public static native long open();

    public static native long create(
            long scene,
            double[] parts,
            double[] joints,
            double gravityScale,
            double linearDrag,
            double angularDrag,
            boolean selfCollision);

    static native void step(long scene, double[] terrain);

    public static native void advance(long scene);

    public static native long install(long scene, double[] box);

    public static native void uninstall(long scene, long block);

    public static native double[] contacts(long scene, double[] box);

    public static native double[] obstacles(long scene, long rig, boolean placement, boolean corpsesOnly);

    public static native void place(long scene, long rig, int part, double[] pose);

    public static native void velocity(long scene, long rig, int part, double[] velocities);

    public static native void impulse(long scene, long rig, int part, double[] impulseAndPoint, boolean load);

    public static native void wake(long scene, long rig);

    public static native int read(long scene, long rig, double[] pose);

    public static native void remove(long scene, long rig);

    public static native void close(long scene);
}
