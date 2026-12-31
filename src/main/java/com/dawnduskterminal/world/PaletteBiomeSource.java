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
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.ArrayList;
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
    // 搜索会改写当前候选和剪枝上界，并行采样时各线程须独立维护搜索状态。
    private final ThreadLocal<BiomeSearch> searches = ThreadLocal.withInitial(BiomeSearch::new);
    private volatile Map<ResourceLocation, Holder<Biome>> replacements;
    // 将按标识建立的映射转换为按引用身份查询的表，采样时可直接使用气候树返回的群系引用。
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
        double temperature =
                ChronoTemperature.shift(sampler.temperature().compute(context), context.blockX(), context.blockZ());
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
        double temperature =
                ChronoTemperature.shift(sampler.temperature().compute(context), context.blockX(), context.blockZ());
        double weirdness = sampler.weirdness().compute(context);
        int band = polarBand(temperature, weirdness);
        // 极温表中各格的温度区间相同。普通表只接收原来温区内的值，避免飞地改变相邻群系的选格。
        float tableTemperature = switch (band) {
            case PolarBandLayout.DAWN -> 1.0F;
            case PolarBandLayout.DUSK -> -1.0F;
            default -> ChronoTemperature.ordinaryTemperature(temperature);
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
        Holder<Biome> base = searches.get().find(parameters, target);
        Holder<Biome> replacement = holderReplacements().get(base);
        return replacement != null ? replacement : base;
    }

    /** 按原版气候树的固定顺序选取首个最近项。上次命中只提供剪枝上界，不参与并列判定。 */
    private static final class BiomeSearch {
        // 优先按深度、怪异度和大陆度排除子树，不改变七个轴的距离平方和。
        private static final int[] AXES = {4, 5, 2, 3, 0, 1, 6};
        // 气候表端点的绝对值不超过 20 000，七项距离平方和与上界加一均可用 long 表示。
        private static final long SAFE_COORD = 1_000_000_000L;

        private Climate.Parameter[] rootBounds;
        private Climate.Parameter[] lastBounds;
        private long limit;
        private boolean safeSum;
        private Holder<Biome> bestBiome;

        private Holder<Biome> find(Climate.ParameterList<Holder<Biome>> parameters, Climate.TargetPoint target) {
            Climate.RTree.Node<Holder<Biome>> root = parameters.index.root;
            if (root instanceof Climate.RTree.Leaf<Holder<Biome>> leaf) {
                return leaf.value;
            }
            long[] values = target.toParameterArray();
            // 自定义密度可能令平方和溢出。此时只按原版完整距离剪枝，不使用部分和或历史上界。
            safeSum = true;
            for (long value : values) {
                if (value < -SAFE_COORD || value > SAFE_COORD) {
                    safeSum = false;
                    break;
                }
            }
            limit = Long.MAX_VALUE;
            if (safeSum && rootBounds == root.parameterSpace) {
                // 上界不含端点。首次命中前，必须允许与上次叶节点等距的候选进入搜索。
                limit = distance(lastBounds, values) + 1;
            }
            rootBounds = root.parameterSpace;
            visit((Climate.RTree.SubTree<Holder<Biome>>) root, values);
            // 工作线程只保留参数范围，不持有群系注册表或整棵树。
            Holder<Biome> result = bestBiome;
            bestBiome = null;
            return result;
        }

        private long distance(Climate.Parameter[] bounds, long[] values) {
            long sum = 0;
            for (int axis : AXES) {
                long delta = bounds[axis].distance(values[axis]);
                sum += delta * delta;
                if (sum >= limit && safeSum) {
                    break;
                }
            }
            return sum;
        }

        private void visit(Climate.RTree.SubTree<Holder<Biome>> tree, long[] values) {
            for (Climate.RTree.Node<Holder<Biome>> child : tree.children) {
                long distance = distance(child.parameterSpace, values);
                if (distance >= limit) {
                    continue;
                }
                if (child instanceof Climate.RTree.Leaf<Holder<Biome>> leaf) {
                    limit = distance;
                    bestBiome = leaf.value;
                    lastBounds = leaf.parameterSpace;
                } else {
                    visit((Climate.RTree.SubTree<Holder<Biome>>) child, values);
                }
                if (limit == 0 && safeSum) {
                    return;
                }
            }
        }
    }
}
