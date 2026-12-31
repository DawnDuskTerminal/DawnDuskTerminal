package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.terrain.content.Lichen;
import com.dawnduskterminal.modules.terrain.content.RosyGround;
import com.dawnduskterminal.modules.terrain.content.TerrainStones;
import com.dawnduskterminal.world.ChronoFreezeFeature;
import com.dawnduskterminal.world.ChronoLine;
import com.dawnduskterminal.world.ChronoLineState;
import com.dawnduskterminal.world.ChronoTemperature;
import com.dawnduskterminal.world.ChronoTerrain;
import com.dawnduskterminal.world.ChronoVeinPalette;
import com.dawnduskterminal.world.PaletteBiomeSource;
import com.dawnduskterminal.world.PolarBandLayout;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.MultifaceGrowthConfiguration;
import net.minecraft.world.level.levelgen.material.MaterialRuleList;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFBlocks;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 晨昏线维度自己拥有地形与群系：噪声设置直接指向模组方块，群系是忠实副本且特征表也铺同样的方块。
 * 两者合起来让维度在生成时就铺好自己的调色板，不需要对成品区块再做一遍处理
 *
 * <p>注意：{@code GameTestServer} 的世界由 {@code WorldPresets.FLAT} 构建，只带原版维度，所以任何需要
 * 晨昏线 {@code ServerLevel} 的地方都得处理它在这里不存在的情况
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class WorldgenTests {
    static final String MOD_ID = "dawnduskterminal";
    private static final ResourceLocation CHRONO = ResourceLocation.fromNamespaceAndPath(MOD_ID, "chrono");
    private static final TagKey<Biome> HOLLOW_TREE_BIOMES =
            TagKey.create(Registries.BIOME, ResourceLocation.parse("twilightforest:valid_hollow_tree_biomes"));

    /** 移植后的主世界噪声路由需要的所有密度函数 */
    private static final String[] PORTED_DENSITY_FUNCTIONS = {
        "shift_x",
        "shift_z",
        "y",
        "overworld/base_3d_noise",
        "overworld/continents",
        "overworld/erosion",
        "overworld/depth",
        "overworld/factor",
        "overworld/jaggedness",
        "overworld/offset",
        "overworld/ridges",
        "overworld/ridges_folded",
        "overworld/sloped_cheese",
        "overworld/caves/entrances",
        "overworld/caves/noodle",
        "overworld/caves/pillars",
        "overworld/caves/spaghetti_2d",
        "overworld/caves/spaghetti_2d_thickness_modulator",
        "overworld/caves/spaghetti_roughness_function",
    };

    /** 那些密度函数读取的、与种子相关的噪声参数 */
    private static final String[] PORTED_NOISE_PARAMETERS = {
        "continentalness",
        "erosion",
        "ridge",
        "temperature",
        "vegetation",
        "jagged",
        "offset",
        "surface",
        "surface_swamp",
        "calcite",
        "gravel",
        "powder_snow",
        "ice",
        "packed_ice",
        "cave_cheese",
        "cave_layer",
        "cave_entrance",
        "spaghetti_2d",
        "spaghetti_roughness",
        "noodle",
        "pillar",
        "ore_vein_a",
        "ore_vein_b",
        "ore_veininess",
        "ore_gap",
        "aquifer_barrier",
        "aquifer_fluid_level_floodedness",
        "aquifer_fluid_level_spread",
        "aquifer_lava",
    };

    /** 自建群系，没有同名原版副本，只查模组侧注册 */
    private static final String[] OWN_BIOMES = {
        "floatrees", "white_land", "blue_desert", "polar_dawn_near_dry_low_valley", "polar_dusk_near_dry_low_valley"
    };

    /** 维度必须有副本的主世界群系抽样 */
    private static final String[] COPIED_BIOMES = {
        "plains",
        "desert",
        "sunflower_plains",
        "ocean",
        "deep_ocean",
        "frozen_ocean",
        "forest",
        "taiga",
        "jungle",
        "swamp",
        "mushroom_fields",
        "stony_peaks",
        "deep_dark",
        "lush_caves",
        "dripstone_caves",
    };

    static NoiseGeneratorSettings chronoSettings(GameTestHelper helper) {
        Registry<NoiseGeneratorSettings> registry =
                helper.getLevel().getServer().registryAccess().registryOrThrow(Registries.NOISE_SETTINGS);
        NoiseGeneratorSettings settings = registry.get(CHRONO);
        helper.assertTrue(settings != null, "noise settings " + CHRONO + " missing");
        return settings;
    }

    /** 收集一棵密度函数树读取到的噪声键 */
    private static Set<ResourceLocation> noiseKeys(DensityFunction function) {
        Set<ResourceLocation> keys = new LinkedHashSet<>();
        function.mapAll(new DensityFunction.Visitor() {
            @Override
            public DensityFunction apply(DensityFunction inner) {
                return inner;
            }

            @Override
            public DensityFunction.NoiseHolder visitNoise(DensityFunction.NoiseHolder holder) {
                holder.noiseData().unwrapKey().ifPresent(key -> keys.add(key.location()));
                return holder;
            }
        });
        return keys;
    }

    @GameTest(template = "ddt_empty")
    public static void chronoDimensionTypeIsRegistered(GameTestHelper helper) {
        var access = helper.getLevel().getServer().registryAccess();
        Registry<DimensionType> types = access.registryOrThrow(Registries.DIMENSION_TYPE);
        helper.assertTrue(types.containsKey(CHRONO), "chrono dimension type must be registered");
        helper.assertTrue(
                access.registryOrThrow(Registries.NOISE_SETTINGS).containsKey(CHRONO),
                "chrono noise settings must be registered");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void portedDensityFunctionsAreRegistered(GameTestHelper helper) {
        Registry<DensityFunction> registry =
                helper.getLevel().getServer().registryAccess().registryOrThrow(Registries.DENSITY_FUNCTION);
        for (String id : PORTED_DENSITY_FUNCTIONS) {
            helper.assertTrue(
                    registry.containsKey(ResourceLocation.fromNamespaceAndPath(MOD_ID, id)),
                    "ported density function missing: " + id);
        }
        // 移植是复制而不是替换：原版原件必须仍然完好
        helper.assertTrue(
                registry.containsKey(ResourceLocation.withDefaultNamespace("overworld/sloped_cheese")),
                "vanilla overworld/sloped_cheese must stay registered");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void portedNoiseParametersAreRegistered(GameTestHelper helper) {
        Registry<NormalNoise.NoiseParameters> registry =
                helper.getLevel().getServer().registryAccess().registryOrThrow(Registries.NOISE);
        for (String id : PORTED_NOISE_PARAMETERS) {
            helper.assertTrue(
                    registry.containsKey(ResourceLocation.fromNamespaceAndPath(MOD_ID, id)),
                    "ported noise parameter missing: " + id);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void temperatureUsesSeededDetailAndLinearOffset(GameTestHelper helper) {
        var access = helper.getLevel().getServer().registryAccess();
        var noises = access.lookupOrThrow(Registries.NOISE);
        var overworld = access.registryOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        var vanilla = RandomState.create(overworld, noises, 42L).sampler();
        helper.assertTrue(!(vanilla.temperature() instanceof ChronoTemperature), "主世界不得使用晨昏线的温度噪声。");
        ChronoLine previous = ChronoLineState.hasServerLine() ? ChronoLineState.serverLine() : null;
        ChronoLineState.setServerLine(new ChronoLine(0, 100, 0, 1));
        try {
            for (long seed : new long[] {42L, -5490279121000298261L}) {
                var state = RandomState.create(chronoSettings(helper), noises, seed);
                var expected = new SimplexNoise(new XoroshiroRandomSource(seed)
                        .forkPositional()
                        .fromHashOf(DawnDuskTerminal.id("temperature_detail")));
                for (int d : new int[] {-16000, -3500, -2000, 0, 2000, 3500, 16000}) {
                    int z = 100 + d;
                    double detail = expected.getValue(300 / 1280.0D, z / 1280.0D);
                    double raw =
                            state.sampler().temperature().compute(new DensityFunction.SinglePointContext(300, 64, z));
                    helper.assertTrue(
                            raw == detail
                                    && state.router()
                                                    .temperature()
                                                    .compute(new DensityFunction.SinglePointContext(300, 128, z))
                                            == detail,
                            "区块与结构使用的二维温度噪声应与世界种子对应。");
                    helper.assertTrue(
                            ChronoTemperature.shift(raw, 300, z) == d / 3500.0D + 0.15D * detail,
                            "全域温度应叠加一次细节噪声，且不得钳制远端温度。");
                }
            }
        } finally {
            restoreLine(previous);
        }
        helper.succeed();
    }

    /**
     * 把噪声参数搬进自己命名空间的全部意义。引擎把每个噪声场都建成
     * {@code NormalNoise.create(randomFactory.fromHashOf(key.location()), params)}，由世界种子决定，所以
     * {@code dawnduskterminal:*} 的键会得到一个与 {@code minecraft:*} 不同、且由种子派生的场，而原版原件
     * 保留自己的场
     */
    @GameTest(template = "ddt_empty")
    public static void terrainNoiseIsSeedDerived(GameTestHelper helper) {
        NoiseRouter router = chronoSettings(helper).noiseRouter();
        Set<ResourceLocation> keys = new LinkedHashSet<>();
        for (DensityFunction function : List.of(
                router.barrierNoise(),
                router.fluidLevelFloodednessNoise(),
                router.fluidLevelSpreadNoise(),
                router.lavaNoise(),
                router.temperature(),
                router.vegetation(),
                router.continents(),
                router.erosion(),
                router.depth(),
                router.ridges(),
                router.initialDensityWithoutJaggedness(),
                router.finalDensity(),
                router.veinToggle(),
                router.veinRidged(),
                router.veinGap())) {
            keys.addAll(noiseKeys(function));
        }
        helper.assertTrue(!keys.isEmpty(), "the chrono router must read at least one noise parameter");
        for (ResourceLocation key : keys) {
            helper.assertTrue(
                    MOD_ID.equals(key.getNamespace()),
                    "router noise " + key + " is still in the vanilla namespace, so its field would be "
                            + "identical to the Overworld's instead of seed-derived");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void paletteBiomeCopiesAreRegistered(GameTestHelper helper) {
        Registry<Biome> biomes = helper.getLevel().getServer().registryAccess().registryOrThrow(Registries.BIOME);
        for (String name : COPIED_BIOMES) {
            helper.assertTrue(
                    biomes.containsKey(ResourceLocation.fromNamespaceAndPath(MOD_ID, name)),
                    "chrono biome copy missing: " + name);
            helper.assertTrue(
                    biomes.containsKey(ResourceLocation.withDefaultNamespace(name)),
                    "the vanilla biome must stay untouched next to its copy: " + name);
        }
        for (String name : OWN_BIOMES) {
            helper.assertTrue(
                    biomes.containsKey(ResourceLocation.fromNamespaceAndPath(MOD_ID, name)),
                    "self-made chrono biome missing: " + name);
        }
        helper.succeed();
    }

    /**
     * 复制群系的意义：副本必须铺*我们的*特征，这样维度生成时的花岗岩 闪长岩 安山岩 凝灰岩 岩浆 雪
     * 才会以模组方块出现
     */
    @GameTest(template = "ddt_empty")
    public static void paletteBiomeCopiesCarryOurFeatures(GameTestHelper helper) {
        Registry<Biome> biomes = helper.getLevel().getServer().registryAccess().registryOrThrow(Registries.BIOME);
        Biome plains = biomes.get(ResourceLocation.fromNamespaceAndPath(MOD_ID, "plains"));
        helper.assertTrue(plains != null, MOD_ID + ":plains must be registered");
        Set<ResourceLocation> featureIds = new LinkedHashSet<>();
        for (HolderSet<PlacedFeature> step : plains.getGenerationSettings().features()) {
            for (Holder<PlacedFeature> holder : step) {
                holder.unwrapKey().ifPresent(key -> featureIds.add(key.location()));
            }
        }
        helper.assertTrue(!featureIds.isEmpty(), "the biome copy must keep its feature list");
        helper.assertTrue(
                featureIds.stream().anyMatch(id -> MOD_ID.equals(id.getNamespace())),
                "the biome copy must place our own features, found " + featureIds);
        helper.succeed();
    }

    /**
     * 天衣只挂天门群系（{@code floatrees}），不挂其它调色板群系。
     *
     * <p>天门群系由气候深度低于 −1.6 选中，本身就只出现在高空，所以放置特征里不再写高度带。
     * 群系名单写错或漏写时不会报错，只是这一维度不再生成天衣，所以两头都钉：天门有、平原有
     */
    @GameTest(template = "ddt_empty")
    public static void skyLichenJoinsOnlyTheSkygateBiome(GameTestHelper helper) {
        var registries = helper.getLevel().getServer().registryAccess();
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MOD_ID, "sky_lichen");
        PlacedFeature placed =
                registries.registryOrThrow(Registries.PLACED_FEATURE).get(id);
        helper.assertTrue(placed != null, id + " must be a placed feature");
        helper.assertTrue(
                placed.feature().value().config() instanceof MultifaceGrowthConfiguration growth
                        && growth.placeBlock == Lichen.SKY_LICHEN.get(),
                "the sky lichen feature must place the sky lichen block");
        helper.assertTrue(featureIds(helper, "floatrees").contains(id), "the skygate biome must request " + id);
        helper.assertFalse(featureIds(helper, "plains").contains(id), "only the skygate biome may request " + id);
        helper.succeed();
    }

    /**
     * 天衣只肯长在石头与土的表面上，不许长在霞草的顶面
     *
     * <p>多面附着类特征读的是配置里的 {@code can_be_placed_on} 标签，标签里放谁，它就能长在谁的任何一面上。
     * 霞草是完整方块，把它的顶面也算进支撑面，结果就是草地上盖了一层地衣；这份标签因此只留苍穹石与霞土，
     * 霞草一格都不留。这条用例把三件事同时钉住：两种石头土要在、霞草不能在
     */
    @GameTest(template = "ddt_empty")
    public static void skyLichenOnlyGrowsOnRockOrSoil(GameTestHelper helper) {
        TagKey<Block> supports =
                TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(MOD_ID, "sky_lichen_supports"));
        helper.assertTrue(
                TerrainStones.CANOPY_STONE.get().defaultBlockState().is(supports),
                "sky lichen must be placeable on canopy stone");
        helper.assertTrue(
                RosyGround.ROSY_DIRT.get().defaultBlockState().is(supports),
                "sky lichen must be placeable on rosy dirt");
        helper.assertFalse(
                RosyGround.ROSY_GRASS.get().defaultBlockState().is(supports),
                "sky lichen must not be placeable on rosy grass, otherwise it covers the grass top");
        helper.succeed();
    }

    private static Set<ResourceLocation> featureIds(GameTestHelper helper, String biomePath) {
        Biome biome = helper.getLevel()
                .getServer()
                .registryAccess()
                .registryOrThrow(Registries.BIOME)
                .get(ResourceLocation.fromNamespaceAndPath(MOD_ID, biomePath));
        if (biome == null) {
            throw new IllegalStateException(MOD_ID + ":" + biomePath + " must be registered");
        }
        Set<ResourceLocation> ids = new LinkedHashSet<>();
        int vegetal = GenerationStep.Decoration.VEGETAL_DECORATION.ordinal();
        List<HolderSet<PlacedFeature>> steps = biome.getGenerationSettings().features();
        if (steps.size() > vegetal) {
            for (Holder<PlacedFeature> holder : steps.get(vegetal)) {
                holder.unwrapKey().ifPresent(key -> ids.add(key.location()));
            }
        }
        return ids;
    }

    /**
     * 高大暮色橡树（Robust Twilight Oak）是暮色森林的结构 {@code twilightforest:hollow_tree}，不是 placed_feature，
     * 它的群系选择器是 {@code #twilightforest:valid_hollow_tree_biomes}。那份标签原本只列暮色森林自己的群系，
     * 本模组的数据包把副本追加进去。标签一旦丢失，巨树只是不再出现，不会有任何报错
     */
    @GameTest(template = "ddt_empty")
    public static void hollowTreesAcceptTheChronoBiomes(GameTestHelper helper) {
        Registry<Biome> biomes = helper.getLevel().getServer().registryAccess().registryOrThrow(Registries.BIOME);
        HolderSet.Named<Biome> valid = biomes.getTag(HOLLOW_TREE_BIOMES).orElse(null);
        helper.assertTrue(valid != null, HOLLOW_TREE_BIOMES.location() + " must resolve");
        for (String name : new String[] {
            "forest",
            "birch_forest",
            "old_growth_birch_forest",
            "flower_forest",
            "dark_forest",
            "mushroom_fields",
            "savanna"
        }) {
            ResourceKey<Biome> key =
                    ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(MOD_ID, name));
            Holder<Biome> biome = biomes.getHolder(key).orElse(null);
            helper.assertTrue(biome != null, "chrono biome copy missing: " + name);
            helper.assertTrue(
                    valid.contains(biome), MOD_ID + ":" + name + " must be in " + HOLLOW_TREE_BIOMES.location());
        }
        helper.succeed();
    }

    /**
     * 大型暮色橡树的地面门槛是 placed_feature 里的 {@code would_survive}，判定的是暮色橡树树苗；
     * 那个树苗注册成原版 {@code SaplingBlock}，{@code canSurvive} 只认 {@code #minecraft:dirt}。霞土霞草
     * 一旦掉出这个标签，树会静默消失，所以这里直接问方块本身
     */
    @GameTest(template = "ddt_empty")
    public static void twilightOakSaplingSurvivesOnRosyGround(GameTestHelper helper) {
        for (Block ground : new Block[] {RosyGround.ROSY_GRASS.get(), RosyGround.ROSY_DIRT.get()}) {
            helper.assertTrue(
                    ground.defaultBlockState().is(BlockTags.DIRT),
                    ground.getName().getString() + " must stay in the #minecraft:dirt tag the sapling checks");
        }
        Block sapling = TFBlocks.TWILIGHT_OAK_SAPLING.get();
        helper.assertTrue(
                sapling != Blocks.AIR,
                "twilightforest:twilight_oak_sapling must be registered, Twilight Forest is a required dependency");
        BlockPos groundPos = new BlockPos(1, 1, 1);
        helper.setBlock(groundPos, RosyGround.ROSY_GRASS.get());
        helper.assertTrue(
                sapling.defaultBlockState()
                        .canSurvive(
                                helper.getLevel(), helper.absolutePos(groundPos).above()),
                "the sapling must accept rosy grass as ground, otherwise no twilight oak can be placed on the chrono surface");
        helper.succeed();
    }

    /** 群系副本是照原版手抄的特征表，抄漏一条不会有任何报错，只是那种树不再出现 */
    @GameTest(template = "ddt_empty")
    public static void paletteBiomeCopiesRequestTwilightOaks(GameTestHelper helper) {
        Registry<Biome> biomes = helper.getLevel().getServer().registryAccess().registryOrThrow(Registries.BIOME);
        ResourceLocation largeOak = ResourceLocation.parse("twilightforest:tree/large_twilight_oak_tree");
        for (String name : new String[] {"forest", "birch_forest", "old_growth_birch_forest", "savanna"}) {
            Biome biome = biomes.get(ResourceLocation.fromNamespaceAndPath(MOD_ID, name));
            helper.assertTrue(biome != null, "chrono biome copy missing: " + name);
            Set<ResourceLocation> featureIds = new LinkedHashSet<>();
            for (HolderSet<PlacedFeature> step : biome.getGenerationSettings().features()) {
                for (Holder<PlacedFeature> holder : step) {
                    holder.unwrapKey().ifPresent(key -> featureIds.add(key.location()));
                }
            }
            helper.assertTrue(featureIds.contains(largeOak), MOD_ID + ":" + name + " must keep requesting " + largeOak);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void paletteBiomeSourceIsRegistered(GameTestHelper helper) {
        Registry<MapCodec<? extends BiomeSource>> registry =
                helper.getLevel().getServer().registryAccess().registryOrThrow(Registries.BIOME_SOURCE);
        helper.assertTrue(
                registry.containsKey(ResourceLocation.fromNamespaceAndPath(MOD_ID, "palette")),
                "the chrono biome source type must be registered");
        helper.succeed();
    }

    /** 游戏测试服使用平坦预设，因此从资源管理器解码晨昏线维度的实际群系源。 */
    static PaletteBiomeSource readChronoBiomeSource(GameTestHelper helper) {
        var access = helper.getLevel().getServer().registryAccess();
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MOD_ID, "dimension/chrono.json");
        JsonObject dimension;
        try (BufferedReader reader = helper.getLevel()
                .getServer()
                .getResourceManager()
                .getResource(id)
                .orElseThrow()
                .openAsReader()) {
            dimension = JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new AssertionError("cannot read " + id, e);
        }
        BiomeSource source = BiomeSource.CODEC
                .parse(
                        RegistryOps.create(JsonOps.INSTANCE, access),
                        dimension.getAsJsonObject("generator").getAsJsonObject("biome_source"))
                .getOrThrow();
        helper.assertTrue(
                source instanceof PaletteBiomeSource, "chrono must use the palette biome source, got " + source);
        return (PaletteBiomeSource) source;
    }

    @GameTest(template = "ddt_empty")
    public static void chronoDimensionDeclaresThePaletteSource(GameTestHelper helper) {
        PaletteBiomeSource chrono = readChronoBiomeSource(helper);
        helper.assertTrue(
                chrono.preset()
                        .is(ResourceKey.create(
                                Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST,
                                ResourceLocation.withDefaultNamespace("overworld"))),
                "the palette source must read the vanilla overworld parameter list");
        List<ResourceKey<Biome>> possible = chrono.possibleBiomes().stream()
                .map(holder -> holder.unwrapKey().orElseThrow())
                .toList();
        for (String path : new String[] {
            "polar_dawn_near_dry_low_valley", "polar_dusk_near_dry_low_valley", "blue_desert", "white_land", "desert"
        }) {
            ResourceKey<Biome> key =
                    ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(MOD_ID, path));
            helper.assertTrue(
                    possible.contains(key), "the palette biome must be reported as possible, missing " + path);
        }
        var settings = helper.getLevel().getServer().registryAccess().registryOrThrow(Registries.NOISE_SETTINGS);
        new NoiseBasedChunkGenerator(
                        chrono, settings.getHolderOrThrow(ResourceKey.create(Registries.NOISE_SETTINGS, CHRONO)))
                .validate();
        helper.succeed();
    }

    /** 保留下来，让移植后的特征排序仍然被跑到，尽管别处都不需要它 */
    @GameTest(template = "ddt_empty")
    public static void configuredFeaturesAreRegistered(GameTestHelper helper) {
        Registry<ConfiguredFeature<?, ?>> registry =
                helper.getLevel().getServer().registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        helper.assertTrue(
                registry.containsKey(ResourceLocation.fromNamespaceAndPath(MOD_ID, "ore_granite")),
                "the palette copy of the granite ore feature must be registered");
        helper.assertTrue(
                registry.containsKey(ResourceLocation.withDefaultNamespace("ore_granite")),
                "the vanilla granite ore feature must stay registered for the overworld");
        helper.succeed();
    }

    /** 原版大矿脉在 {@code OreVeinifier} 里写死填充物；这里验的是替换结果 */
    @GameTest(template = "ddt_empty")
    public static void veinFillersUseThePalette(GameTestHelper helper) {
        helper.assertTrue(
                ChronoVeinPalette.remap(Blocks.GRANITE.defaultBlockState()).is(TerrainStones.OCHRE.get()),
                "the copper vein filler (granite) must become ochre");
        helper.assertTrue(
                ChronoVeinPalette.remap(Blocks.TUFF.defaultBlockState()).is(TerrainStones.TWILIGHT_STONE.get()),
                "the iron vein filler (tuff) must become twilight_stone");
        helper.assertTrue(
                ChronoVeinPalette.remap(Blocks.STONE.defaultBlockState()).is(Blocks.STONE),
                "unrelated blocks must pass through untouched");
        // 区块方块规则用 null 表示「保留默认方块」，这是最常见的情况
        helper.assertTrue(
                ChronoVeinPalette.remap(null) == null,
                "a null block state must pass through: it means 'leave the default block here'");
        // 包装器必须把这个 null 透传，而不是对它 NPE，那正是当初让区块生成卡死的 bug
        helper.assertTrue(
                ChronoVeinPalette.wrap(context -> null).calculate(null) == null,
                "the wrapped rule must forward a null result untouched");
        helper.assertTrue(
                ChronoVeinPalette.wrap(context -> Blocks.GRANITE.defaultBlockState())
                        .calculate(null)
                        .is(TerrainStones.OCHRE.get()),
                "the wrapped rule must still remap a real vein filler");
        var ordered = new MaterialRuleList(
                List.of(context -> null, context -> Blocks.GRANITE.defaultBlockState(), context -> {
                    throw new AssertionError("the first non-null material must stop rule evaluation");
                }));
        helper.assertTrue(
                ChronoVeinPalette.wrap(ordered).calculate(null).is(TerrainStones.OCHRE.get()),
                "the rule list must preserve order and remap the first non-null result");
        helper.succeed();
    }

    /**
     * 证明群系替换真的发生了：构造维度声明的那同一个源，检查原版主世界预设能报出的每个群系是否都变成
     * 了我们的副本。这条失败就说明维度在用原版群系生成，因而也在用原版特征
     */
    @GameTest(template = "ddt_empty")
    public static void paletteBiomeSourceSubstitutesThePreset(GameTestHelper helper) {
        var access = helper.getLevel().getServer().registryAccess();
        Registry<Biome> biomes = access.registryOrThrow(Registries.BIOME);
        Registry<MultiNoiseBiomeSourceParameterList> presets =
                access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST);
        Holder<MultiNoiseBiomeSourceParameterList> overworld = presets.getHolderOrThrow(ResourceKey.create(
                Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST,
                ResourceLocation.withDefaultNamespace("overworld")));
        HolderSet<Biome> palette = biomes.getTag(TagKey.create(
                        Registries.BIOME, ResourceLocation.fromNamespaceAndPath(MOD_ID, "palette_biomes")))
                .orElseThrow();
        helper.assertTrue(
                palette.size() > 40, "the palette tag must resolve to the biome copies, got " + palette.size());

        BiomeSource delegate = MultiNoiseBiomeSource.createFromPreset(overworld);
        PaletteBiomeSource source = new PaletteBiomeSource(overworld, palette);
        ChronoLine previous = ChronoLineState.hasServerLine() ? ChronoLineState.serverLine() : null;
        ChronoLineState.setServerLine(ChronoLine.fallback());
        try {
            Set<ResourceLocation> leaked = new LinkedHashSet<>();
            int sampled = 0;
            // 沿晨昏线法向选取多个位置，覆盖不同的气候温度。
            for (double param : new double[] {-0.7D, -0.5D, -0.2D, 0.0D, 0.45D, 0.7D}) {
                int quartX = quartAtTemperature(param);
                for (double humidity : new double[] {-1.0D, 0.0D, 1.0D}) {
                    for (double continentalness : new double[] {-1.0D, -0.5D, 0.0D, 0.5D, 1.0D}) {
                        for (double erosion : new double[] {-1.0D, 0.0D, 1.0D}) {
                            for (double weirdness : new double[] {-1.0D, -0.5D, 0.0D, 0.5D, 1.0D}) {
                                Climate.Sampler sampler =
                                        constantSampler(0.0D, humidity, continentalness, erosion, weirdness);
                                Holder<Biome> got = source.getNoiseBiome(quartX, 16, 0, sampler);
                                sampled++;
                                ResourceLocation key = got.unwrapKey()
                                        .map(ResourceKey::location)
                                        .orElse(null);
                                if (key == null || !MOD_ID.equals(key.getNamespace())) {
                                    leaked.add(key);
                                }
                            }
                        }
                    }
                }
            }
            helper.assertTrue(
                    leaked.isEmpty(), "these biomes were not substituted out of " + sampled + " samples: " + leaked);

            // 法向距离为 2660 格和 2656 格时，映射温度分别约为 0.5513 和 0.5496，分处原版沙漠下限两侧。
            ResourceKey<Biome> vanillaDesert =
                    ResourceKey.create(Registries.BIOME, ResourceLocation.withDefaultNamespace("desert"));
            ResourceKey<Biome> desert =
                    ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(MOD_ID, "desert"));
            int hotQuartX = QuartPos.fromBlock(2660);
            int desertSamples = 0;
            for (double humidity : new double[] {-1.0D, -0.5D}) {
                for (double continentalness : new double[] {0.3D, 1.0D}) {
                    for (double erosion : new double[] {-1.0D, 0.0D, 1.0D}) {
                        for (double weirdness : new double[] {-1.0D, -0.5D, 0.5D, 1.0D}) {
                            Climate.Sampler sampler =
                                    constantSampler(0.875D, humidity, continentalness, erosion, weirdness);
                            if (!delegate.getNoiseBiome(0, 16, 0, sampler).is(vanillaDesert)) {
                                continue;
                            }
                            desertSamples++;
                            var climate = constantSampler(0.0D, humidity, continentalness, erosion, weirdness);
                            Holder<Biome> got = source.getNoiseBiome(hotQuartX, 16, 0, climate);
                            helper.assertTrue(
                                    got.is(desert),
                                    "vanilla desert must become the desert copy, got "
                                            + got.unwrapKey()
                                                    .map(ResourceKey::location)
                                                    .orElse(null));
                            var warm = constantSampler(0.375D, humidity, continentalness, erosion, weirdness);
                            var expected = delegate.getNoiseBiome(0, 16, 0, warm)
                                    .unwrapKey()
                                    .orElseThrow()
                                    .location()
                                    .getPath();
                            var cooler = source.getNoiseBiome(hotQuartX - 1, 16, 0, climate);
                            helper.assertTrue(
                                    !cooler.is(desert) && cooler.is(DawnDuskTerminal.id(expected)),
                                    "沙漠温区下限以外应选中暖档群系 " + expected + "，实际为 " + cooler.unwrapKey());
                        }
                    }
                }
            }
            helper.assertTrue(desertSamples > 0, "no sampler produced a vanilla desert to swap");
        } finally {
            if (previous != null) {
                ChronoLineState.setServerLine(previous);
            } else {
                ChronoLineState.resetServerLine();
            }
        }

        helper.succeed();
    }

    /**
     * 结构判定读 {@code RandomState.sampler()}，区块落盘读 {@code NoiseChunk.cachedClimateSampler}。
     * 两者的温度函数不同，但同一坐标上的温度相同，因此应选出相同的群系。
     */
    @GameTest(template = "ddt_empty")
    public static void biomeSelectionIgnoresTheSamplerIdentity(GameTestHelper helper) {
        var access = helper.getLevel().getServer().registryAccess();
        Registry<Biome> biomes = access.registryOrThrow(Registries.BIOME);
        Registry<MultiNoiseBiomeSourceParameterList> presets =
                access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST);
        Holder<MultiNoiseBiomeSourceParameterList> overworld = presets.getHolderOrThrow(ResourceKey.create(
                Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST,
                ResourceLocation.withDefaultNamespace("overworld")));
        HolderSet<Biome> palette = biomes.getTag(TagKey.create(
                        Registries.BIOME, ResourceLocation.fromNamespaceAndPath(MOD_ID, "palette_biomes")))
                .orElseThrow();
        PaletteBiomeSource source = new PaletteBiomeSource(overworld, palette);

        ChronoLine previous = ChronoLineState.hasServerLine() ? ChronoLineState.serverLine() : null;
        ChronoLineState.setServerLine(ChronoLine.fallback());
        try {
            int compared = 0;
            int temperatureChanged = 0;
            // 在气候坐标 605 处，细节噪声取 0.3 和 0.6 时，映射温度分处 0.55 两侧。
            for (int quartX : new int[] {-875, -500, -200, 0, 200, 500, 605, 875}) {
                for (int quartZ : new int[] {-200, 0, 200}) {
                    for (double humidity : new double[] {-1.0D, 0.0D, 1.0D}) {
                        for (double weirdness : new double[] {-1.0D, 0.0D, 1.0D}) {
                            // 前两次只更换采样器，第三次将温度从 0.3 调至 0.6。
                            ResourceKey<Biome> first = source.getNoiseBiome(
                                            quartX, 16, quartZ, constantSampler(0.3D, humidity, 0.0D, 0.0D, weirdness))
                                    .unwrapKey()
                                    .orElse(null);
                            ResourceKey<Biome> second = source.getNoiseBiome(
                                            quartX, 16, quartZ, constantSampler(0.3D, humidity, 0.0D, 0.0D, weirdness))
                                    .unwrapKey()
                                    .orElse(null);
                            ResourceKey<Biome> hot = source.getNoiseBiome(
                                            quartX, 16, quartZ, constantSampler(0.6D, humidity, 0.0D, 0.0D, weirdness))
                                    .unwrapKey()
                                    .orElse(null);
                            helper.assertTrue(
                                    first != null && first.equals(second),
                                    "sampler identity leaked into the biome choice at quart (" + quartX + ", " + quartZ
                                            + "): " + first + " vs " + second);
                            if (first != null && hot != null && !first.equals(hot)) {
                                temperatureChanged++;
                            }
                            compared++;
                        }
                    }
                }
            }
            helper.assertTrue(compared > 0, "the sampler-independence grid must not be empty");
            helper.assertTrue(temperatureChanged > 0, "temperature 0.3 and 0.6 chose the same biome everywhere");
        } finally {
            if (previous != null) {
                ChronoLineState.setServerLine(previous);
            } else {
                ChronoLineState.resetServerLine();
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void polarEdgesUseWeirdnessOnlyForTheBand(GameTestHelper helper) {
        PaletteBiomeSource source = readChronoBiomeSource(helper);
        ChronoLine previous = ChronoLineState.hasServerLine() ? ChronoLineState.serverLine() : null;
        ChronoLineState.setServerLine(ChronoLine.fallback());
        try {
            for (int sign : new int[] {-1, 1}) {
                int side = sign > 0 ? PolarBandLayout.DAWN : PolarBandLayout.DUSK;
                for (int direction : new int[] {-1, 1}) {
                    double weirdness = sign * direction * 0.5D;
                    var climate = constantSampler(0.0D, 0.2D, 0.2D, 0.2D, weirdness);
                    int cell = PolarBandLayout.cellOf(side, 0.2D, 0.2D, 0.2D, weirdness);
                    var polar = DawnDuskTerminal.id(PolarBandLayout.biomePath(side, cell));
                    for (double temperature : new double[] {0.95D, 1.05D}) {
                        int x = quartAtTemperature(sign * temperature);
                        boolean inside = direction > 0;
                        helper.assertTrue(
                                PaletteBiomeSource.polarBandAt(climate, x, 16, 0) == (inside ? side : -1),
                                "极带归属应随怪异度在原分界两侧变化。");
                        helper.assertTrue(
                                source.getNoiseBiome(x, 16, 0, climate).is(polar) == inside, "实际陆地群系应与极带归属一致。");
                    }
                }
            }
            // 映射温度略低于 0.55 时，即使怪异度达到上限，也不应将暖档推入沙漠温区。
            var climate = constantSampler(0.0D, -0.7D, 0.1D, 0.4D, 1.0D);
            var ordinary = source.getNoiseBiome(QuartPos.fromBlock(2656), 16, 0, climate);
            var expected = source.preset()
                    .value()
                    .parameters()
                    .findValue(Climate.target(0.5496F, -0.7F, 0.1F, 0.4F, 0.0F, 1.0F));
            helper.assertTrue(
                    ordinary.is(DawnDuskTerminal.id(
                            expected.unwrapKey().orElseThrow().location().getPath())),
                    "极带扰动不得改变普通温区的表内匹配。");
        } finally {
            restoreLine(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void biomeTemperatureVariesWithHeightInEitherSamplingOrder(GameTestHelper helper) {
        PaletteBiomeSource source = readChronoBiomeSource(helper);
        var zero = DensityFunctions.constant(0.0D);
        ChronoLine previous = ChronoLineState.hasServerLine() ? ChronoLineState.serverLine() : null;
        ChronoLineState.setServerLine(ChronoLine.fallback());
        try {
            // 经三次映射后，两个高度的温度约为 −0.57 和 −0.28，分处冻洋与冷水海洋的分界两侧。
            int quartX = quartAtTemperature(-0.65D);
            var sampler = new Climate.Sampler(
                    DensityFunctions.yClampedGradient(64, 128, -0.8D, 0.8D),
                    zero,
                    DensityFunctions.constant(-0.35D),
                    zero,
                    zero,
                    zero,
                    List.of());
            for (var heights : List.of(List.of(16, 32), List.of(32, 16))) {
                for (int quartY : heights) {
                    var expected = DawnDuskTerminal.id(quartY == 16 ? "frozen_ocean" : "cold_ocean");
                    var biome = source.getNoiseBiome(quartX, quartY, 0, sampler);
                    helper.assertTrue(
                            biome.is(expected),
                            "expected " + expected + " at quartY " + quartY + ", got " + biome.unwrapKey());
                }
            }
        } finally {
            restoreLine(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void coastalClimateTiesIgnorePreviousHit(GameTestHelper helper) {
        PaletteBiomeSource source = readChronoBiomeSource(helper);
        ChronoLine previous = ChronoLineState.hasServerLine() ? ChronoLineState.serverLine() : null;
        ChronoLineState.setServerLine(ChronoLine.fallback());
        try {
            // 三张表在未预热的原版索引上分别先命中冻洋、冻河与河流。
            assertStableCoastalTie(helper, source, -0.8D, "frozen_ocean", "frozen_river", "frozen_ocean");
            assertStableCoastalTie(helper, source, -1.5D, "frozen_ocean", "frozen_river", "frozen_river");
            assertStableCoastalTie(helper, source, 1.5D, "warm_ocean", "river", "river");
            // 此湿度可由数据包提供，量化后平方会溢出。选点应与未预热的原版索引一致。
            assertBiome(helper, source, -0.8D, 400_000.0D, -0.19D, -0.6D, 0.0D, "frozen_ocean");
        } finally {
            restoreLine(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void polarClimatePreservesRiversOceansAndLand(GameTestHelper helper) {
        PaletteBiomeSource source = readChronoBiomeSource(helper);
        ChronoLine previous = ChronoLineState.hasServerLine() ? ChronoLineState.serverLine() : null;
        ChronoLineState.setServerLine(ChronoLine.fallback());
        try {
            for (int temperature = -2; temperature <= 2; temperature++) {
                int quartX = quartAtTemperature(temperature);
                var sampler = constantSampler(0.0D, 0.0D, -1.15D, 0.0D, 0.0D);
                helper.assertTrue(
                        source.getNoiseBiome(quartX, 16, 0, sampler).is(DawnDuskTerminal.id("mushroom_fields")),
                        "mushroom islands must retain their shared biome throughout the temperature bands");
                int expected = switch (temperature) {
                    case -2 -> PolarBandLayout.DUSK;
                    case 2 -> PolarBandLayout.DAWN;
                    default -> -1;
                };
                helper.assertTrue(
                        PaletteBiomeSource.polarBandAt(sampler, quartX, 16, 0) == expected,
                        "the mushroom island must belong to the correct band at temperature " + temperature);
            }
            for (double temperature : new double[] {1.2D, 2.0D, 3.0D}) {
                assertBiome(helper, source, temperature, 0.0D, -0.35D, 0.0D, 0.0D, "warm_ocean");
                assertBiome(helper, source, temperature, 0.0D, -0.65D, 0.0D, 0.0D, "warm_ocean");
                assertBiome(helper, source, temperature, 0.0D, -0.15D, -0.6D, 0.0D, "river");
                assertBiome(helper, source, -temperature, 0.0D, -0.35D, 0.0D, 0.0D, "frozen_ocean");
                assertBiome(helper, source, -temperature, 0.0D, -0.65D, 0.0D, 0.0D, "deep_frozen_ocean");
                assertBiome(helper, source, -temperature, 0.0D, -0.15D, -0.6D, 0.0D, "frozen_river");
            }
            Set<String> hotLand = samplePolarLand(source, 1.5D);
            Set<String> coldLand = samplePolarLand(source, -1.5D);
            helper.assertTrue(hotLand.contains("white_land"), "missing hot land biomes: " + hotLand);
            helper.assertTrue(coldLand.contains("blue_desert"), "missing cold land biomes: " + coldLand);
        } finally {
            if (previous != null) {
                ChronoLineState.setServerLine(previous);
            } else {
                ChronoLineState.resetServerLine();
            }
        }
        helper.succeed();
    }

    private record PolarBandMember(String id, String prototype, boolean hot) {}

    private static final List<PolarBandMember> POLAR_BAND_MEMBERS = List.of(
            new PolarBandMember("white_land", "", true),
            new PolarBandMember("blue_desert", "", false),
            new PolarBandMember("polar_dawn_coast_shore", "", true),
            new PolarBandMember("polar_dusk_coast_beach", "", false),
            new PolarBandMember("polar_dusk_coast_shore", "", false),
            new PolarBandMember("polar_dawn_near_dry_low_valley", "", true),
            new PolarBandMember("polar_dawn_near_dry_low_ridge", "", true),
            new PolarBandMember("polar_dawn_near_dry_high_valley", "", true),
            new PolarBandMember("polar_dawn_near_dry_high_ridge", "", true),
            new PolarBandMember("polar_dawn_near_wet_low_valley", "", true),
            new PolarBandMember("polar_dawn_near_wet_low_ridge", "", true),
            new PolarBandMember("polar_dawn_near_wet_high_valley", "", true),
            new PolarBandMember("polar_dawn_near_wet_high_ridge", "", true),
            new PolarBandMember("polar_dawn_far_dry_low_valley", "", true),
            new PolarBandMember("polar_dawn_far_dry_low_ridge", "", true),
            new PolarBandMember("polar_dawn_far_dry_high_ridge", "", true),
            new PolarBandMember("polar_dawn_far_wet_low_valley", "", true),
            new PolarBandMember("polar_dawn_far_wet_low_ridge", "", true),
            new PolarBandMember("polar_dawn_far_wet_high_valley", "", true),
            new PolarBandMember("polar_dawn_far_wet_high_ridge", "", true),
            new PolarBandMember("polar_dusk_near_dry_low_valley", "", false),
            new PolarBandMember("polar_dusk_near_dry_low_ridge", "", false),
            new PolarBandMember("polar_dusk_near_dry_high_valley", "", false),
            new PolarBandMember("polar_dusk_near_dry_high_ridge", "", false),
            new PolarBandMember("polar_dusk_near_wet_low_valley", "", false),
            new PolarBandMember("polar_dusk_near_wet_low_ridge", "", false),
            new PolarBandMember("polar_dusk_near_wet_high_valley", "", false),
            new PolarBandMember("polar_dusk_near_wet_high_ridge", "", false),
            new PolarBandMember("polar_dusk_far_dry_low_ridge", "", false),
            new PolarBandMember("polar_dusk_far_dry_high_valley", "", false),
            new PolarBandMember("polar_dusk_far_dry_high_ridge", "", false),
            new PolarBandMember("polar_dusk_far_wet_low_valley", "", false),
            new PolarBandMember("polar_dusk_far_wet_low_ridge", "", false),
            new PolarBandMember("polar_dusk_far_wet_high_valley", "", false),
            new PolarBandMember("polar_dusk_far_wet_high_ridge", "", false));

    /**
     * 极带 32 格的中心气候点必须选中各自的群系
     *
     * <p>格子在 {@link PolarBandLayout} 里按四条轴的中位数二分，每格是一片轴对齐的盒子。取该格在正怪异度
     * 一侧那片的中心，加上极带温度取样，得到的必须是这一格的群系——这一条同时守住"格子互不重叠"：中心被
     * 别的格子抢走就说明两片盒子压在一起了。
     */
    @GameTest(template = "ddt_empty")
    public static void polarBandCellsSelectTheirBiomes(GameTestHelper helper) {
        PaletteBiomeSource source = readChronoBiomeSource(helper);
        ChronoLine previous = ChronoLineState.hasServerLine() ? ChronoLineState.serverLine() : null;
        ChronoLineState.setServerLine(ChronoLine.fallback());
        try {
            for (int side = 0; side < 2; side++) {
                Climate.Parameter band = side == PolarBandLayout.DAWN
                        ? Climate.Parameter.span(1.0F, ChronoTemperature.CLIMATE_LIMIT)
                        : Climate.Parameter.span(-ChronoTemperature.CLIMATE_LIMIT, -1.0F);
                double temperature = side == PolarBandLayout.DAWN ? 1.5D : -1.5D;
                for (int cell = 0; cell < 16; cell++) {
                    Climate.ParameterPoint point = PolarBandLayout.representative(side, cell, band);
                    var biome = source.getNoiseBiome(quartAtTemperature(temperature), 16, 0, pointSampler(point));
                    String expected = PolarBandLayout.biomePath(side, cell);
                    helper.assertTrue(
                            biome.is(ResourceLocation.fromNamespaceAndPath(MOD_ID, expected)),
                            (side == PolarBandLayout.DAWN ? "极昼" : "极夜") + " 第 " + cell + " 格应选中 " + expected + "，实际 "
                                    + biome.unwrapKey());
                }
            }
        } finally {
            restoreLine(previous);
        }
        helper.succeed();
    }

    /**
     * 极带 16 格各占自己那一侧陆地的约 1/16
     *
     * <p>切点取三颗种子实测中位数的均值，单存档会有浮动，所以判据是"每格都在 2% 至 12% 之间、32 格都在"，
     * 而不是死磕 6.25%。取样用真实的气候采样器、深度取常量 0，与地表群的选取方式一致。
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 2400)
    public static void polarBandCellsAreEvenlySpread(GameTestHelper helper) {
        PaletteBiomeSource source = readChronoBiomeSource(helper);
        var access = helper.getLevel().getServer().registryAccess();
        var settings = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getHolderOrThrow(ResourceKey.create(Registries.NOISE_SETTINGS, CHRONO));
        RandomState state = RandomState.create(settings.value(), access.lookupOrThrow(Registries.NOISE), 1592614637L);
        ChronoLine previous = ChronoLineState.hasServerLine() ? ChronoLineState.serverLine() : null;
        ChronoLineState.setServerLine(ChronoLine.fallback());
        try {
            var base = state.sampler();
            var sampler = new Climate.Sampler(
                    base.temperature(),
                    base.humidity(),
                    base.continentalness(),
                    base.erosion(),
                    DensityFunctions.constant(0.0D),
                    base.weirdness(),
                    base.spawnTarget());
            int[] counts = new int[32];
            for (int x = -8192; x <= 8192; x += 64) {
                for (int z = -8192; z <= 8192; z += 64) {
                    var biome = source.getNoiseBiome(QuartPos.fromBlock(x), 16, QuartPos.fromBlock(z), sampler);
                    String path = biome.unwrapKey()
                            .map(key -> key.location().getPath())
                            .orElse("");
                    if (path.isEmpty()) {
                        continue;
                    }
                    for (int side = 0; side < 2; side++) {
                        for (int cell = 0; cell < 16; cell++) {
                            if (path.equals(PolarBandLayout.biomePath(side, cell))) {
                                counts[side * 16 + cell]++;
                            }
                        }
                    }
                }
            }
            for (int side = 0; side < 2; side++) {
                int total = 0;
                for (int cell = 0; cell < 16; cell++) {
                    total += counts[side * 16 + cell];
                }
                helper.assertTrue(total > 2000, "极带样本太少：" + total);
                StringBuilder report = new StringBuilder();
                for (int cell = 0; cell < 16; cell++) {
                    double share = counts[side * 16 + cell] / (double) total;
                    report.append(String.format("%.2f ", share * 100.0D));
                    helper.assertTrue(
                            share > 0.02D && share < 0.12D,
                            (side == PolarBandLayout.DAWN ? "极昼" : "极夜") + " 第 " + cell + " 格占比 " + share
                                    + " 偏离 1/16 太远；整侧：" + report);
                }
            }
        } finally {
            restoreLine(previous);
        }
        helper.succeed();
    }

    static void restoreLine(ChronoLine previous) {
        if (previous != null) {
            ChronoLineState.setServerLine(previous);
        } else {
            ChronoLineState.resetServerLine();
        }
    }

    /**
     * 野生空置域的群系只铺在洞壁附近
     *
     * <p>洞腔中心必须是普通气候群系，壁内十几格仍是野生空置域，再往里四十多格又回到普通群系。壁的位置
     * 用同一个密度函数找：沿 +x 走到 {@code voidDensity} 首次非负处即壁面。
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 2400)
    public static void wildVoidBiomeCoversOnlyTheWall(GameTestHelper helper) {
        PaletteBiomeSource source = readChronoBiomeSource(helper);
        var access = helper.getLevel().getServer().registryAccess();
        var settings = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getHolderOrThrow(ResourceKey.create(Registries.NOISE_SETTINGS, CHRONO));
        RandomState state = RandomState.create(settings.value(), access.lookupOrThrow(Registries.NOISE), 1592614637L);
        ChronoTerrain terrain = ((ChronoTerrain.RandomStateAccess) (Object) state).ddt$chronoTerrain();
        source.bindWildVoid(terrain);
        ChronoLine previous = ChronoLineState.hasServerLine() ? ChronoLineState.serverLine() : null;
        ChronoLineState.setServerLine(ChronoLine.fallback());
        try {
            var sampler = state.sampler();
            int[] centre = findDeepVoid(terrain);
            if (centre == null) {
                helper.fail("这颗种子在 ±3000 内找不到空置域");
                return;
            }
            int wall = Integer.MIN_VALUE;
            for (int x = centre[0]; x < centre[0] + 512; x += 2) {
                if (terrain.voidDensity(new DensityFunction.SinglePointContext(x, 64, centre[1])) >= 0.0D) {
                    wall = x;
                    break;
                }
            }
            helper.assertTrue(wall != Integer.MIN_VALUE, "找不到洞壁");
            helper.assertFalse(
                    isWildVoid(source, sampler, centre[0], centre[1]),
                    "洞腔中心不应是野生空置域，实际 " + biomeAt(source, sampler, centre[0], centre[1]));
            helper.assertTrue(isWildVoid(source, sampler, wall - 12, centre[1]), "壁内 12 格应当是野生空置域");
            helper.assertFalse(
                    isWildVoid(source, sampler, wall - 48, centre[1]),
                    "壁内 48 格应当已经回到普通气候群系，实际 " + biomeAt(source, sampler, wall - 48, centre[1]));
        } finally {
            restoreLine(previous);
        }
        helper.succeed();
    }

    private static int[] findDeepVoid(ChronoTerrain terrain) {
        for (int x = -3000; x <= 3000; x += 16) {
            for (int z = -3000; z <= 3000; z += 16) {
                if (terrain.voidDensity(new DensityFunction.SinglePointContext(x, 64, z)) < -1.0D) {
                    return new int[] {x, z};
                }
            }
        }
        return null;
    }

    private static Holder<Biome> biomeAt(PaletteBiomeSource source, Climate.Sampler sampler, int x, int z) {
        return source.getNoiseBiome(QuartPos.fromBlock(x), 16, QuartPos.fromBlock(z), sampler);
    }

    private static boolean isWildVoid(PaletteBiomeSource source, Climate.Sampler sampler, int x, int z) {
        return biomeAt(source, sampler, x, z).is(PaletteBiomeSource.WILD_VOID);
    }

    /**
     * 地表标记方块只能铺在顶层与次表层
     *
     * <p>极带占位群系的地表用混凝土粉末作颜色标记，规则必须与正常地表方块一样由 {@code stone_depth}
     * 定住深度：只盖在最上面，洞壁与洞口保持普通石块。少了这一层限定的兜底规则会把整段石柱都换成
     * 标记色，洞穴因此被混凝土封死——这一条把那种写法钉死在测试里。
     *
     * <p>判据直接从资源管理器读 {@code noise_settings/chrono.json}：注册表里那一份已经被解码成
     * {@code SurfaceRules.RuleSource}，看不出「哪条规则有没有限定」。
     */
    @GameTest(template = "ddt_empty")
    public static void surfaceMarkersAreDepthLimited(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MOD_ID, "worldgen/noise_settings/chrono.json");
        JsonObject noise;
        try (BufferedReader reader = helper.getLevel()
                .getServer()
                .getResourceManager()
                .getResource(id)
                .orElseThrow()
                .openAsReader()) {
            noise = JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new AssertionError("cannot read " + id, e);
        }
        List<String> bare = new java.util.ArrayList<>();
        int markers = countMarkerRules(noise.getAsJsonObject("surface_rule"), false, bare);
        helper.assertTrue(markers > 0, "地表规则里必须还有地表标记（混凝土粉末）");
        helper.assertTrue(
                bare.isEmpty(),
                "地表标记必须由 stone_depth 限定深度，不得铺到洞穴里；" + bare.size() + " 处没有限定，例如 "
                        + bare.subList(0, Math.min(3, bare.size())));
        helper.succeed();
    }

    /** 数地表标记规则，并记下没有 stone_depth 祖先的那些 */
    private static int countMarkerRules(JsonElement node, boolean guarded, List<String> bare) {
        if (node == null || node.isJsonNull()) {
            return 0;
        }
        if (node.isJsonArray()) {
            int count = 0;
            for (JsonElement child : node.getAsJsonArray()) {
                count += countMarkerRules(child, guarded, bare);
            }
            return count;
        }
        if (!node.isJsonObject()) {
            return 0;
        }
        JsonObject object = node.getAsJsonObject();
        String type = object.has("type") ? object.get("type").getAsString() : "";
        if ("minecraft:condition".equals(type) && object.has("if_true")) {
            JsonElement condition = object.get("if_true");
            boolean guardedHere = guarded
                    || ("minecraft:stone_depth"
                            .equals(condition.getAsJsonObject().get("type").getAsString()));
            return countMarkerRules(condition, guardedHere, bare)
                    + countMarkerRules(object.get("then_run"), guardedHere, bare);
        }
        if ("minecraft:block".equals(type)) {
            String name = object.getAsJsonObject("result_state").get("Name").getAsString();
            if (!name.endsWith("concrete_powder")) {
                return 0;
            }
            if (!guarded) {
                bare.add(name);
            }
            return 1;
        }
        int count = 0;
        for (var entry : object.entrySet()) {
            count += countMarkerRules(entry.getValue(), guarded, bare);
        }
        return count;
    }

    /**
     * 极带占位群系不铺生成期霜片：名单在标签里，群系特征表照常挂冻结特征
     *
     * <p>两条一起断言。标签正好是蓝色沙漠加极带占位群系——普通寒带群系仍要铺霜片，
     * 名单不能顺手把它们一起吞掉；占位群系的地形特征表里仍然有 {@code dawnduskterminal:freeze_top_layer}，
     * 摘掉霜片靠的是标签而不是改群系特征表，占位换成正式内容时只撤标签。
     */
    @GameTest(template = "ddt_empty")
    public static void placeholdersSkipSurfaceFrostThroughTheTag(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var tagged = biomes.getTag(ChronoFreezeFeature.NO_SURFACE_FROST).orElseThrow();
        Set<String> actual = new java.util.TreeSet<>();
        for (Holder<Biome> holder : tagged) {
            holder.unwrapKey().ifPresent(key -> actual.add(key.location().toString()));
        }
        Set<String> expected = new java.util.TreeSet<>();
        expected.add(MOD_ID + ":blue_desert");
        for (PolarBandMember member : POLAR_BAND_MEMBERS) {
            // 白地与白地树林使用正式地表，均不属于占位群系。
            if (!member.id().startsWith("polar_") || member.id().equals("polar_dawn_far_dry_high_ridge")) {
                continue;
            }
            expected.add(MOD_ID + ":" + member.id());
        }
        helper.assertTrue(actual.equals(expected), "不铺霜片的名单必须正好是蓝色沙漠加极带占位群系，实际 " + actual);

        ResourceKey<Biome> snowyTaiga =
                ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(MOD_ID, "snowy_taiga"));
        helper.assertFalse(
                biomes.getOrThrow(snowyTaiga).getGenerationSettings().features().isEmpty(), "普通寒带群系必须有特征表");
        helper.assertFalse(actual.contains(snowyTaiga.location().toString()), "普通寒带群系不在名单里，仍要铺霜片");

        ResourceKey<Biome> placeholder = ResourceKey.create(
                Registries.BIOME, ResourceLocation.fromNamespaceAndPath(MOD_ID, "polar_dusk_near_wet_low_ridge"));
        List<HolderSet<PlacedFeature>> steps =
                biomes.getOrThrow(placeholder).getGenerationSettings().features();
        int index = GenerationStep.Decoration.TOP_LAYER_MODIFICATION.ordinal();
        helper.assertTrue(steps.size() > index, "占位群系的特征表必须按装饰阶段排满");
        ResourceLocation freeze = ResourceLocation.fromNamespaceAndPath(MOD_ID, "freeze_top_layer");
        boolean present = false;
        for (Holder<PlacedFeature> feature : steps.get(index)) {
            if (feature.unwrapKey().map(key -> key.location().equals(freeze)).orElse(false)) {
                present = true;
                break;
            }
        }
        helper.assertTrue(present, "占位群系照常挂 " + freeze + "，不铺霜片由标签决定");
        helper.succeed();
    }

    /** 法向为正 X 且细节噪声为零时，由距离指定基础温度。 */
    private static int quartAtTemperature(double temperature) {
        return QuartPos.fromBlock((int) Math.round(temperature * 3500.0D));
    }

    private static Climate.Sampler pointSampler(Climate.ParameterPoint point) {
        return new Climate.Sampler(
                DensityFunctions.constant(0.0D),
                DensityFunctions.constant(midpoint(point.humidity())),
                DensityFunctions.constant(midpoint(point.continentalness())),
                DensityFunctions.constant(midpoint(point.erosion())),
                DensityFunctions.constant(midpoint(point.depth())),
                DensityFunctions.constant(midpoint(point.weirdness())),
                List.of());
    }

    private static double midpoint(Climate.Parameter parameter) {
        return Climate.unquantizeCoord((parameter.min() + parameter.max()) / 2L);
    }

    private static void assertStableCoastalTie(
            GameTestHelper helper,
            PaletteBiomeSource source,
            double temperature,
            String ocean,
            String river,
            String first) {
        int quartX = quartAtTemperature(temperature);
        var boundary = constantSampler(0.0D, 0.0D, -0.19D, -0.6D, 0.0D);
        assertBiome(helper, source, temperature, 0.0D, -0.35D, -0.6D, 0.0D, ocean);
        var afterOcean = source.getNoiseBiome(quartX, 16, 0, boundary);
        assertBiome(helper, source, temperature, 0.0D, -0.15D, -0.6D, 0.0D, river);
        var afterRiver = source.getNoiseBiome(quartX, 16, 0, boundary);
        helper.assertTrue(
                afterOcean.is(DawnDuskTerminal.id(first)),
                "expected " + first + " at temperature " + temperature + ", got " + afterOcean.unwrapKey());
        helper.assertTrue(
                afterOcean.unwrapKey().equals(afterRiver.unwrapKey()),
                "coastal tie at temperature " + temperature + " after ocean: " + afterOcean.unwrapKey()
                        + ", after river: " + afterRiver.unwrapKey());
    }

    private static void assertBiome(
            GameTestHelper helper,
            PaletteBiomeSource source,
            double temperature,
            double humidity,
            double continentalness,
            double erosion,
            double weirdness,
            String expected) {
        var sampler = constantSampler(0.0D, humidity, continentalness, erosion, weirdness);
        var biome = source.getNoiseBiome(quartAtTemperature(temperature), 16, 0, sampler);
        helper.assertTrue(
                biome.is(ResourceLocation.fromNamespaceAndPath(MOD_ID, expected)),
                "expected " + expected + " at temperature " + temperature + ", got " + biome.unwrapKey());
    }

    private static Set<String> samplePolarLand(PaletteBiomeSource source, double temperature) {
        Set<String> paths = new LinkedHashSet<>();
        for (double humidity : new double[] {-0.7D, -0.2D, 0.0D, 0.2D, 0.6D}) {
            for (double continentalness : new double[] {-0.05D, 0.12D, 0.5D}) {
                for (double erosion : new double[] {-0.9D, -0.6D, -0.3D, 0.0D, 0.3D, 0.5D, 0.7D}) {
                    for (double weirdness : new double[] {-0.97D, -0.7D, -0.4D, -0.15D, 0.15D, 0.4D, 0.7D, 0.97D}) {
                        var sampler = constantSampler(0.0D, humidity, continentalness, erosion, weirdness);
                        source.getNoiseBiome(quartAtTemperature(temperature), 16, 0, sampler)
                                .unwrapKey()
                                .ifPresent(key -> paths.add(key.location().getPath()));
                    }
                }
            }
        }
        return paths;
    }

    private static Climate.Sampler constantSampler(
            double temperature, double humidity, double continentalness, double erosion, double weirdness) {
        return new Climate.Sampler(
                DensityFunctions.constant(temperature),
                DensityFunctions.constant(humidity),
                DensityFunctions.constant(continentalness),
                DensityFunctions.constant(erosion),
                DensityFunctions.constant(0.0D),
                DensityFunctions.constant(weirdness),
                List.of());
    }
}
