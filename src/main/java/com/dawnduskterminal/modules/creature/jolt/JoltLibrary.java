package com.dawnduskterminal.modules.creature.jolt;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** JNI 绑定与调用 System.load 的类必须属于同一私有加载器，不能复用其他模组的全局工厂。 */
final class JoltLibrary extends ClassLoader {
    private static final String ROOT = "/META-INF/dawnduskterminal/jolt/jolt-jni-";
    private static final String ISOLATED = JoltLibrary.class.getPackageName() + ".isolated.";
    private static final String API_HASH = "62978ad5a706c662135736f9495fa17378e380b49d927186e9ba8e859248b81d";
    private final Map<String, byte[]> classes = new HashMap<>();

    enum Platform {
        LINUX_X64(
                "Linux64",
                "linux/x86-64",
                "libjoltjni.so",
                "86b60e4a380d3adf0dfae0b4632bdfc05b4b48005fe2f41e64a77892c5e4c833"),
        LINUX_ARM64(
                "Linux_ARM64",
                "linux/aarch64",
                "libjoltjni.so",
                "3ae9ea82b9ef89e69ed807f7877091b8207ee93a7635b482cd0a42fc1c2b4017"),
        MAC_X64(
                "MacOSX64",
                "osx/x86-64",
                "libjoltjni.dylib",
                "9dab923073c02dd59f415da4fb532bf9c562542b8d3b4a3bc7d0227d717b9b25"),
        MAC_ARM64(
                "MacOSX_ARM64",
                "osx/aarch64",
                "libjoltjni.dylib",
                "6ba412fa8873c894f771e6916b73a4c9df6cd98d62ea7eedc9a4f69abe4f975d"),
        WINDOWS_X64(
                "Windows64",
                "windows/x86-64",
                "joltjni.dll",
                "f997c056980e9f9efd541f48c06e6955144cf495f3f7b5c14ede59a7621cf437");

        private final String artifact;
        private final String entry;
        private final String file;
        private final String digest;

        Platform(String artifact, String directory, String file, String digest) {
            this.artifact = artifact;
            this.entry = directory + "/com/github/stephengold/" + file;
            this.file = file;
            this.digest = digest;
        }

        static Platform detect(String os, String arch) {
            String name = os.toLowerCase(Locale.ROOT);
            String cpu = arch.toLowerCase(Locale.ROOT);
            boolean x64 = cpu.equals("amd64") || cpu.equals("x86_64");
            boolean arm = cpu.equals("aarch64") || cpu.equals("arm64");
            if (name.equals("linux") && (arm || x64)) {
                return arm ? LINUX_ARM64 : LINUX_X64;
            }
            if ((name.equals("mac os x") || name.equals("darwin")) && (arm || x64)) {
                return arm ? MAC_ARM64 : MAC_X64;
            }
            if (name.startsWith("windows") && x64) {
                return WINDOWS_X64;
            }
            throw new IllegalStateException("Jolt 不支持此平台：" + os + "/" + arch);
        }

        byte[] nativeBytes() throws IOException {
            try (var zip = verifiedJar(artifact + "-8.0.0-ReleaseDp.jar", digest)) {
                for (ZipEntry item; (item = zip.getNextEntry()) != null; ) {
                    if (entry.equals(item.getName())) {
                        return zip.readAllBytes();
                    }
                }
            }
            throw new IOException("Jolt 原生库缺失：" + entry);
        }

        Path extract(Path cache) throws IOException {
            byte[] bytes = nativeBytes();
            Path directory = Files.createDirectories(cache.resolve(digest));
            Path library = directory.resolve(file);
            if (!Files.exists(library, LinkOption.NOFOLLOW_LINKS)) {
                Path temporary = Files.createTempFile(directory, "jolt-", ".tmp");
                try {
                    Files.write(temporary, bytes);
                    Files.move(temporary, library);
                } catch (FileAlreadyExistsException concurrent) {
                    // 另一进程已发布文件，仍须校验完整内容。
                } finally {
                    Files.deleteIfExists(temporary);
                }
            }
            if (!Files.isRegularFile(library, LinkOption.NOFOLLOW_LINKS)
                    || !Arrays.equals(bytes, Files.readAllBytes(library))) {
                throw new IOException("Jolt 原生库缓存校验失败：" + library);
            }
            return library.toAbsolutePath();
        }
    }

    private JoltLibrary() throws IOException {
        super(getPlatformClassLoader());
        try (var zip = verifiedJar("Linux64-8.0.0.jar", API_HASH)) {
            for (ZipEntry item; (item = zip.getNextEntry()) != null; ) {
                String name = item.getName();
                if (name.startsWith("com/github/stephengold/joltjni/") && name.endsWith(".class")) {
                    classes.put(name, zip.readAllBytes());
                }
            }
        }
    }

    static JoltRuntime.Binding load(Path cache) throws IOException, ReflectiveOperationException {
        Platform platform = Platform.detect(System.getProperty("os.name"), System.getProperty("os.arch"));
        var loader = new JoltLibrary();
        var type = loader.loadClass(ISOLATED + "JoltBinding").asSubclass(JoltRuntime.Binding.class);
        var binding = type.getConstructor().newInstance();
        binding.load(platform.extract(cache));
        return binding;
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        if (name.equals(JoltRuntime.Binding.class.getName())) {
            return JoltRuntime.Binding.class;
        }
        // 跨加载器只共享求解接口、骨架和坐标值类型，不从其他模组解析 JNI 类。
        if (name.startsWith("com.dawnduskterminal.modules.creature.jolt.JoltLocalWorld")
                || name.startsWith("com.dawnduskterminal.modules.creature.entity.RagdollScene")
                || name.startsWith("com.dawnduskterminal.modules.creature.entity.RagdollSolver")
                || name.startsWith("com.dawnduskterminal.modules.creature.entity.RagdollSkeleton")
                || name.equals("com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity$Segment")
                || name.equals("net.minecraft.world.phys.Vec3")
                || name.equals("net.minecraft.world.phys.AABB")
                || name.startsWith("org.joml.")) {
            return JoltLibrary.class.getClassLoader().loadClass(name);
        }
        String resource = name.replace('.', '/') + ".class";
        byte[] bytes = classes.remove(resource);
        if (name.startsWith(ISOLATED)) {
            try (var input = JoltLibrary.class.getResourceAsStream("/" + resource)) {
                if (input != null) {
                    bytes = input.readAllBytes();
                }
            } catch (IOException failure) {
                throw new ClassNotFoundException(name, failure);
            }
        }
        if (bytes == null) {
            throw new ClassNotFoundException(name);
        }
        return defineClass(name, bytes, 0, bytes.length);
    }

    private static ZipInputStream verifiedJar(String name, String expected) throws IOException {
        try (InputStream input = JoltLibrary.class.getResourceAsStream(ROOT + name)) {
            if (input == null) {
                throw new IOException("Jolt 资源缺失：" + name);
            }
            byte[] bytes = input.readAllBytes();
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(bytes);
            if (!expected.equals(HexFormat.of().formatHex(hash))) {
                throw new IOException("Jolt 资源校验失败：" + name);
            }
            return new ZipInputStream(new ByteArrayInputStream(bytes));
        } catch (NoSuchAlgorithmException failure) {
            throw new IOException(failure);
        }
    }
}
