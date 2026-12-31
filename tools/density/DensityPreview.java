import com.dawnduskterminal.world.ChronoTerrain;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

public final class DensityPreview {
    private static final int WIDTH = 512;
    private static final int HEIGHT = -ChronoTerrain.BOTTOM_Y;
    private static final Gson GSON = new Gson();

    private static JsonObject read(String id, String folder) throws Exception {
        String[] parts = id.split(":");
        Path path = Path.of("src/main/resources/data", parts[0], "worldgen", folder, parts[1] + ".json");
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static double number(JsonObject obj, String key) {
        return obj.get(key).getAsDouble();
    }

    public static void main(String[] args) throws Exception {
        // 独立进程只需初始化密度函数的编解码器。完整引导需要正在运行的 NeoForge 加载器。
        var flag = Bootstrap.class.getDeclaredField("isBootstrapped");
        flag.setAccessible(true);
        flag.setBoolean(null, true);
        var zero = DensityFunctions.zero();
        var terrain = new ChronoTerrain(zero, zero, zero, zero, zero);
        double[] offsets = new double[HEIGHT];
        for (int i = 0; i < HEIGHT - 1; i++) {
            offsets[i] = terrain.compute(new SinglePointContext(0, -1 - i, 0));
        }
        offsets[HEIGHT - 1] = offsets[HEIGHT - 2];

        long seed = Long.parseLong(args[0]);
        int x0 = Integer.parseInt(args[1]) - WIDTH / 2;
        int z0 = Integer.parseInt(args[2]);
        var random = new XoroshiroRandomSource(seed).forkPositional();
        var settings = read("dawnduskterminal:chrono", "noise_settings");
        var density = settings.getAsJsonObject("noise_router").getAsJsonObject("final_density");
        var islands =
                read(density.get("islands").getAsString(), "density_function").getAsJsonObject("argument");
        var sum = islands.getAsJsonObject("when_in_range");
        var noise = sum.getAsJsonObject("argument2");
        if (settings.get("legacy_random_source").getAsBoolean()
                || islands.get("min_inclusive").getAsInt() > -HEIGHT
                || islands.get("max_exclusive").getAsInt() <= 0
                || !noise.get("type").getAsString().equals("minecraft:old_blended_noise")) {
            throw new IllegalStateException("地下密度配置已经改变，请更新采样方式。");
        }
        var base = BlendedNoise.createUnseeded(
                        number(noise, "xz_scale"),
                        number(noise, "y_scale"),
                        number(noise, "xz_factor"),
                        number(noise, "y_factor"),
                        number(noise, "smear_scale_multiplier"))
                .withNewRandom(random.fromHashOf("minecraft:terrain"));
        var strata = density.getAsJsonObject("strata");
        var layer = strata.getAsJsonObject("argument2");
        String key = layer.get("noise").getAsString();
        var params = read(key, "noise");
        var detail = NormalNoise.create(
                random.fromHashOf(key),
                params.get("firstOctave").getAsInt(),
                GSON.fromJson(params.get("amplitudes"), double[].class));
        double sx = number(layer, "xz_scale"), sy = number(layer, "y_scale");
        int w = 4 * settings.getAsJsonObject("noise").get("size_horizontal").getAsInt();
        int h = 4 * settings.getAsJsonObject("noise").get("size_vertical").getAsInt();
        int left = Math.floorDiv(x0, w) * w;
        int[] planes = new int[17];
        int span = 160;
        var volume = ByteBuffer.allocate(span * span * HEIGHT * Double.BYTES).order(ByteOrder.LITTLE_ENDIAN);
        var data = ByteBuffer.allocate(WIDTH * HEIGHT * planes.length * Double.BYTES)
                .order(ByteOrder.LITTLE_ENDIAN);
        for (int dz = -104; dz <= 104; dz++) {
            boolean slice = dz % 13 == 0;
            boolean inside = dz >= -span / 2 && dz < span / 2;
            if (!slice && !inside) continue;
            int z = z0 + dz;
            if (slice) planes[8 + dz / 13] = z;
            int margin = (WIDTH - span) / 2;
            int back = Math.floorDiv(z, w) * w;
            double[][][] grid = new double[(x0 + WIDTH - 1 - left) / w + 2][HEIGHT / h + 1][2];
            for (int i = 0; i < grid.length; i++) {
                for (int j = 0; j <= HEIGHT / h; j++) {
                    for (int k = 0; k < 2; k++) {
                        grid[i][j][k] = number(sum, "argument1")
                                + base.compute(new SinglePointContext(left + i * w, j * h - HEIGHT, back + k * w));
                    }
                }
            }
            // 与 NoiseChunk 一致，先沿 Y、X、Z 插值，再逐格计算切层噪声。
            for (int y = -1; y >= -HEIGHT; y--) {
                int j = (y + HEIGHT) / h;
                double dy = Math.floorMod(y, h) / (double) h;
                int trim = slice ? 0 : margin;
                for (int x = x0 + trim; x < x0 + WIDTH - trim; x++) {
                    int i = (x - left) / w;
                    double island = Mth.lerp3(
                            dy,
                            Math.floorMod(x, w) / (double) w,
                            (z - back) / (double) w,
                            grid[i][j][0],
                            grid[i][j + 1][0],
                            grid[i + 1][j][0],
                            grid[i + 1][j + 1][0],
                            grid[i][j][1],
                            grid[i][j + 1][1],
                            grid[i + 1][j][1],
                            grid[i + 1][j + 1][1]);
                    double cut = number(strata, "argument1") + detail.getValue(x * sx, y * sy, z * sx);
                    double value = Math.min(island, cut);
                    if (slice) data.putDouble(value);
                    if (inside && x >= x0 + margin && x < x0 + WIDTH - margin) volume.putDouble(value);
                }
            }
        }
        var output = Path.of(args[3]);
        Files.createDirectories(output.getParent());
        Files.writeString(
                output,
                Files.readString(Path.of("tools/density/preview.html"))
                        .replace("@VIEWER@", Files.readString(Path.of("tools/density/volume.js")))
                        .replace("@SPAN@", Integer.toString(span))
                        .replace("@VOLUME@", Base64.getEncoder().encodeToString(volume.array()))
                        .replace("@SEED@", Long.toString(seed))
                        .replace("@LEFT@", Integer.toString(x0))
                        .replace("@PLANES@", GSON.toJson(planes))
                        .replace("@OFFSETS@", GSON.toJson(offsets))
                        .replace("@DATA@", Base64.getEncoder().encodeToString(data.array())));
        System.out.println(output);
    }
}
