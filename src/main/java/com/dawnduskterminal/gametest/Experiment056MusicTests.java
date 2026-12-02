package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.world.Experiment056Melody;
import com.dawnduskterminal.modules.experiment.world.music.HarmonyWalk;
import com.dawnduskterminal.modules.experiment.world.music.PhraseGrammar;
import com.dawnduskterminal.modules.experiment.world.music.StyleProfile;
import com.dawnduskterminal.modules.experiment.world.music.StyleTable;
import com.dawnduskterminal.modules.experiment.world.music.Texture;
import com.dawnduskterminal.world.ChronoLine;
import com.dawnduskterminal.world.ChronoLineState;
import com.dawnduskterminal.world.PaletteBiomeSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 单风格旋律的结构断言。音乐好不好听无法自动判断，但调性、和声落点、重复政策与纹理规则可以。
 */
@GameTestHolder("dawnduskterminal056")
@PrefixGameTestTemplate(false)
public final class Experiment056MusicTests {
    private static final StyleProfile STYLE = StyleTable.TEMPERATE;
    private static final long SEED = 0x5DEECE66DL;

    private Experiment056MusicTests() {}

    @GameTest(template = "ddt_empty")
    public static void floatreesRetainsItsThemeAboveTheMountainThreshold(GameTestHelper helper) {
        var id = DawnDuskTerminal.id("floatrees");
        helper.assertTrue(StyleTable.classify(id, 0.10F, 0.50F, 248, 247) == StyleTable.FLOATREES, "天门应在高空保留独立风格");
        helper.assertTrue(
                StyleTable.classify(DawnDuskTerminal.id("plains"), 0.10F, 0.50F, 248, 247) == StyleTable.MOUNTAINS,
                "其他群系应继续按地形选择高山风格");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void skyAndUndergroundThemesHaveAudibleSignatures(GameTestHelper helper) {
        for (StyleProfile profile : List.of(StyleTable.FLOATREES, StyleTable.UNDERGROUND)) {
            boolean sky = profile == StyleTable.FLOATREES;
            Set<List<Integer>> contours = new HashSet<>();
            Map<Integer, Integer> attackCounts = new HashMap<>();
            int signatureBars = 0;
            int spaciousBars = 0;
            for (int seed = 0; seed < 16; seed++) {
                var melody = fresh(profile, profile.defaultTexture());
                melody.reset(seed);
                for (int bar = 0; bar < 32; bar++) {
                    var notes = readMusicBar(helper, melody);
                    List<Integer> pitches = notes.stream()
                            .map(Experiment056Melody.Note::midi)
                            .filter(pitch -> pitch != Experiment056Melody.REST)
                            .toList();
                    contours.add(pitches.stream()
                            .map(pitch -> pitch - pitches.getFirst())
                            .toList());
                    attackCounts.merge(pitches.size(), 1, Integer::sum);
                    if (sky) {
                        if (pitches.stream().anyMatch(pitch -> Math.floorMod(pitch - 68, 12) == 0)) {
                            signatureBars++;
                        }
                        if (pitches.stream().anyMatch(pitch -> pitch >= 84)) {
                            spaciousBars++;
                        }
                    } else {
                        if (pitches.stream()
                                .anyMatch(pitch -> pitches.contains(pitch + 1) || pitches.contains(pitch + 6))) {
                            signatureBars++;
                        }
                        if (notes.stream()
                                        .filter(note -> note.midi() == Experiment056Melody.REST)
                                        .mapToInt(Experiment056Melody.Note::ticks)
                                        .sum()
                                >= profile.barTicks() / 4) {
                            spaciousBars++;
                        }
                    }
                }
            }
            helper.assertTrue(
                    contours.size() >= 48 && attackCounts.size() >= 4,
                    profile.name() + " 应持续改变相对旋律轮廓与每小节起音数：" + contours.size() + "，" + attackCounts);
            helper.assertTrue(
                    signatureBars >= 32 && spaciousBars >= 48,
                    profile.name() + " 应保留特征音程、音区或长停顿：" + signatureBars + "，" + spaciousBars);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void differentSeedsProduceDistinctAudibleOpenings(GameTestHelper helper) {
        for (StyleProfile style : StyleTable.all()) {
            for (Texture texture : Texture.values()) {
                Map<List<Integer>, Integer> openings = new HashMap<>();
                Set<List<Integer>> firstFiveSeconds = new HashSet<>();
                boolean rhythmic = texture == Texture.IMITATE || texture == Texture.PERCUSSION;
                for (int sample = 0; sample < 64; sample++) {
                    var melody = fresh(style, texture);
                    melody.reset(new java.util.Random(sample * 2_000_003L).nextLong());
                    List<Integer> opening = new ArrayList<>();
                    List<Integer> phrase = new ArrayList<>();
                    for (int tick = 0; tick < 100; ) {
                        var note = melody.next();
                        if (note.midi() != Experiment056Melody.REST) {
                            int onset = tick * 128 + (rhythmic ? 0 : note.midi());
                            phrase.add(onset);
                            if (tick < 30) {
                                opening.add(onset);
                            }
                        }
                        tick += note.ticks();
                    }
                    openings.merge(opening, 1, Integer::sum);
                    firstFiveSeconds.add(phrase);
                }
                int largest = java.util.Collections.max(openings.values());
                String context = style.name() + "／" + texture;
                helper.assertTrue(
                        openings.size() >= 4 && largest <= 32,
                        context + " 的开头一点五秒应有可听变化：" + openings.size() + " 种，最多重复 " + largest + " 次");
                helper.assertTrue(
                        firstFiveSeconds.size() >= 16, context + " 的前五秒应有至少十六种实际输出：" + firstFiveSeconds.size());
            }
        }
        helper.succeed();
    }

    private static List<Experiment056Melody.Note> readMusicBar(GameTestHelper helper, Experiment056Melody melody) {
        List<Experiment056Melody.Note> bar = new ArrayList<>();
        int ticks = 0;
        while (ticks < melody.barTicks()) {
            var note = melody.next();
            helper.assertTrue(note.ticks() > 0, "主题音符应有正时值");
            ticks += note.ticks();
            bar.add(note);
        }
        helper.assertTrue(ticks == melody.barTicks(), "主题应与小节网格对齐");
        return bar;
    }

    @GameTest(template = "ddt_empty")
    public static void majorPentatonicClimateHasAStableTransition(GameTestHelper helper) {
        int core = 0;
        int transition = 0;
        int dry = 0;
        int hot = 0;
        int steep = 0;
        long seed = 56L;
        for (int x = -512; x <= 512; x += 32) {
            for (int z = -512; z <= 512; z += 32) {
                core += StyleTable.isMajorPentatonicClimate(seed, x, z, 0.25, 0.35, 0.40) ? 1 : 0;
                boolean site = StyleTable.isMajorPentatonicClimate(seed, x, z, 0.25, 0.08, 0.40);
                transition += site ? 1 : 0;
                helper.assertTrue(
                        site == StyleTable.isMajorPentatonicClimate(seed, x, z, 0.25, 0.08, 0.40), "同一地点的风格应可复现");
                dry += StyleTable.isMajorPentatonicClimate(seed, x, z, 0.25, -0.40, 0.40) ? 1 : 0;
                hot += StyleTable.isMajorPentatonicClimate(seed, x, z, 0.90, 0.35, 0.40) ? 1 : 0;
                steep += StyleTable.isMajorPentatonicClimate(seed, x, z, 0.25, 0.35, -0.40) ? 1 : 0;
            }
        }
        helper.assertTrue(core == 33 * 33, "暖湿低缓林地的核心应稳定选用大调五声风格");
        helper.assertTrue(transition > core / 10 && transition < core * 9 / 10, "过渡气候应同时容纳两种风格");
        helper.assertTrue(dry == 0 && hot == 0 && steep == 0, "干旱、炎热与陡峭地形应排除大调五声风格");
        helper.succeed();
    }

    /**
     * 繁花森林采用大调五声音阶：音级只来自宫、商、角、徵、羽，即 C D E G A，不含四度与七度。
     * 旋律、琶音与长音三种纹理都要守这条；打击纹理本就不按音级走，不在此列。
     */
    @GameTest(template = "ddt_empty")
    public static void majorPentatonicStaysOnTheMajorPentatonicScale(GameTestHelper helper) {
        boolean[] inScale = new boolean[12];
        for (int degree : new int[] {0, 2, 4, 7, 9}) {
            inScale[degree] = true;
        }
        Set<Integer> used = new HashSet<>();
        for (Texture texture : List.of(Texture.MELODY, Texture.ARPEGGIO, Texture.SUSTAIN)) {
            var melody = fresh(StyleTable.MAJOR_PENTATONIC, texture);
            melody.reset(SEED);
            for (int i = 0; i < 2400; i++) {
                int midi = melody.next().midi();
                if (midi == Experiment056Melody.REST) {
                    continue;
                }
                int pitchClass = Math.floorMod(midi, 12);
                helper.assertTrue(inScale[pitchClass], texture + " 的五声大调不得出现四度与七度：" + midi);
                used.add(pitchClass);
            }
        }
        helper.assertTrue(used.size() == 5, "五声的五个音级都应出现，实际 " + used);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void pentatonicQuestionsAndAnswersSurviveLegacyReload(GameTestHelper helper) {
        var melody = fresh(StyleTable.MAJOR_PENTATONIC, Texture.MELODY);
        melody.next();
        var saved = melody.save();
        saved.putString("Style", "jiangnan");
        var restored = new Experiment056Melody();
        restored.load(saved);
        var endings = new HashSet<Integer>();
        int questions = 0;
        int last = Experiment056Melody.REST;
        for (int phrase = 0; phrase < 64; phrase++) {
            do {
                var note = melody.next();
                helper.assertTrue(note.equals(restored.next()), "旧风格名应能恢复同一旋律进度");
                if (note.midi() != Experiment056Melody.REST) {
                    last = note.midi() % 12;
                }
                if (melody.ticksIntoBar() == melody.barTicks() && melody.phraseBar() * 2 == melody.phraseBars()) {
                    helper.assertTrue(last == 7, "问句应落在 G");
                    questions++;
                }
            } while (melody.ticksIntoBar() != melody.barTicks() || melody.phraseBar() != melody.phraseBars());
            helper.assertTrue(last == (melody.cadence() == HarmonyWalk.Cadence.DECEPTIVE ? 9 : 0), "答句应按收束方式落在 A 或 C");
            endings.add(last);
        }
        helper.assertTrue(questions == 64 && endings.size() == 2, "连续演奏应包含完整问句与两种答句落音");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void majorPentatonicAppearsInChronoForestNoise(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var presets = access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST);
        var overworld = presets.getHolderOrThrow(ResourceKey.create(
                Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST,
                ResourceLocation.withDefaultNamespace("overworld")));
        var biomes = access.registryOrThrow(Registries.BIOME);
        var palette = biomes.getTag(TagKey.create(Registries.BIOME, DawnDuskTerminal.id("palette_biomes")))
                .orElseThrow();
        var source = new PaletteBiomeSource(overworld, palette);
        long seed = 42L;
        var settings = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getHolderOrThrow(ResourceKey.create(Registries.NOISE_SETTINGS, DawnDuskTerminal.id("chrono")));
        var randomState = RandomState.create(settings.value(), access.lookupOrThrow(Registries.NOISE), seed);
        var sampler = randomState.sampler();
        var generator = new NoiseBasedChunkGenerator(source, settings);
        ChronoLine previous = ChronoLineState.serverLine();
        ChronoLineState.setServerLine(ChronoLine.fallback());
        int majorPentatonic = 0;
        int temperate = 0;
        int naturalTerrain = 0;
        try {
            for (int x = -1800; x <= 3000; x += 80) {
                for (int z = -4800; z <= 4800; z += 80) {
                    var holder = source.getNoiseBiome(QuartPos.fromBlock(x), 17, QuartPos.fromBlock(z), sampler);
                    if (!holder.is(BiomeTags.IS_FOREST)) {
                        continue;
                    }
                    var pos = new BlockPos(x, 70, z);
                    StyleProfile profile = StyleTable.resolveChrono(holder, 70, pos, sampler, seed);
                    if (profile == StyleTable.MAJOR_PENTATONIC) {
                        majorPentatonic++;
                        if (naturalTerrain < 5) {
                            int height = generator.getBaseHeight(
                                    x, z, Heightmap.Types.WORLD_SURFACE_WG, helper.getLevel(), randomState);
                            var surfaceBiome = source.getNoiseBiome(
                                    QuartPos.fromBlock(x), QuartPos.fromBlock(height), QuartPos.fromBlock(z), sampler);
                            var surface = new BlockPos(x, height, z);
                            if (StyleTable.resolveChrono(surfaceBiome, height, surface, sampler, seed)
                                    == StyleTable.MAJOR_PENTATONIC) {
                                naturalTerrain++;
                            }
                        }
                        helper.assertTrue(
                                StyleTable.resolveChrono(holder, 100, new BlockPos(x, 100, z), sampler, seed)
                                        == (holder.is(ResourceKey.create(
                                                        Registries.BIOME, DawnDuskTerminal.id("flower_forest")))
                                                ? StyleTable.MAJOR_PENTATONIC
                                                : StyleTable.MOUNTAINS),
                                "繁花森林的地表保留大调五声风格，其余高山保留高山风格");
                        helper.assertTrue(
                                StyleTable.resolveChrono(holder, 70, new BlockPos(x, 45, z), sampler, seed)
                                        == StyleTable.UNDERGROUND,
                                "地下应保留原有风格");
                    } else if (profile == StyleTable.TEMPERATE) {
                        temperate++;
                    }
                }
            }
        } finally {
            ChronoLineState.setServerLine(previous);
        }
        helper.assertTrue(
                majorPentatonic >= 5 && temperate > majorPentatonic,
                "晨昏线真实气候噪声应在林地中生成局部大调五声风格，并保留其余温带样点：" + majorPentatonic + " 对 " + temperate);
        helper.assertTrue(naturalTerrain >= 5, "大调五声风格应能出现在实际地表");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void staysInKeyOnChordAndInRegister(GameTestHelper helper) {
        Experiment056Melody melody = fresh(Texture.MELODY);
        int previousMidi = Experiment056Melody.REST;
        int notes = 0;
        int rests = 0;
        int restOnBeat = 0;
        java.util.List<String> restOnBeatDetail = new ArrayList<>();
        int strong = 0;
        int strongOnChord = 0;
        int intervals = 0;
        int stepwise = 0;
        int leaps = 0;
        int repeats = 0;
        int longNotes = 0;
        Set<Integer> used = new HashSet<>();

        for (int i = 0; i < 6000; i++) {
            int onset = melody.ticksIntoBar() % STYLE.barTicks();
            Experiment056Melody.Note note = melody.next();
            int root = melody.currentChordRoot();
            boolean beat = isBeatAtTick(STYLE, onset);
            if (note.midi() == Experiment056Melody.REST) {
                rests++;
                if (beat) {
                    restOnBeat++;
                    if (restOnBeatDetail.size() < 4) {
                        restOnBeatDetail.add("拍位刻数 " + onset + "，小节 " + melody.barIndex());
                    }
                }
            } else {
                notes++;
                if (note.ticks() >= 2 * STYLE.eighthTicks()) {
                    longNotes++;
                }
                int index = STYLE.nearestIndex(note.midi());
                used.add(index);
                if (beat) {
                    strong++;
                    if (contains(HarmonyWalk.tones(STYLE, root), index)) {
                        strongOnChord++;
                    }
                }
                if (previousMidi != Experiment056Melody.REST) {
                    int delta = Math.abs(note.midi() - previousMidi);
                    intervals++;
                    if (delta <= 2) {
                        stepwise++;
                    }
                    if (delta >= 5) {
                        leaps++;
                    }
                    if (delta == 0) {
                        repeats++;
                    }
                }
                previousMidi = note.midi();
            }
        }

        int lowest = used.stream().mapToInt(Integer::intValue).min().orElse(-1);
        int highest = used.stream().mapToInt(Integer::intValue).max().orElse(-1);
        helper.assertTrue(strongOnChord >= 0.85F * strong, "强拍应落在和弦音上：" + strongOnChord + "/" + strong);
        helper.assertTrue(stepwise >= 0.60F * intervals, "旋律应以级进为主：" + stepwise + "/" + intervals);
        helper.assertTrue(leaps <= 0.12F * intervals, "跳进应受控：" + leaps + "/" + intervals);
        helper.assertTrue(repeats <= 0.08F * intervals, "同音重复应少于百分之八：" + repeats + "/" + intervals);
        helper.assertTrue(restOnBeat == 0, "休止不得落在强拍：" + restOnBeat + " " + restOnBeatDetail);
        helper.assertTrue(rests <= 0.15F * (notes + rests), "休止应少于百分之十五：" + rests);
        helper.assertTrue(longNotes >= 0.10F * notes, "长音应占一成以上：" + longNotes + "/" + notes);
        helper.assertTrue(
                lowest <= STYLE.lowIndex() + 2 && highest >= STYLE.highIndex() - 2,
                "音区应覆盖声明范围：" + lowest + " – " + highest);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void phrasesNeverCycle(GameTestHelper helper) {
        Experiment056Melody melody = fresh(Texture.MELODY);
        List<Long> signatures = signatureSequence(melody, 1000);
        helper.assertTrue(signatures.size() == 1000, "应收集一千个乐句：" + signatures.size());

        for (int i = 1; i < signatures.size(); i++) {
            helper.assertTrue(!signatures.get(i).equals(signatures.get(i - 1)), "连续两个乐句不得相同：" + i);
        }
        Map<Long, Integer> counts = new HashMap<>();
        int worst = 0;
        for (long signature : signatures) {
            int count = counts.merge(signature, 1, Integer::sum);
            worst = Math.max(worst, count);
        }
        helper.assertTrue(worst <= 3, "同一乐句在整段里最多再现两次：" + worst);

        for (int period = 1; period <= 32 && period < signatures.size() / 2; period++) {
            boolean cycles = true;
            for (int i = 0; i + period < signatures.size(); i++) {
                if (!signatures.get(i).equals(signatures.get(i + period))) {
                    cycles = false;
                    break;
                }
            }
            helper.assertFalse(cycles, "乐句序列不得存在长度 " + period + " 的周期");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void cadencesUseAllThreeKinds(GameTestHelper helper) {
        Experiment056Melody melody = fresh(Texture.MELODY);
        Set<HarmonyWalk.Cadence> seen = new HashSet<>();
        for (int i = 0; i < 20000 && seen.size() < 3; i++) {
            boolean newBar = melody.ticksIntoBar() % STYLE.barTicks() == 0;
            melody.next();
            if (newBar && melody.phraseStartedHere()) {
                seen.add(melody.cadence());
            }
        }
        helper.assertTrue(seen.size() == 3, "正格、变格、欺骗三种收束都应出现：" + seen);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void texturesFollowTheInstrument(GameTestHelper helper) {
        for (StyleProfile style : StyleTable.all()) {
            for (Texture texture : List.of(Texture.PERCUSSION, Texture.IMITATE)) {
                Experiment056Melody percussion = fresh(style, texture);
                int base = style.scale()[style.tonic()];
                int rests = 0;
                Set<Integer> intensities = new HashSet<>();
                for (int i = 0; i < 400; i++) {
                    Experiment056Melody.Note note = percussion.next();
                    if (note.midi() == Experiment056Melody.REST) {
                        rests++;
                        continue;
                    }
                    helper.assertTrue(
                            Math.abs(note.midi() - base) <= 1,
                            style.name() + " 的节奏型音高应在主音附近：" + note.midi() + " 相对 " + base);
                    intensities.add(Math.round(note.intensity() * 100.0F));
                }
                helper.assertTrue(rests >= 40, "打击纹理必须留出空拍");
                helper.assertTrue(intensities.size() >= 2, "打击纹理应具备不同力度");
            }
        }

        Experiment056Melody sustain = fresh(Texture.SUSTAIN);
        int shortNotes = 0;
        Map<Integer, Integer> sustainDurations = new HashMap<>();
        for (int i = 0; i < 400; i++) {
            Experiment056Melody.Note note = sustain.next();
            sustainDurations.merge(note.ticks(), 1, Integer::sum);
            if (note.midi() != Experiment056Melody.REST && note.ticks() < 2 * STYLE.eighthTicks()) {
                shortNotes++;
            }
        }
        helper.assertTrue(shortNotes <= 8, "长音纹理应采用长时值：" + shortNotes + " " + sustainDurations);

        Experiment056Melody arpeggio = fresh(Texture.ARPEGGIO);
        int notes = 0;
        int onChord = 0;
        for (int i = 0; i < 400; i++) {
            Experiment056Melody.Note note = arpeggio.next();
            if (note.midi() == Experiment056Melody.REST) {
                continue;
            }
            notes++;
            int index = STYLE.nearestIndex(note.midi());
            if (contains(HarmonyWalk.tones(STYLE, arpeggio.currentChordRoot()), index)) {
                onChord++;
            }
        }
        helper.assertTrue(onChord >= 0.90F * notes, "琶音应逐音取和弦音：" + onChord + "/" + notes);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void classifiesBiomesByListThenClimate(GameTestHelper helper) {
        var registry =
                helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        StyleTable.listed().forEach((id, profile) -> {
            helper.assertTrue(registry.containsKey(id), "风格名单中的群系应已注册：" + id);
            helper.assertTrue(StyleTable.classify(id, 0.5F, 0.5F, 70, 64) == profile, "风格名单应匹配：" + id);
        });
        helper.assertTrue(
                StyleTable.classify(ResourceLocation.withDefaultNamespace("desert"), 2.0F, 0.0F, 70, 64)
                        == StyleTable.DESERT,
                "沙漠应按气候归入干旱档");
        helper.assertTrue(
                StyleTable.classify(ResourceLocation.withDefaultNamespace("jungle"), 0.95F, 0.9F, 70, 64)
                        == StyleTable.JUNGLE,
                "雨林应按气候归入湿热档");
        helper.assertTrue(
                StyleTable.classify(ResourceLocation.withDefaultNamespace("taiga"), 0.25F, 0.8F, 70, 64)
                        == StyleTable.FRIGID,
                "针叶林应按气候归入寒带档");
        helper.assertTrue(
                StyleTable.classify(ResourceLocation.withDefaultNamespace("plains"), 0.8F, 0.4F, 70, 64)
                        == StyleTable.TEMPERATE,
                "平原应归入温带档");
        helper.assertTrue(
                StyleTable.classify(
                                ResourceLocation.fromNamespaceAndPath("dawnduskterminal", "jungle"), 0.5F, 0.5F, 70, 64)
                        == StyleTable.JUNGLE,
                "名单应压过被改写的温度");
        helper.assertTrue(
                StyleTable.classify(
                                ResourceLocation.fromNamespaceAndPath("twilightforest", "underground"),
                                0.7F,
                                0.0F,
                                70,
                                64)
                        == StyleTable.UNDERGROUND,
                "暮色森林洞穴群系应按名单归入地下档");
        helper.assertTrue(
                StyleTable.classify(ResourceLocation.withDefaultNamespace("plains"), 0.8F, 0.4F, 70, 50)
                        == StyleTable.UNDERGROUND,
                "埋深超过十二格应改判地下档");
        helper.assertTrue(
                StyleTable.classify(ResourceLocation.withDefaultNamespace("plains"), 0.8F, 0.4F, 120, 116)
                        == StyleTable.MOUNTAINS,
                "地表高于九十六格应改判高山档");
        helper.assertTrue(
                StyleTable.classify(ResourceLocation.withDefaultNamespace("nether_wastes"), 0.8F, 0.0F, 128, 64)
                        == StyleTable.UNDERGROUND,
                "下界群系按名单归入地下档");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void pitchedTexturesEscapeTwoNoteLoops(GameTestHelper helper) {
        for (StyleProfile profile : StyleTable.all()) {
            for (Texture texture : List.of(Texture.MELODY, Texture.ARPEGGIO, Texture.SUSTAIN)) {
                for (long seed : new long[] {10, 13, 18, SEED}) {
                    var melody = new Experiment056Melody();
                    melody.setStyle(profile);
                    melody.setTexture(texture);
                    melody.reset(seed);
                    int last = Experiment056Melody.REST;
                    int second = Experiment056Melody.REST;
                    int alternating = 0;
                    for (int i = 0; i < 2500; i++) {
                        int midi = melody.next().midi();
                        if (midi == Experiment056Melody.REST) {
                            continue;
                        }
                        int pitchClass = Math.floorMod(midi, 12);
                        alternating = pitchClass == second && pitchClass != last ? alternating + 1 : 2;
                        helper.assertTrue(alternating < 6, profile.name() + " 的 " + texture + " 不得陷入两音交替，种子为 " + seed);
                        second = last;
                        last = pitchClass;
                    }
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void everyStyleHasConsistentGrid(GameTestHelper helper) {
        Set<Integer> lengths = new HashSet<>();
        for (StyleProfile profile : StyleTable.all()) {
            helper.assertTrue(
                    profile.barTicks() == profile.slotsPerBar() * profile.eighthTicks(),
                    profile.name() + " 的小节长度应与拍号自洽");
            helper.assertTrue(profile.beatSlots().length >= 2, profile.name() + " 至少应有两个拍点");
            for (int beat : profile.beatSlots()) {
                helper.assertTrue(beat < profile.slotsPerBar(), profile.name() + " 的拍点越界");
            }
            lengths.add(profile.barTicks());
            // 慢到六十拍以下、长音过半，听感就会像哀乐；这两条是听觉问题的量化护栏。
            helper.assertTrue(profile.eighthTicks() <= 9, profile.name() + " 的八分时值过长，速度过慢");
            helper.assertTrue(profile.longNoteRatio() <= 0.30F, profile.name() + " 的长音比例过高，会拖成哀乐");
        }
        helper.assertTrue(lengths.size() >= 5, "各档的速度应彼此可辨，现在只有这些小节长度：" + lengths);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void everyThreeBarsIncludeARest(GameTestHelper helper) {
        for (StyleProfile style : StyleTable.all()) {
            for (Texture texture : Texture.values()) {
                Experiment056Melody melody = fresh(style, texture);
                int barsWithoutRest = 0;
                boolean hasRest = false;
                for (int i = 0; i < 1200; i++) {
                    int onset = melody.ticksIntoBar() % style.barTicks();
                    var note = melody.next();
                    if (note.midi() == Experiment056Melody.REST) {
                        hasRest = true;
                        if (texture == Texture.MELODY) {
                            helper.assertFalse(isBeatAtTick(style, onset), "旋律休止应当落在弱位");
                        }
                    }
                    if (melody.ticksIntoBar() == style.barTicks()) {
                        barsWithoutRest = hasRest ? 0 : barsWithoutRest + 1;
                        helper.assertTrue(barsWithoutRest < 3, style.name() + " 的三小节内应包含休止：" + texture);
                        hasRest = false;
                    }
                }
            }
        }
        helper.succeed();
    }

    /** 节拍层级必须单调：小节头最重，弱位最轻。 */
    @GameTest(template = "ddt_empty")
    public static void accentHierarchyIsMonotonic(GameTestHelper helper) {
        for (StyleProfile style : StyleTable.all()) {
            int head = style.accentOf(0);
            for (int slot = 0; slot < style.slotsPerBar(); slot++) {
                int accent = style.accentOf(slot);
                helper.assertTrue(accent <= head, style.name() + " 的小节头应最重：" + slot);
                if (style.beatLevel(slot) == 3) {
                    helper.assertTrue(accent < style.accentOf(0), style.name() + " 的弱位应轻于小节头");
                }
            }
        }
        helper.succeed();
    }

    /** 检查实际输出中有足够多的大跳以反向级进化解。 */
    @GameTest(template = "ddt_empty")
    public static void leapsResolveStepwise(GameTestHelper helper) {
        for (StyleProfile style : StyleTable.all()) {
            if (style == StyleTable.FLOATREES || style == StyleTable.UNDERGROUND) {
                continue;
            }
            Experiment056Melody melody = new Experiment056Melody();
            melody.setStyle(style);
            melody.setTexture(Texture.MELODY);
            melody.reset(SEED);
            int previous = Experiment056Melody.REST;
            int beforePrevious = Experiment056Melody.REST;
            int leaps = 0;
            int resolved = 0;
            for (int i = 0; i < 2400; i++) {
                int midi = melody.next().midi();
                if (midi == Experiment056Melody.REST) {
                    continue;
                }
                if (previous != Experiment056Melody.REST
                        && beforePrevious != Experiment056Melody.REST
                        && Math.abs(previous - beforePrevious) >= 3) {
                    leaps++;
                    boolean opposite = Integer.signum(midi - previous) != Integer.signum(previous - beforePrevious);
                    if (opposite && Math.abs(midi - previous) <= melody.adjacentSpan()) {
                        resolved++;
                    }
                }
                beforePrevious = previous;
                previous = midi;
            }
            helper.assertTrue(leaps > 0, style.name() + " 应出现过大跳");
            helper.assertTrue(resolved * 4 >= leaps, style.name() + " 至少四分之一的大跳应反向级进：" + resolved + "/" + leaps);
        }
        helper.succeed();
    }

    /** 通用旋律的实际末音应保留乐句所定的收束音级。 */
    @GameTest(template = "ddt_empty")
    public static void melodyResolvesToPlannedDegree(GameTestHelper helper) {
        for (StyleProfile style : List.of(
                StyleTable.TEMPERATE,
                StyleTable.FRIGID,
                StyleTable.DESERT,
                StyleTable.SWAMP,
                StyleTable.MAJOR_PENTATONIC,
                StyleTable.JUNGLE,
                StyleTable.MOUNTAINS)) {
            var melody = fresh(style, Texture.MELODY);
            for (int phrase = 0; phrase < 64; phrase++) {
                int last = Experiment056Melody.REST;
                do {
                    int pitch = melody.next().midi();
                    if (pitch != Experiment056Melody.REST) {
                        last = pitch;
                    }
                } while (melody.ticksIntoBar() != melody.barTicks() || melody.phraseBar() != melody.phraseBars());
                int offset =
                        melody.cadence() == HarmonyWalk.Cadence.DECEPTIVE ? (style.degreesPerOctave() == 5 ? 4 : 5) : 0;
                int expected = style.midi(style.tonic() + offset);
                helper.assertTrue(
                        last != Experiment056Melody.REST && (last - expected) % 12 == 0,
                        style.name() + " 的句末应落在预定音级：" + last + "，目标为 " + expected);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void frigidPhrasesVaryTheirPulse(GameTestHelper helper) {
        var style = StyleTable.FRIGID;
        Set<List<Integer>> openings = new HashSet<>();
        int heldQuestions = 0;
        int recalled = 0;
        int wideOpenings = 0;
        int syncopatedOpenings = 0;
        for (int seed = 0; seed < 16; seed++) {
            var melody = fresh(style, Texture.MELODY);
            melody.reset(seed);
            for (int phrase = 0; phrase < 8; phrase++) {
                List<Integer> opening = List.of();
                do {
                    var bar = readMusicBar(helper, melody);
                    List<Integer> attacks = new ArrayList<>();
                    int onset = 0;
                    for (var note : bar) {
                        if (note.midi() != Experiment056Melody.REST && onset < 2 * style.eighthTicks()) {
                            attacks.add(onset);
                        }
                        onset += note.ticks();
                    }
                    if (melody.phraseBar() == 1) {
                        opening = attacks;
                        openings.add(opening);
                        if (bar.getFirst().ticks() >= style.eighthTicks() * 2) {
                            wideOpenings++;
                        }
                        if (attacks.contains(style.tickAtSixteenth(3))) {
                            syncopatedOpenings++;
                        }
                    }
                    if (melody.phraseBar() == melody.phraseBars() / 2) {
                        var held = bar.stream()
                                .filter(note -> note.midi() != Experiment056Melody.REST)
                                .reduce((first, second) -> second)
                                .orElseThrow();
                        if (held.midi() % 12 == 0 && held.ticks() >= 10) {
                            heldQuestions++;
                        }
                    }
                    if (melody.phraseBar() == melody.phraseBars() / 2 + 1) {
                        if (opening.equals(attacks)) {
                            recalled++;
                        }
                    }
                } while (melody.phraseBar() < melody.phraseBars());
            }
        }
        helper.assertTrue(openings.size() >= 4, "不同乐句应使用多种起句节奏");
        helper.assertTrue(
                heldQuestions >= 16 && heldQuestions < 112 && recalled >= 16 && recalled < 128, "寒带应容纳属音问答及其他句法");
        helper.assertTrue(wideOpenings >= 16 && syncopatedOpenings >= 16, "长音开句与弱位起音均应实际出现");
        helper.succeed();
    }

    /** 寒带的正格终止应保留升高的导音 E 至主音 F 的进行。 */
    @GameTest(template = "ddt_empty")
    public static void russianPhraseEndingsAreTonal(GameTestHelper helper) {
        StyleProfile frigid = StyleTable.FRIGID;
        int tonic = frigid.scale()[frigid.tonic()];
        Experiment056Melody melody = new Experiment056Melody();
        melody.setStyle(frigid);
        melody.setTexture(Texture.MELODY);
        melody.reset(SEED);
        int previous = Experiment056Melody.REST;
        int penultimate = Experiment056Melody.REST;
        int checked = 0;
        for (int i = 0; i < 4000 && checked < 12; i++) {
            int midi = melody.next().midi();
            if (midi != Experiment056Melody.REST) {
                penultimate = previous;
                previous = midi;
            }
            if (melody.ticksIntoBar() == melody.barTicks()
                    && melody.phraseBar() == melody.phraseBars()
                    && melody.cadence() == HarmonyWalk.Cadence.AUTHENTIC) {
                helper.assertTrue(
                        previous == tonic && penultimate == frigid.leadingTone(),
                        "寒带正格收束应保留导音至主音的进行：" + penultimate + "→" + previous);
                checked++;
            }
        }
        helper.assertTrue(checked >= 12, "应抽到足够的寒带正格收束");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void drawsShortNotesAcrossThePhrase(GameTestHelper helper) {
        for (StyleProfile style : StyleTable.all()) {
            if (style == StyleTable.FLOATREES || style == StyleTable.UNDERGROUND) {
                continue;
            }
            var melody = new Experiment056Melody();
            melody.setStyle(style);
            melody.reset(SEED);
            Set<Integer> shortOnsets = new HashSet<>();
            Set<Integer> dottedOnsets = new HashSet<>();
            Set<List<Integer>> rhythms = new HashSet<>();
            boolean shortNearCadence = false;
            boolean dottedBeyondOpening = false;
            int slot = 0;
            List<Integer> bar = new ArrayList<>();
            for (int i = 0; i < 2400; i++) {
                var note = melody.next();
                int elapsed = style.tickAtSixteenth(slot) + note.ticks();
                int next = slot + 1;
                while (next < style.sixteenthsPerBar() && style.tickAtSixteenth(next) < elapsed) {
                    next++;
                }
                helper.assertTrue(style.tickAtSixteenth(next) == elapsed, "时值应落在十六分网格上，且不得跨越小节");
                int duration = next - slot;
                boolean pitched = note.midi() != Experiment056Melody.REST;
                bar.add(pitched ? duration : -duration);
                if (pitched && duration == 1) {
                    shortOnsets.add(slot);
                    shortNearCadence |= melody.phraseBar() == melody.phraseBars();
                }
                if (pitched && duration == 3) {
                    dottedOnsets.add(slot);
                    dottedBeyondOpening |= melody.phraseBar() > 2;
                }
                if (next == style.sixteenthsPerBar()) {
                    rhythms.add(List.copyOf(bar));
                    bar.clear();
                    slot = 0;
                } else {
                    slot = next;
                }
            }
            helper.assertTrue(
                    shortOnsets.size() >= 3 && dottedOnsets.size() >= 3 && rhythms.size() >= 12,
                    style.name() + " 的短音和附点音应分布在多个拍位，并形成不同节奏");
            helper.assertTrue(shortNearCadence && dottedBeyondOpening, style.name() + " 的短音应能出现在乐句后半");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void preservesRhythmFromEighthNoteSaves(GameTestHelper helper) {
        var legacy = new CompoundTag();
        legacy.putInt("Bars", 4);
        legacy.putIntArray("Roots", new int[] {0, 1, 2, 0});
        legacy.putIntArray("Eighths", new int[] {1, -1, 2});
        legacy.putIntArray("Steps", new int[] {0, 0, 1});
        legacy.putIntArray("LastEighths", new int[] {2, 1, 1});
        legacy.putIntArray("LastSteps", new int[] {0, 1, 2});
        var grammar = new PhraseGrammar();
        grammar.load(legacy);
        helper.assertTrue(Arrays.equals(grammar.plan().motif().sixteenths(), new int[] {2, -2, 4}), "旧的八分时值与休止应完整换算");
        helper.assertTrue(
                Arrays.equals(grammar.save().getIntArray("LastSixteenths"), new int[] {4, 2, 2}), "历史动机也应完整换算");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void reproducesNotesAfterResetAndReload(GameTestHelper helper) {
        for (StyleProfile profile : StyleTable.all()) {
            var melody = new Experiment056Melody();
            melody.setStyle(profile);
            melody.setTexture(profile.defaultTexture());
            melody.reset(SEED);
            var reference = new ArrayList<Experiment056Melody.Note>();
            for (int i = 0; i < 512; i++) {
                reference.add(melody.next());
            }
            melody.reset(SEED);
            for (int i = 0; i < reference.size(); i++) {
                if (i % 13 == 0 || melody.ticksIntoBar() == melody.barTicks()) {
                    var restored = new Experiment056Melody();
                    restored.load(melody.save());
                    melody = restored;
                }
                helper.assertTrue(reference.get(i).equals(melody.next()), profile.name() + " 恢复后应逐音复现：" + i);
            }
        }
        helper.succeed();
    }

    /** 力度应摊成多档并落在合理区间。 */
    @GameTest(template = "ddt_empty")
    public static void dynamicsAreHumanised(GameTestHelper helper) {
        Experiment056Melody melody = new Experiment056Melody();
        melody.setStyle(StyleTable.TEMPERATE);
        melody.setTexture(Texture.MELODY);
        melody.reset(SEED);
        Set<Integer> levels = new HashSet<>();
        for (int i = 0; i < 400; i++) {
            Experiment056Melody.Note note = melody.next();
            if (note.midi() == Experiment056Melody.REST) {
                continue;
            }
            int value = Math.round(note.intensity() * 100.0F);
            helper.assertTrue(value >= 60 && value <= 100, "力度应落在 60 到 100：" + value);
            levels.add(value);
        }
        helper.assertTrue(levels.size() >= 5, "力度应有多档，实际 " + levels.size());
        helper.succeed();
    }

    /** 各档的上行与下行步长必须按风格区分，且驻留音要被时常触及。 */
    @GameTest(template = "ddt_empty")
    public static void styleTraitsShapeDirectionAndDwell(GameTestHelper helper) {
        for (StyleProfile style : StyleTable.all()) {
            if (style == StyleTable.FLOATREES || style == StyleTable.UNDERGROUND) {
                continue;
            }
            var traits = com.dawnduskterminal.modules.experiment.world.music.StyleTraits.of(style);
            Experiment056Melody melody = new Experiment056Melody();
            melody.setStyle(style);
            melody.setTexture(Texture.MELODY);
            melody.reset(SEED);
            int previous = Experiment056Melody.REST;
            int second = Experiment056Melody.REST;
            int third = Experiment056Melody.REST;
            int dwellHits = 0;
            int pitched = 0;
            for (int i = 0; i < 500; i++) {
                int midi = melody.next().midi();
                if (midi == Experiment056Melody.REST) {
                    continue;
                }
                pitched++;
                if (midi == style.scale()[traits.dwellIndex(style)]
                        || Math.floorMod(midi - style.scale()[traits.dwellIndex(style)], 12) == 0) {
                    dwellHits++;
                }
                if (previous != Experiment056Melody.REST && midi - previous > traits.ascentStep()) {
                    boolean canStayInRange = false;
                    for (int degree = style.lowIndex(); degree <= style.highIndex(); degree++) {
                        int alternative = style.scale()[degree];
                        boolean repeatsLast = (alternative - previous) % 12 == 0;
                        boolean alternates = third != Experiment056Melody.REST
                                && (third - previous) % 12 == 0
                                && (alternative - second) % 12 == 0;
                        canStayInRange |= !repeatsLast
                                && !alternates
                                && alternative - previous <= traits.ascentStep()
                                && previous - alternative <= traits.descentStep();
                    }
                    helper.assertFalse(canStayInRange, style.name() + " 有可用的邻近音级时应保留风格步长");
                }
                third = second;
                second = previous;
                previous = midi;
            }
            helper.assertTrue(pitched > 0, style.name() + " 应产出音符");
            helper.assertTrue(dwellHits * 100 >= pitched * 3, style.name() + " 应时常触及驻留音：" + dwellHits + "/" + pitched);
        }
        helper.succeed();
    }

    /** 单元交界处大多数发声音应落到和弦音或该风格的终点音。 */
    @GameTest(template = "ddt_empty")
    public static void cellEndsResolveToGoals(GameTestHelper helper) {
        StyleProfile style = StyleTable.JUNGLE;
        var traits = com.dawnduskterminal.modules.experiment.world.music.StyleTraits.of(style);
        Experiment056Melody melody = new Experiment056Melody();
        melody.setStyle(style);
        melody.setTexture(Texture.MELODY);
        melody.reset(SEED);
        int cellTicks = traits.cellSlots() * style.eighthTicks();
        int goal = traits.goalIndex(style);
        int aligned = 0;
        int atBoundary = 0;
        for (int i = 0; i < 2400; i++) {
            int onset = melody.ticksIntoBar() % style.barTicks();
            Experiment056Melody.Note note = melody.next();
            if (onset == 0 || onset % cellTicks != 0 || note.midi() == Experiment056Melody.REST) {
                continue;
            }
            atBoundary++;
            int index = style.nearestIndex(note.midi());
            if ((index - goal) % style.degreesPerOctave() == 0
                    || contains(HarmonyWalk.tones(style, melody.currentChordRoot()), index)) {
                aligned++;
            }
        }
        helper.assertTrue(atBoundary > 0 && aligned * 2 > atBoundary, "单元交界音应有明确落点：" + aligned + "/" + atBoundary);
        helper.succeed();
    }

    /** 每秒发声音数：这是"像哀乐"与否的直接指标，必须达到正常旋律的密度。 */
    @GameTest(template = "ddt_empty")
    public static void noteDensityIsMusical(GameTestHelper helper) {
        for (StyleProfile style : StyleTable.all()) {
            if (style == StyleTable.UNDERGROUND) {
                continue;
            }
            Experiment056Melody melody = new Experiment056Melody();
            melody.setStyle(style);
            melody.setTexture(Texture.MELODY);
            melody.reset(SEED);
            int notes = 0;
            int ticks = 0;
            for (int i = 0; i < 600; i++) {
                Experiment056Melody.Note note = melody.next();
                ticks += note.ticks();
                if (note.midi() != Experiment056Melody.REST) {
                    notes++;
                }
            }
            double perSecond = notes / (ticks / 20.0);
            helper.assertTrue(perSecond >= 1.6, style.name() + " 每秒发声音数过低，实际 " + String.format("%.2f", perSecond));
        }
        helper.succeed();
    }

    private static Experiment056Melody fresh(Texture texture) {
        return fresh(STYLE, texture);
    }

    private static Experiment056Melody fresh(StyleProfile style, Texture texture) {
        Experiment056Melody melody = new Experiment056Melody();
        melody.setStyle(style);
        melody.setTexture(texture);
        melody.reset(SEED);
        return melody;
    }

    private static boolean isBeatAtTick(StyleProfile style, int tick) {
        for (int beat : style.beatSlots()) {
            if (style.tickAtSixteenth(2 * beat) == tick) {
                return true;
            }
        }
        return false;
    }

    private static List<Long> signatureSequence(Experiment056Melody melody, int limit) {
        List<Long> signatures = new ArrayList<>();
        for (int i = 0; i < 200000 && signatures.size() < limit; i++) {
            boolean newBar = melody.ticksIntoBar() % STYLE.barTicks() == 0;
            melody.next();
            if (newBar && melody.phraseStartedHere()) {
                signatures.add(melody.phraseSignature());
            }
        }
        return signatures;
    }

    private static boolean contains(int[] values, int value) {
        for (int candidate : values) {
            if (candidate == value) {
                return true;
            }
        }
        return false;
    }
}
