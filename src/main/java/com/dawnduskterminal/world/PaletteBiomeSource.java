package com.dawnduskterminal.world;

import com.dawnduskterminal.DawnDuskTerminal;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** 以原版气候表为主，并在极温区按原版气候点配置模组群系。 */
public final class PaletteBiomeSource extends BiomeSource {
    private static final float FLOATREES_DEPTH = -1.6F;
    private static final long VANILLA_TEMPERATURE_EDGE = Climate.quantizeCoord(1.0F);
    private static final long DESERT_MIN = Climate.quantizeCoord(0.70F);
    private static final long WARM_MIDPOINT = Climate.quantizeCoord(0.375F);
    private static final Climate.Parameter HOT = Climate.Parameter.span(1.0F, ChronoTemperature.CLIMATE_LIMIT);
    private static final Climate.Parameter COLD = Climate.Parameter.span(-ChronoTemperature.CLIMATE_LIMIT, -1.0F);
    /** 极温表继续继承的原版路径：水面、河流、洞穴、蘑菇岛。海岸带另由 stony_shore / snowy_beach 换成极带海滩 */
    private static final java.util.Set<String> POLAR_KEPT_PATHS = java.util.Set.of(
            "warm_ocean",
            "frozen_ocean",
            "deep_frozen_ocean",
            "river",
            "frozen_river",
            "mushroom_fields",
            "dripstone_caves",
            "lush_caves",
            "deep_dark");

    public static final MapCodec<PaletteBiomeSource> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
                    MultiNoiseBiomeSourceParameterList.CODEC.fieldOf("preset").forGetter(PaletteBiomeSource::preset),
                    RegistryCodecs.homogeneousList(Registries.BIOME)
                            .fieldOf("palette")
                            .forGetter(PaletteBiomeSource::palette))
            .apply(inst, PaletteBiomeSource::new));

    private final Holder<MultiNoiseBiomeSourceParameterList> preset;
    private final HolderSet<Biome> palette;
    private volatile Map<ResourceLocation, Holder<Biome>> replacements;
    private volatile Map<Holder<Biome>, Holder<Biome>> holderReplacements;
    public static final ResourceKey<Biome> WILD_VOID =
            ResourceKey.create(Registries.BIOME, DawnDuskTerminal.id("wild_void"));
    private volatile WildVoidDensity voidShape;
    private Holder<Biome> wildVoid;

    public void bindWildVoid(ChronoTerrain terrain) {
        this.wildVoid = copyOf("wild_void");
        this.voidShape = terrain.wildVoidShape();
    }

    private volatile PolarTables polarTables;
    private volatile Holder<Biome> floatrees;

    private record PolarTables(Climate.ParameterList<Holder<Biome>> hot, Climate.ParameterList<Holder<Biome>> cold) {}

    /**
     * 每线程一份的晨昏线温度缓存
     *
     * <p>{@code LevelChunkSection#fillBiomesFromNoise} 的循环是 x 外层 y 中层 z 内层，同一个
     * {@code (x, z)} 在一节里被问四次、跨二十四节被问九十六次。晨昏线维度的温度只由 x/z 决定，
     * 因此按列缓存法向距离与二维噪声合成的温度，一个区块的十六个水平采样位置各占一个槽位。
     *
     * <p>缓存按采样器身份分代：换区块时采样器跟着换，整张表清空。这样既不会把上一个区块的值带过来，
     * 也不会长期持有 {@code NoiseChunk} 的函数图（采样器用弱引用比较）
     */
    private static final ThreadLocal<ShiftedTemperatureCache> SHIFTED_TEMPERATURES =
            ThreadLocal.withInitial(ShiftedTemperatureCache::new);

    public PaletteBiomeSource(Holder<MultiNoiseBiomeSourceParameterList> preset, HolderSet<Biome> palette) {
        this.preset = preset;
        this.palette = palette;
    }

    private Holder<Biome> floatrees() {
        Holder<Biome> holder = this.floatrees;
        if (holder == null) {
            this.floatrees = holder = copyOf("floatrees");
        }
        return holder;
    }

    /** 从调色板标签里按下标路径找同名副本，找不到返回 null */
    private Holder<Biome> copyOf(String path) {
        ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME, DawnDuskTerminal.id(path));
        for (Holder<Biome> candidate : this.palette) {
            if (candidate.is(key)) {
                return candidate;
            }
        }
        return null;
    }

    private Map<ResourceLocation, Holder<Biome>> replacements() {
        Map<ResourceLocation, Holder<Biome>> map = this.replacements;
        if (map == null) {
            Map<ResourceLocation, Holder<Biome>> built = new HashMap<>();
            for (Holder<Biome> holder : this.palette) {
                holder.unwrapKey()
                        .ifPresent(key -> built.put(
                                ResourceLocation.withDefaultNamespace(
                                        key.location().getPath()),
                                holder));
            }
            if (built.isEmpty()) {
                DawnDuskTerminal.LOGGER.error(
                        "DawnDuskTerminal palette biome source resolved no biome copies ({} entries in the tag); "
                                + "the chrono dimension would generate with vanilla biomes",
                        this.palette.size());
            }
            this.replacements = map = Map.copyOf(built);
        }
        return map;
    }

    public Holder<MultiNoiseBiomeSourceParameterList> preset() {
        return this.preset;
    }

    /**
     * 原版群系持有者到调色板副本的直映射
     *
     * <p>{@link #getNoiseBiome} 每区块要查一千五百多次，原来每次都要 {@code unwrapKey()} 包一层
     * {@code Optional}、拼一个 {@code ResourceLocation} 再走哈希表。持有者在注册表里是稳定的，所以按
     * 身份建一张表，逐次查询只剩一次身份查找
     */
    private Map<Holder<Biome>, Holder<Biome>> holderReplacements() {
        Map<Holder<Biome>, Holder<Biome>> map = this.holderReplacements;
        if (map == null) {
            Map<ResourceLocation, Holder<Biome>> byPath = replacements();
            Map<Holder<Biome>, Holder<Biome>> built = new IdentityHashMap<>();
            for (Pair<Climate.ParameterPoint, Holder<Biome>> entry :
                    this.preset.value().parameters().values()) {
                Holder<Biome> base = entry.getSecond();
                ResourceKey<Biome> key = base.unwrapKey().orElse(null);
                if (key == null || !"minecraft".equals(key.location().getNamespace())) {
                    continue;
                }
                Holder<Biome> replacement = byPath.get(
                        ResourceLocation.withDefaultNamespace(key.location().getPath()));
                if (replacement != null) {
                    built.put(base, replacement);
                }
            }
            this.holderReplacements = map = Collections.unmodifiableMap(built);
        }
        return map;
    }

    private PolarTables polarTables() {
        PolarTables tables = this.polarTables;
        if (tables == null) {
            List<Pair<Climate.ParameterPoint, Holder<Biome>>> vanilla =
                    this.preset.value().parameters().values();
            Map<Climate.ParameterPoint, Holder<Biome>> hot = new LinkedHashMap<>();
            Map<Climate.ParameterPoint, Holder<Biome>> cold = new LinkedHashMap<>();

            // 极温表只继承水面、河流、洞穴、蘑菇岛与海岸带；内陆地表交给 PolarBandLayout 的 16 格。
            for (Pair<Climate.ParameterPoint, Holder<Biome>> entry : vanilla) {
                Climate.ParameterPoint point = entry.getFirst();
                Holder<Biome> biome = entry.getSecond();
                ResourceKey<Biome> key = biome.unwrapKey().orElse(null);
                if (key == null || !"minecraft".equals(key.location().getNamespace())) {
                    continue;
                }
                String path = key.location().getPath();
                if (point.temperature().max() == VANILLA_TEMPERATURE_EDGE) {
                    Holder<Biome> replacement = polarReplacement(path, true, biome);
                    if (replacement != null) {
                        hot.putIfAbsent(withTemperature(point, HOT), replacement);
                    }
                }
                if (point.temperature().min() == -VANILLA_TEMPERATURE_EDGE) {
                    Holder<Biome> replacement = polarReplacement(path, false, biome);
                    if (replacement != null) {
                        cold.putIfAbsent(withTemperature(point, COLD), replacement);
                    }
                }
            }
            addBandCells(hot, PolarBandLayout.DAWN, HOT);
            addBandCells(cold, PolarBandLayout.DUSK, COLD);
            this.polarTables = tables = new PolarTables(parameterList(hot), parameterList(cold));
        }
        return tables;
    }

    /** 极温表保留哪些原版路径；返回 null 表示这张格子不再进极温表 */
    private Holder<Biome> polarReplacement(String path, boolean hot, Holder<Biome> original) {
        if (POLAR_KEPT_PATHS.contains(path)) {
            return original;
        }
        if ("stony_shore".equals(path)) {
            return copyOf(hot ? "polar_dawn_coast_shore" : "polar_dusk_coast_shore");
        }
        if ("snowy_beach".equals(path)) {
            return copyOf("polar_dusk_coast_beach");
        }
        return null;
    }

    private void addBandCells(
            Map<Climate.ParameterPoint, Holder<Biome>> destination, int side, Climate.Parameter band) {
        for (Pair<Climate.ParameterPoint, String> entry : PolarBandLayout.all(side, band)) {
            Holder<Biome> holder = copyOf(entry.getSecond());
            if (holder != null) {
                destination.putIfAbsent(entry.getFirst(), holder);
            } else {
                DawnDuskTerminal.LOGGER.error("polar band cell {} has no palette copy", entry.getSecond());
            }
        }
    }

    private static Climate.ParameterPoint withTemperature(Climate.ParameterPoint point, Climate.Parameter temperature) {
        return new Climate.ParameterPoint(
                temperature,
                point.humidity(),
                point.continentalness(),
                point.erosion(),
                point.depth(),
                point.weirdness(),
                point.offset());
    }

    private static Climate.ParameterList<Holder<Biome>> parameterList(
            Map<Climate.ParameterPoint, Holder<Biome>> points) {
        List<Pair<Climate.ParameterPoint, Holder<Biome>>> values = new ArrayList<>(points.size());
        points.forEach((point, biome) -> values.add(Pair.of(point, biome)));
        return new Climate.ParameterList<>(values);
    }

    public HolderSet<Biome> palette() {
        return this.palette;
    }

    /**
     * 采样深度是否落到天门群系那一段
     *
     * <p>阈值 {@link #FLOATREES_DEPTH} 由 {@code floatrees} 单独占用，判在气候表匹配之前，因此它与原版
     * 选点结果无关，只由 y 与 offset 决定。公开出来是给游戏测试直接断言用的，见
     * {@code gametest/ChunkSpawnBiomeTests}
     */
    public static boolean isSkyBiomeDepth(double depth) {
        return Climate.unquantizeCoord(Climate.quantizeCoord((float) depth)) < FLOATREES_DEPTH;
    }

    /** 蘑菇岛等群系沿用同一注册键，以生成时的温度分界确定其所属极带。温带返回 -1。 */
    public static int polarBandAt(Climate.Sampler sampler, int quartX, int quartY, int quartZ) {
        var context = new DensityFunction.SinglePointContext(
                QuartPos.toBlock(quartX), QuartPos.toBlock(quartY), QuartPos.toBlock(quartZ));
        double temperature = SHIFTED_TEMPERATURES.get().shifted(sampler, quartX, quartZ, context);
        return polarBand(temperature, sampler.weirdness().compute(context));
    }

    private static int polarBand(double temperature, double weirdness) {
        long band = Climate.quantizeCoord((float) ChronoTemperature.bandTemperature(temperature, weirdness));
        if (band > VANILLA_TEMPERATURE_EDGE) return PolarBandLayout.DAWN;
        if (band < -VANILLA_TEMPERATURE_EDGE) return PolarBandLayout.DUSK;
        return -1;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.concat(
                this.preset.value().parameters().values().stream().map(Pair::getSecond), this.palette.stream());
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        DensityFunction.SinglePointContext context = new DensityFunction.SinglePointContext(
                QuartPos.toBlock(quartX), QuartPos.toBlock(quartY), QuartPos.toBlock(quartZ));
        WildVoidDensity shape = this.voidShape;
        if (shape != null && this.wildVoid != null && shape.inBiomeBand(context)) {
            return this.wildVoid;
        }
        float depth = (float) sampler.depth().compute(context);
        Holder<Biome> floatreesHolder = floatrees();
        if (floatreesHolder != null && isSkyBiomeDepth(depth)) {
            return floatreesHolder;
        }
        double temperature = SHIFTED_TEMPERATURES.get().shifted(sampler, quartX, quartZ, context);
        double weirdness = sampler.weirdness().compute(context);
        int band = polarBand(temperature, weirdness);
        // 极温表中各格的温度区间相同。普通表只接收原来温区内的值，避免飞地改变相邻群系的选格。
        float tableTemperature = switch (band) {
            case PolarBandLayout.DAWN -> 1.0F;
            case PolarBandLayout.DUSK -> -1.0F;
            default -> (float) Math.clamp(temperature, -1.0D, 1.0D);
        };
        Climate.TargetPoint target = Climate.target(
                tableTemperature,
                (float) sampler.humidity().compute(context),
                (float) sampler.continentalness().compute(context),
                (float) sampler.erosion().compute(context),
                depth,
                (float) weirdness);
        Climate.ParameterList<Holder<Biome>> parameters = switch (band) {
            case PolarBandLayout.DAWN -> polarTables().hot();
            case PolarBandLayout.DUSK -> polarTables().cold();
            default -> this.preset.value().parameters();
        };
        Holder<Biome> base = parameters.findValue(target);
        // 仅将普通沙漠让出的区间交给相邻暖档 [0.20, 0.55]，保留同温区的恶地、海洋等原有选点。
        if (target.temperature() < DESERT_MIN && base.is(Biomes.DESERT)) {
            base = parameters.findValue(new Climate.TargetPoint(
                    WARM_MIDPOINT,
                    target.humidity(),
                    target.continentalness(),
                    target.erosion(),
                    target.depth(),
                    target.weirdness()));
        }
        Holder<Biome> replacement = holderReplacements().get(base);
        return replacement != null ? replacement : base;
    }

    /**
     * {@code (x, z)} 到已偏移温度的直映射缓存，共十六个槽位。
     *
     * <p>水平坐标的低两位各索引一个维度。采样器或晨昏线变化时，整个缓存失效。
     */
    private static final class ShiftedTemperatureCache {
        private static final int SLOTS = 16;

        private final boolean[] valid = new boolean[SLOTS];
        private final int[] xs = new int[SLOTS];
        private final int[] zs = new int[SLOTS];
        private final double[] values = new double[SLOTS];
        private WeakReference<Climate.Sampler> sampler;
        private ChronoLine line;

        double shifted(Climate.Sampler current, int quartX, int quartZ, DensityFunction.SinglePointContext context) {
            ChronoLine currentLine = ChronoLineState.serverLine();
            // key = 采样器弱引用 + 当前 ChronoLine，任一变化整表作废；serverLine 尚未设置时每次返回新
            // record，于是 serverStartedEvent 之前每次取样都会清空一次（见 ChronoLineState#serverLine）
            if (this.sampler == null || this.sampler.get() != current || this.line != currentLine) {
                this.sampler = new WeakReference<>(current);
                this.line = currentLine;
                Arrays.fill(this.valid, false);
            }
            int slot = (quartX & 3) * 4 + (quartZ & 3);
            if (this.valid[slot] && this.xs[slot] == quartX && this.zs[slot] == quartZ) {
                return this.values[slot];
            }
            double noise = current.temperature().compute(context);
            double shifted = ChronoTemperature.shift(noise, context.blockX(), context.blockZ());
            this.valid[slot] = true;
            this.xs[slot] = quartX;
            this.zs[slot] = quartZ;
            this.values[slot] = shifted;
            return shifted;
        }
    }
}
