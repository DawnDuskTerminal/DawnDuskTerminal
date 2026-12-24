package com.dawnduskterminal.modules.experiment.world.music;

import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.world.ChronoTemperature;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomSupport;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 群系到风格的映射：名单为主判据，气候兜底，地形只把地表档改判为地下档或高山档。
 * <p>
 * 名单只写「气候不可信或气候没有意义」的群系：晨昏线移植时被改写温湿度的、洞穴、山峰、下界与末地。
 * 其余群系按温度与湿度归类，因此第三方模组新增的群系不会漏。
 */
public final class StyleTable {
    private static final int DEPTH_LIMIT = 12;
    private static final int PEAK_HEIGHT = 96;
    private static final int CLIMATE_CELL_SIZE = 128;

    /** 寒带采用二拍子，以 F 自然小调为基础，正格终止时升高第七级。 */
    public static final StyleProfile FRIGID = new StyleProfile(
            "frigid",
            new int[] {53, 55, 56, 58, 60, 61, 63, 65, 67, 68, 70, 72, 73, 75},
            7,
            7,
            new int[] {0, 2, 4},
            new int[] {0, 2},
            4,
            7,
            2,
            11,
            4,
            4,
            0.18F,
            0.08F,
            0.12F,
            64,
            false,
            Texture.MELODY);

    /** 干旱：埃及与中东 maqam，D 上的 Hijaz，4/4。 */
    public static final StyleProfile DESERT = new StyleProfile(
            "desert",
            new int[] {62, 63, 66, 67, 69, 70, 72, 74, 75, 78, 79, 81, 82, 84},
            0,
            7,
            new int[] {0, 2, 3, 4},
            new int[] {0, 2, 4, 6},
            8,
            7,
            0,
            12,
            3,
            5,
            0.16F,
            0.10F,
            0.30F,
            -1,
            false,
            Texture.MELODY);

    /** 湿热：印尼 slendro 近似，五声，4/4。 */
    public static final StyleProfile JUNGLE = new StyleProfile(
            "jungle",
            new int[] {60, 62, 65, 67, 69, 72, 74, 77, 79, 81, 84, 86, 89, 91, 93},
            0,
            5,
            new int[] {0, 2, 3},
            new int[] {0, 2, 4, 6},
            8,
            5,
            0,
            9,
            3,
            4,
            0.10F,
            0.06F,
            0.08F,
            -1,
            false,
            Texture.ARPEGGIO);

    /** 潮湿：美国南方蓝调，蓝调五声，4/4 摇摆。 */
    public static final StyleProfile SWAMP = new StyleProfile(
            "swamp",
            new int[] {60, 63, 65, 66, 67, 70, 72, 75, 77, 78, 79, 82, 84, 87, 89, 90, 91, 94},
            6,
            6,
            new int[] {0, 2, 4},
            new int[] {0, 2, 4, 6},
            8,
            7,
            0,
            12,
            3,
            5,
            0.14F,
            0.16F,
            0.15F,
            -1,
            true,
            Texture.MELODY);

    /** 温带：欧洲民歌，C 大调与混合利底亚，4/4。 */
    public static final StyleProfile TEMPERATE = new StyleProfile(
            "temperate",
            new int[] {48, 50, 52, 53, 55, 57, 59, 60, 62, 64, 65, 67, 69, 71, 72},
            7,
            7,
            new int[] {0, 2, 3, 4, 5},
            new int[] {0, 2, 4, 6},
            8,
            7,
            2,
            13,
            4,
            4,
            0.12F,
            0.10F,
            0.12F,
            -1,
            false,
            Texture.MELODY);

    /** 高山：安第斯山歌，D 五声，6/8。 */
    public static final StyleProfile MOUNTAINS = new StyleProfile(
            "mountains",
            new int[] {62, 64, 67, 69, 71, 74, 76, 79, 81, 83, 86, 88, 91, 93, 95},
            0,
            5,
            new int[] {0, 2, 3},
            new int[] {0, 3},
            6,
            5,
            0,
            9,
            4,
            5,
            0.24F,
            0.08F,
            0.06F,
            -1,
            false,
            Texture.SUSTAIN);

    /** 地下：低音半音、三全音与停顿构成恐怖风格。 */
    public static final StyleProfile UNDERGROUND = new StyleProfile(
            "underground",
            new int[] {48, 49, 51, 53, 54, 56, 58, 60, 61, 63, 65, 66, 68, 70, 72},
            0,
            7,
            new int[] {0, 1, 4},
            new int[] {0, 2, 4, 6},
            8,
            6,
            0,
            12,
            4,
            5,
            0.30F,
            0.14F,
            0.05F,
            -1,
            false,
            Texture.SUSTAIN);

    /** 天门：明亮的升四级、宽音域上行与 7/8 拍。 */
    public static final StyleProfile FLOATREES = new StyleProfile(
            "floatrees",
            new int[] {62, 64, 66, 68, 69, 71, 73, 74, 76, 78, 80, 81, 83, 85, 86, 88, 90, 92, 93, 95, 97},
            7,
            7,
            new int[] {0, 3, 4},
            new int[] {0, 2, 4},
            7,
            6,
            0,
            19,
            6,
            7,
            0.22F,
            0.12F,
            0.18F,
            -1,
            false,
            Texture.MELODY);

    /**
     * 暖湿低缓林地：C 大调五声音阶，4/4。
     * <p>
     * 音阶只含宫、商、角、徵、羽五音，即大调五声，落在 C 上：C D E G A。
     * 旋律与其他档共用同一套生成器，音阶、节奏与收束共同决定其风格，不另设骨干句与加花。
     */
    public static final StyleProfile MAJOR_PENTATONIC = new StyleProfile(
            "major_pentatonic",
            new int[] {48, 50, 52, 55, 57, 60, 62, 64, 67, 69, 72, 74, 76, 79, 81},
            5,
            5,
            new int[] {0, 2, 3},
            new int[] {0, 2, 4, 6},
            8,
            6,
            0,
            14,
            3,
            4,
            0.16F,
            0.10F,
            0.10F,
            -1,
            false,
            Texture.MELODY);

    private static final List<StyleProfile> ALL =
            List.of(FRIGID, DESERT, JUNGLE, SWAMP, TEMPERATE, MOUNTAINS, UNDERGROUND, MAJOR_PENTATONIC, FLOATREES);

    private static final Map<ResourceLocation, StyleProfile> BY_BIOME = new LinkedHashMap<>();
    private static final Map<String, StyleProfile> BY_NAME = new LinkedHashMap<>();

    static {
        for (StyleProfile profile : ALL) {
            BY_NAME.put(profile.name(), profile);
        }
        // 旧存档以原风格名记录当前乐句。
        BY_NAME.put("jiangnan", MAJOR_PENTATONIC);
        // 晨昏线移植时被改写温湿度的群系
        put("dawnduskterminal", "jungle", JUNGLE);
        put("dawnduskterminal", "swamp", SWAMP);
        put("dawnduskterminal", "birch_forest", TEMPERATE);
        put("dawnduskterminal", "old_growth_birch_forest", TEMPERATE);
        put("dawnduskterminal", "mushroom_fields", TEMPERATE);
        // 天门按群系直接选取科幻风格，并保留在高空。
        put("dawnduskterminal", "floatrees", FLOATREES);
        put("dawnduskterminal", "flower_forest", MAJOR_PENTATONIC);
        put("minecraft", "flower_forest", MAJOR_PENTATONIC);
        // 晨昏线自有群系，气候值极端，按气候落档并写明
        put("dawnduskterminal", "white_land", DESERT);
        put("dawnduskterminal", "blue_desert", FRIGID);
        // 极带群系按命名前缀落档：polar_dawn_ 一律沙漠风格，polar_dusk_ 一律极寒风格。
        // 两头各有三十来张占位，逐条列举会在改名时失配，前缀不会。
        // 洞穴群系
        put("minecraft", "lush_caves", UNDERGROUND);
        put("minecraft", "dripstone_caves", UNDERGROUND);
        put("minecraft", "deep_dark", UNDERGROUND);
        put("dawnduskterminal", "lush_caves", UNDERGROUND);
        put("dawnduskterminal", "dripstone_caves", UNDERGROUND);
        put("dawnduskterminal", "deep_dark", UNDERGROUND);
        put("twilightforest", "underground", UNDERGROUND);
        put("twilightforest", "highlands_underground", UNDERGROUND);
        // 山峰群系
        put("minecraft", "stony_peaks", MOUNTAINS);
        put("minecraft", "frozen_peaks", MOUNTAINS);
        put("minecraft", "jagged_peaks", MOUNTAINS);
        put("minecraft", "snowy_slopes", MOUNTAINS);
        put("dawnduskterminal", "stony_peaks", MOUNTAINS);
        put("dawnduskterminal", "frozen_peaks", MOUNTAINS);
        put("dawnduskterminal", "jagged_peaks", MOUNTAINS);
        put("dawnduskterminal", "snowy_slopes", MOUNTAINS);
        // 下界与末地：没有气候可言，统一按地下档
        put("minecraft", "nether_wastes", UNDERGROUND);
        put("minecraft", "soul_sand_valley", UNDERGROUND);
        put("minecraft", "crimson_forest", UNDERGROUND);
        put("minecraft", "warped_forest", UNDERGROUND);
        put("minecraft", "basalt_deltas", UNDERGROUND);
        put("minecraft", "the_end", UNDERGROUND);
        put("minecraft", "small_end_islands", UNDERGROUND);
        put("minecraft", "end_midlands", UNDERGROUND);
        put("minecraft", "end_highlands", UNDERGROUND);
        put("minecraft", "end_barrens", UNDERGROUND);
        put("minecraft", "the_void", UNDERGROUND);
    }

    private StyleTable() {}

    private static void put(String namespace, String path, StyleProfile profile) {
        BY_BIOME.put(ResourceLocation.fromNamespaceAndPath(namespace, path), profile);
    }

    public static List<StyleProfile> all() {
        return ALL;
    }

    public static StyleProfile defaultProfile() {
        return TEMPERATE;
    }

    @Nullable
    public static StyleProfile byName(String name) {
        return BY_NAME.get(name);
    }

    public static Map<ResourceLocation, StyleProfile> listed() {
        return Map.copyOf(BY_BIOME);
    }

    /** 供测试与调试使用：不依赖世界，直接给出判定结果。 */
    public static StyleProfile classify(
            @Nullable ResourceLocation biome, float temperature, float downfall, int surfaceY, int y) {
        StyleProfile base = biome == null ? null : BY_BIOME.get(biome);
        if (base == null && biome != null && "dawnduskterminal".equals(biome.getNamespace())) {
            String path = biome.getPath();
            if (path.startsWith("polar_dawn_")) {
                base = DESERT;
            } else if (path.startsWith("polar_dusk_")) {
                base = FRIGID;
            }
        }
        if (base == null) {
            base = byClimate(temperature, downfall);
        }
        if (base != UNDERGROUND && base != MOUNTAINS && base != FLOATREES) {
            if (surfaceY - y > DEPTH_LIMIT) {
                return UNDERGROUND;
            }
            if (base != MAJOR_PENTATONIC && surfaceY >= PEAK_HEIGHT) {
                return MOUNTAINS;
            }
        }
        return base;
    }

    public static StyleProfile resolve(ServerLevel level, BlockPos pos) {
        Holder<Biome> holder = level.getBiome(pos);
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ());
        if (level.dimension().equals(DimensionRegistry.CHRONO)) {
            return resolveChrono(
                    holder, surface, pos, level.getChunkSource().randomState().sampler(), level.getSeed());
        }
        return classify(holder, surface, pos.getY());
    }

    private static StyleProfile classify(Holder<Biome> holder, int surface, int y) {
        ResourceLocation id = holder.unwrapKey().map(key -> key.location()).orElse(null);
        Biome.ClimateSettings climate = holder.value().getModifiedClimateSettings();
        return classify(id, climate.temperature(), climate.downfall(), surface, y);
    }

    public static StyleProfile resolveChrono(
            Holder<Biome> holder, int surface, BlockPos pos, Climate.Sampler sampler, long seed) {
        StyleProfile base = classify(holder, surface, pos.getY());
        if (base != TEMPERATE || !holder.is(BiomeTags.IS_FOREST)) {
            return base;
        }
        int x = QuartPos.toBlock(QuartPos.fromBlock(pos.getX()));
        int z = QuartPos.toBlock(QuartPos.fromBlock(pos.getZ()));
        var context = new DensityFunction.SinglePointContext(x, QuartPos.toBlock(QuartPos.fromBlock(pos.getY())), z);
        double temperature = ChronoTemperature.shift(sampler.temperature().compute(context), x, z);
        return isMajorPentatonicClimate(
                        seed,
                        x,
                        z,
                        temperature,
                        sampler.humidity().compute(context),
                        sampler.erosion().compute(context))
                ? MAJOR_PENTATONIC
                : base;
    }

    /** 连续气候权重与固定种子的空间采样共同决定过渡带内的局部风格。 */
    public static boolean isMajorPentatonicClimate(
            long seed, int x, int z, double temperature, double humidity, double erosion) {
        double warm = fade(temperature, -0.10, 0.15) * (1.0 - fade(temperature, 0.35, 0.58));
        double moist = fade(humidity, -0.08, 0.23);
        double gentle = fade(erosion, -0.22, 0.27);
        double weight = warm * moist * gentle;
        if (weight <= 0.0 || weight >= 1.0) {
            return weight >= 1.0;
        }

        int cellX = Math.floorDiv(x, CLIMATE_CELL_SIZE);
        int cellZ = Math.floorDiv(z, CLIMATE_CELL_SIZE);
        double dx = fade(Math.floorMod(x, CLIMATE_CELL_SIZE), 0, CLIMATE_CELL_SIZE);
        double dz = fade(Math.floorMod(z, CLIMATE_CELL_SIZE), 0, CLIMATE_CELL_SIZE);
        double threshold = Mth.lerp(
                dz,
                Mth.lerp(dx, siteThreshold(seed, cellX, cellZ), siteThreshold(seed, cellX + 1, cellZ)),
                Mth.lerp(dx, siteThreshold(seed, cellX, cellZ + 1), siteThreshold(seed, cellX + 1, cellZ + 1)));
        return weight > threshold;
    }

    private static double fade(double value, double min, double max) {
        double t = Mth.clamp((value - min) / (max - min), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    private static double siteThreshold(long seed, int x, int z) {
        long coordinate = ((long) x << 32) | Integer.toUnsignedLong(z);
        return (RandomSupport.mixStafford13(seed ^ coordinate) >>> 11) * 0x1.0p-53;
    }

    static StyleProfile byClimate(float temperature, float downfall) {
        if (temperature <= 0.25F) {
            return FRIGID;
        }
        if (temperature >= 0.8F && downfall <= 0.3F) {
            return DESERT;
        }
        if (temperature >= 0.9F && downfall >= 0.8F) {
            return JUNGLE;
        }
        if (downfall >= 0.85F) {
            return SWAMP;
        }
        return TEMPERATE;
    }
}
