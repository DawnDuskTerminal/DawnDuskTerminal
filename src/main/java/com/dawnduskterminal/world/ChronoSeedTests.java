package com.dawnduskterminal.world;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.OptionalLong;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class ChronoSeedTests {
    private static final String DIMENSION = "dimensions/dawnduskterminal/chrono";
    private static final String PRESET = "serverconfig/dawnduskterminal-chrono-seed.txt";

    private ChronoSeedTests() {}

    @GameTest(template = "ddt_empty")
    public static void seedChangesUntilFirstChunkAndAfterRebuild(GameTestHelper helper) throws IOException {
        Path root = Files.createTempDirectory("ddt-chrono-seed-");
        try {
            Path dimension = root.resolve(DIMENSION);
            helper.assertTrue(ChronoSeed.load(root, 42) == 42, "Missing preset did not follow the overworld");
            Path region = Files.createDirectories(dimension.resolve("region"));
            Files.createFile(region.resolve("r.0.0.mca"));
            Files.write(region.resolve("r.-1.0.mca"), new byte[8192]);
            for (long seed : new long[] {Long.MIN_VALUE, Long.MAX_VALUE, 0}) {
                ChronoSeed.configure(root, OptionalLong.of(seed));
                helper.assertTrue(ChronoSeed.load(root, 42) == seed, "Empty regions locked the seed");
            }

            saveChunkLocation(dimension);
            ChronoSeed.configure(root, OptionalLong.of(-123));
            helper.assertTrue(ChronoSeed.load(root, 42) == 0, "Preset changed an existing dimension");
            Files.move(dimension, root.resolve("backup"));
            helper.assertTrue(ChronoSeed.load(root, 42) == -123, "Rebuilt dimension ignored the preset");
            saveChunkLocation(dimension);
            ChronoSeed.configure(root, OptionalLong.empty());
            helper.assertTrue(ChronoSeed.load(root, 42) == -123, "Reset changed existing terrain");
            Files.move(dimension, root.resolve("second-backup"));
            helper.assertTrue(ChronoSeed.load(root, 42) == 42, "Reset did not restore the overworld seed");
        } finally {
            deleteFixture(root);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void legacyChunksAndDamagedSeedRecordsAreProtected(GameTestHelper helper) throws IOException {
        Path root = Files.createTempDirectory("ddt-chrono-legacy-");
        try {
            Path dimension = root.resolve(DIMENSION);
            saveChunkLocation(dimension);
            ChronoSeed.configure(root, OptionalLong.of(123));
            helper.assertTrue(ChronoSeed.load(root, 42) == 42, "Old terrain adopted a new preset");
            Path record = dimension.resolve("dawnduskterminal-chrono-seed.lock");
            helper.assertTrue(Files.readString(record).equals("42"), "Legacy seed not recorded");
            for (String invalid : new String[] {"", "damaged", "9223372036854775808"}) {
                Files.writeString(record, invalid);
                rejectsLoad(helper, root);
                helper.assertTrue(Files.readString(record).equals(invalid), "Damaged record overwritten");
            }
        } finally {
            deleteFixture(root);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void invalidPresetAndUnknownRegionStateBlockGeneration(GameTestHelper helper) throws IOException {
        Path root = Files.createTempDirectory("ddt-chrono-invalid-");
        try {
            Files.createDirectories(root.resolve("serverconfig"));
            for (String invalid : new String[] {"abc", "1 2", "-9223372036854775809"}) {
                Files.writeString(root.resolve(PRESET), invalid);
                rejectsLoad(helper, root);
            }
            Files.writeString(root.resolve(PRESET), " \n");
            helper.assertTrue(ChronoSeed.load(root, 42) == 42, "Blank preset did not follow the overworld");
            Path region = Files.createDirectories(root.resolve(DIMENSION).resolve("region"));
            Files.write(region.resolve("r.0.0.mca"), new byte[3]);
            ChronoSeed.configure(root, OptionalLong.of(123));
            rejectsLoad(helper, root);
        } finally {
            deleteFixture(root);
        }
        helper.succeed();
    }

    private static void saveChunkLocation(Path dimension) throws IOException {
        Path region = Files.createDirectories(dimension.resolve("region"));
        byte[] header = new byte[8192];
        // 最后一个位置项指向第 2 号扇区，占用 1 个扇区。
        header[4094] = 2;
        header[4095] = 1;
        Files.write(region.resolve("r.1.0.mca"), header);
    }

    private static void rejectsLoad(GameTestHelper helper, Path root) {
        try {
            ChronoSeed.load(root, 42);
            helper.fail("Unsafe seed selection was accepted");
        } catch (IOException expected) {
            // 无法确认生成种子时应当拒绝加载。
        }
    }

    private static void deleteFixture(Path root) throws IOException {
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }
}
