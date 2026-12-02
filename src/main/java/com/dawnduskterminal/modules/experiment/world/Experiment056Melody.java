package com.dawnduskterminal.modules.experiment.world;

import com.dawnduskterminal.modules.experiment.world.music.FrigidPhrasing;
import com.dawnduskterminal.modules.experiment.world.music.HarmonyWalk;
import com.dawnduskterminal.modules.experiment.world.music.Motif;
import com.dawnduskterminal.modules.experiment.world.music.PhraseGrammar;
import com.dawnduskterminal.modules.experiment.world.music.StyleProfile;
import com.dawnduskterminal.modules.experiment.world.music.StyleTable;
import com.dawnduskterminal.modules.experiment.world.music.Texture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.RandomSupport;

import java.util.ArrayList;
import java.util.List;

/** 残响按乐句生成单声部乐谱，每次输出一个音高、时值与力度。 */
public final class Experiment056Melody {
    /** 休止符。 */
    public static final int REST = -1;

    /** 音高历史的深度：三音足够挡住连续同音与两音细胞反复。 */
    private static final int HISTORY_DEPTH = 3;

    private static final int[] UNDERGROUND_REGISTERS = {0, 2, 3, 5};
    private StyleProfile style = StyleTable.defaultProfile();
    private Texture texture = Texture.MELODY;
    private final PhraseGrammar grammar = new PhraseGrammar();

    private long randomState;
    private int[] barMidi = new int[0];
    private int[] barTicks = new int[0];
    private int[] barIntensity = new int[0];
    private int cursor;
    private int consumed;
    private int previousMidi = REST;
    private int previousMidi2 = REST;
    private int previousMidi3 = REST;
    private int barIndex;
    private int currentRoot;
    private int[] currentChord = new int[0];
    private int barsSinceRest;
    private int emittedLast = REST;
    private int emittedSecond = REST;
    private int emittedThird = REST;
    private boolean phraseStarted;
    private int lastInterval;
    private int cadenceStart = Integer.MAX_VALUE;

    /** 从世界种子、维度与群系派生通电时使用的种子。 */
    public static long redstoneSeed(long worldSeed, ResourceLocation dimension, ResourceLocation biome) {
        RandomSupport.Seed128bit context = RandomSupport.seedFromHashOf(dimension + "\n" + biome);
        return RandomSupport.mixStafford13(
                RandomSupport.mixStafford13(worldSeed ^ context.seedLo()) ^ context.seedHi());
    }

    public StyleProfile style() {
        return style;
    }

    public void setStyle(StyleProfile profile) {
        if (profile != null && profile != style) {
            style = profile;
            reset(randomState);
        }
    }

    public void setTexture(Texture value) {
        if (value != null) {
            texture = value;
        }
    }

    public int barTicks() {
        return style.barTicks();
    }

    public int ticksIntoBar() {
        return consumed;
    }

    public void reset(long seed) {
        randomState = seed;
        grammar.reset();
        barMidi = new int[0];
        barTicks = new int[0];
        barIntensity = new int[0];
        cursor = 0;
        consumed = 0;
        previousMidi = REST;
        previousMidi2 = REST;
        previousMidi3 = REST;
        emittedLast = REST;
        emittedSecond = REST;
        emittedThird = REST;
        barIndex = 0;
        currentRoot = 0;
        currentChord = new int[0];
        barsSinceRest = 0;
        phraseStarted = false;
        lastInterval = 0;
        cadenceStart = Integer.MAX_VALUE;
    }

    public Note next() {
        if (cursor >= barMidi.length) {
            buildBar();
        }
        int midi = barMidi[cursor];
        if (!usesThemePhrase() && cursor < cadenceStart) {
            int adjusted = emissionPitch(midi);
            adjusted = resolveLeap(midi, adjusted);
            midi = clampDirection(midi, adjusted);
            boolean beforeCadence = midi != REST && isLastBeforeCadence();
            boolean approachDestination = beforeCadence
                    && texture == Texture.MELODY
                    && !(phraseBar() == phraseBars()
                            && cadence() == HarmonyWalk.Cadence.AUTHENTIC
                            && style.leadingTone() >= 0);
            if (approachDestination) {
                barMidi[cadenceStart] = nearestOctave(barMidi[cadenceStart], emittedLast == REST ? midi : emittedLast);
            }
            int leadingTone = beforeCadence ? barMidi[cadenceStart] : REST;
            if (beforeCadence) {
                midi = approachLeadingTone(midi, leadingTone);
            }
            midi = breakPitchLoop(midi, leadingTone);
            if (approachDestination) {
                midi = approachLeadingTone(midi, leadingTone);
            }
            if (midi != REST
                    && !beforeCadence
                    && (texture == Texture.ARPEGGIO || texture == Texture.MELODY && isBeatAtTick(consumed))) {
                midi = preferChordPitch(midi);
            }
        } else if (usesThemePhrase()
                && samePitchClass(emittedLast, emittedThird)
                && samePitchClass(midi, emittedSecond)) {
            midi = breakPitchLoop(midi, REST);
        }
        int ticks = barTicks[cursor];
        int intensity = barIntensity[cursor];
        // 人性化：把两档力度摊成细的起伏，抖动只取决于位置，所以同一世界种子仍然复现。
        if (intensity > 0) {
            intensity = Mth.clamp(intensity + Math.floorMod(barIndex * 31 + cursor * 17, 7) - 3, 60, 100);
        }
        cursor++;
        consumed = Math.min(style.barTicks(), consumed + ticks);
        if (midi != REST) {
            emittedThird = emittedSecond;
            emittedSecond = emittedLast;
            emittedLast = midi;
        }
        return new Note(midi, ticks, intensity / 100.0F);
    }

    private boolean isBeatAtTick(int tick) {
        for (int beat : style.beatSlots()) {
            if (style.tickAtSixteenth(2 * beat) == tick) {
                return true;
            }
        }
        return false;
    }

    private int preferChordPitch(int midi) {
        if (contains(currentChord, style.nearestIndex(midi))) {
            return midi;
        }
        var traits = com.dawnduskterminal.modules.experiment.world.music.StyleTraits.of(style);
        int best = midi;
        int bestDistance = Integer.MAX_VALUE;
        for (int index : currentChord) {
            int candidate = style.scale()[index];
            if (repeatsPitch(candidate)
                    || emittedLast != REST && intervalOverflow(emittedLast, candidate, traits) > 0) {
                continue;
            }
            int distance = Math.abs(candidate - midi);
            if (distance < bestDistance) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    /**
     * 暗示与实现：上一对音若是大跳，本音取反向的相邻音级，且不得与上一音同高。
     * <p>
     * 这一步在去重之后执行，音程规则优先：宁可牺牲一次去重，也不留下未解决的大跳。
     * 相邻音级的跨度由音阶自身决定，五声与七声各自按自己的相邻间距判定。
     */
    private int resolveLeap(int raw, int midi) {
        if (texture == Texture.PERCUSSION || texture == Texture.IMITATE || midi == REST) {
            return midi;
        }
        if (emittedLast == REST || emittedSecond == REST) {
            return midi;
        }
        int leap = emittedLast - emittedSecond;
        if (Math.abs(leap) < 3) {
            return midi;
        }
        int direction = -Integer.signum(leap);
        int rawIndex = style.nearestIndex(raw);
        int limit = adjacentSpan();
        int best = midi;
        int bestDistance = Integer.MAX_VALUE;
        for (int distance = 1; distance <= limit; distance++) {
            for (int sign : new int[] {direction, -direction}) {
                int index = rawIndex + sign * distance;
                if (index < style.lowIndex() || index > style.highIndex()) {
                    continue;
                }
                int candidate = style.scale()[index];
                if (candidate == emittedLast) {
                    continue;
                }
                if (Integer.signum(candidate - emittedLast) != direction) {
                    continue;
                }
                int score = Math.abs(candidate - raw) + distance;
                if (score < bestDistance) {
                    bestDistance = score;
                    best = candidate;
                }
            }
            if (bestDistance < Integer.MAX_VALUE) {
                return best;
            }
        }
        return midi;
    }

    /**
     * 方向步长：上行与下行分别受风格的 ascentStep 与 descentStep 限制。
     * 这一步排在最后，包住去重、跳进裁决与惯用规则，保证听感上的走向符合该风格。
     */
    private int clampDirection(int raw, int midi) {
        if (texture == Texture.PERCUSSION || texture == Texture.IMITATE || midi == REST || emittedLast == REST) {
            return midi;
        }
        com.dawnduskterminal.modules.experiment.world.music.StyleTraits traits =
                com.dawnduskterminal.modules.experiment.world.music.StyleTraits.of(style);
        int ascent = traits.ascentStep();
        int descent = traits.descentStep();
        if (midi - emittedLast <= ascent && emittedLast - midi <= descent) {
            return midi;
        }
        int best = midi;
        int bestDistance = Integer.MAX_VALUE;
        for (int index = style.lowIndex(); index <= style.highIndex(); index++) {
            int candidate = style.scale()[index];
            if (candidate - emittedLast > ascent || emittedLast - candidate > descent) {
                continue;
            }
            int distance = Math.abs(candidate - raw);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return bestDistance == Integer.MAX_VALUE ? midi : best;
    }

    /** 在所有音程修正之后检查实际音级，避免最后一次修正让两个音反复交替。 */
    private int breakPitchLoop(int midi, int leadingTone) {
        if (midi == REST || texture == Texture.PERCUSSION || texture == Texture.IMITATE || !repeatsPitch(midi)) {
            return midi;
        }
        var traits = com.dawnduskterminal.modules.experiment.world.music.StyleTraits.of(style);
        int best = midi;
        int leastOverflow = Integer.MAX_VALUE;
        int nearest = Integer.MAX_VALUE;
        for (int index = style.lowIndex(); index <= style.highIndex(); index++) {
            int candidate = style.scale()[index];
            if (repeatsPitch(candidate)) {
                continue;
            }
            // 优先在本风格的步长内变音；若其中只有两个音，则用最小的额外跳进脱离循环。
            int overflow = intervalOverflow(emittedLast, candidate, traits);
            if (leadingTone != REST) {
                overflow += intervalOverflow(candidate, leadingTone, traits);
            }
            int distance = Math.abs(candidate - midi);
            if (overflow < leastOverflow || overflow == leastOverflow && distance < nearest) {
                best = candidate;
                leastOverflow = overflow;
                nearest = distance;
            }
        }
        return best;
    }

    private static int intervalOverflow(
            int from, int to, com.dawnduskterminal.modules.experiment.world.music.StyleTraits traits) {
        int step = to - from;
        return Math.max(0, Math.max(step - traits.ascentStep(), -step - traits.descentStep()));
    }

    private boolean repeatsPitch(int midi) {
        if (samePitchClass(midi, emittedLast)) {
            return true;
        }
        return samePitchClass(emittedLast, emittedThird) && samePitchClass(midi, emittedSecond);
    }

    private static boolean samePitchClass(int first, int second) {
        return first != REST && second != REST && (first - second) % 12 == 0;
    }

    /** 相邻音级的最大半音间距：五声为三，七声多为二。 */
    public int adjacentSpan() {
        int span = 0;
        for (int i = style.lowIndex() + 1; i <= style.highIndex(); i++) {
            span = Math.max(span, Math.abs(style.scale()[i] - style.scale()[i - 1]));
        }
        return Math.max(1, Math.min(3, span));
    }

    /**
     * 在音程调整前优先保留旋律走向，并尝试避开连续同音与两音反复。
     * 打击纹理只挡连续同音，鼓点的两拍循环本来就是它的样子。
     */
    private int emissionPitch(int midi) {
        boolean melodic = texture != Texture.PERCUSSION && texture != Texture.IMITATE;
        // 暗示与实现：上一对音是大跳时，本音必须反向级进，不能顺着大跳继续冲。
        if (melodic && midi != REST && emittedLast != REST && emittedSecond != REST) {
            int leap = emittedLast - emittedSecond;
            int step = midi - emittedLast;
            if (Math.abs(leap) >= 3 && Integer.signum(step) == Integer.signum(leap) && Math.abs(step) > 2) {
                int index = style.nearestIndex(midi) - Integer.signum(leap);
                int clamped = Math.max(style.lowIndex(), Math.min(style.highIndex(), index));
                midi = style.scale()[clamped];
            }
        }
        for (int attempt = 0; attempt < 4 && midi != REST; attempt++) {
            boolean echo = midi == emittedLast;
            boolean cell = melodic
                    && emittedLast != REST
                    && emittedSecond != REST
                    && emittedThird != REST
                    && emittedThird == emittedLast
                    && emittedSecond == midi;
            if (!echo && !cell) {
                break;
            }
            midi = nudgeForEmission(midi);
        }
        return midi;
    }

    private int nudgeForEmission(int midi) {
        if (texture == Texture.PERCUSSION || texture == Texture.IMITATE) {
            int base = style.scale()[style.tonic()];
            return midi == base ? base + 1 : base;
        }
        return nudge(midi, emittedLast, emittedSecond);
    }

    /** 丢下本节余段，下一音从小节线重新进入。 */
    public void advanceToBarStart() {
        if (cursor > 0 && cursor < barMidi.length) {
            cursor = barMidi.length;
            consumed = style.barTicks();
        } else if (cursor == 0) {
            consumed = 0;
        }
    }

    public int barIndex() {
        return barIndex;
    }

    /** 当前小节的和弦根音音级序号，供调试与测试使用。 */
    public int currentChordRoot() {
        return currentRoot;
    }

    /** 当前乐句的签名，供调试与测试使用。 */
    public long phraseSignature() {
        PhraseGrammar.Plan plan = grammar.plan();
        return plan == null ? 0L : plan.signature();
    }

    /** 当前小节在乐句内的序号，零表示刚开启新乐句。 */
    public int phraseBar() {
        return grammar.bar();
    }

    public int phraseBars() {
        return grammar.bars();
    }

    public HarmonyWalk.Cadence cadence() {
        PhraseGrammar.Plan plan = grammar.plan();
        return plan == null ? HarmonyWalk.Cadence.AUTHENTIC : plan.cadence();
    }

    /** 最近构建的一小节是否开启了新乐句，供调试与测试使用。 */
    public boolean phraseStartedHere() {
        return phraseStarted;
    }

    private void buildBar() {
        RandomSource random = nextRandom();
        grammar.advance(style, random);
        PhraseGrammar.Plan plan = grammar.plan();
        phraseStarted = grammar.bar() == 0;
        int phraseBar = Mth.clamp(grammar.bar(), 0, plan.bars() - 1);
        currentRoot = plan.chordRoots()[phraseBar];
        boolean pitched = texture != Texture.PERCUSSION && texture != Texture.IMITATE;
        currentChord = HarmonyWalk.tones(style, currentRoot);
        int slots = style.slotsPerBar();
        int center = arcCenter(phraseBar, plan.bars());
        boolean themed = usesThemePhrase();
        List<int[]> notes = themed
                ? buildThemePhrase(random, plan, phraseBar)
                : switch (texture) {
                    case ARPEGGIO -> buildArpeggio(random, center, slots);
                    case SUSTAIN -> buildSustain(random, slots);
                    case PERCUSSION, IMITATE -> buildPercussion(random, slots);
                    default -> buildMelody(random, plan, phraseBar, center, style.sixteenthsPerBar());
                };
        if (texture == Texture.SUSTAIN && !themed) {
            for (int[] note : notes) {
                note[0] *= 2;
                note[1] *= 2;
            }
            if (slots == 4 && notes.size() == 2 && random.nextBoolean()) {
                int[] first = notes.getFirst();
                int[] second = notes.getLast();
                int shift = random.nextBoolean() ? 1 : -1;
                first[1] += shift;
                second[0] += shift;
                second[1] -= shift;
            }
        }
        if (texture == Texture.MELODY && !themed) {
            var traits = com.dawnduskterminal.modules.experiment.world.music.StyleTraits.of(style);
            if (traits.parallelThirds()) {
                com.dawnduskterminal.modules.experiment.world.music.Idiom.parallelThirds(notes, style);
            }
        }
        if (pitched) {
            if (!themed) {
                snapCells(notes);
            }
            ensurePeriodicRest(notes);
        } else {
            barsSinceRest = 0;
        }
        boolean phraseEnd = phraseBar == plan.bars() - 1;
        if (!themed && (texture == Texture.MELODY || texture == Texture.ARPEGGIO)) {
            notes = com.dawnduskterminal.modules.experiment.world.music.Idiom.of(style)
                    .apply(notes, style, phraseEnd);
        }
        cadenceStart = phraseEnd && pitched && !themed ? applyCadence(notes, plan.cadence()) : Integer.MAX_VALUE;
        if (texture == Texture.MELODY && phraseBar + 1 == plan.bars() / 2) {
            if (style == StyleTable.MAJOR_PENTATONIC) {
                cadenceStart = placeMelodyLanding(notes, style.midi(style.tonic() + 3));
            } else if (style == StyleTable.FRIGID && FrigidPhrasing.of(plan.motif()) == FrigidPhrasing.RESPONSE) {
                cadenceStart = placeMelodyLanding(notes, style.midi(style.tonic() + 4));
            }
        }
        commitBar(notes);
        barIndex++;
        grammar.consumeBar();
    }

    private boolean usesThemePhrase() {
        return switch (texture) {
            case MELODY -> style == StyleTable.FLOATREES || style == StyleTable.UNDERGROUND;
            case ARPEGGIO -> style == StyleTable.FLOATREES;
            case SUSTAIN -> style == StyleTable.UNDERGROUND;
            default -> false;
        };
    }

    private List<int[]> buildThemePhrase(RandomSource random, PhraseGrammar.Plan plan, int phraseBar) {
        return style == StyleTable.UNDERGROUND
                ? buildUndergroundPhrase(random, plan, phraseBar)
                : buildFloatreesPhrase(random, plan, phraseBar);
    }

    private List<int[]> buildFloatreesPhrase(RandomSource random, PhraseGrammar.Plan plan, int phraseBar) {
        int slots = style.sixteenthsPerBar();
        int root = style.tonic();
        int[] motif = plan.motif().steps();
        int orbit = Math.floorMod(plan.signature(), 5) - 2;
        int peak = plan.bars() / 2;
        int lift = 5 - 2 * Math.abs(phraseBar - peak);
        boolean rising = phraseBar < peak;
        boolean arpeggio = texture == Texture.ARPEGGIO;
        int pedal = root + orbit + lift;
        int slot = 0;
        int step = 0;
        List<int[]> notes = new ArrayList<>();
        while (slot < slots) {
            int span = arpeggio ? 1 + random.nextInt(4) : 2 + random.nextInt(5);
            int duration = Math.min(span, slots - slot);
            int offset = motif[(step + phraseBar) % motif.length];
            int sweep = rising ? step * 2 - 3 : 4 - step;
            int degree = pedal + sweep + offset;
            // 升四级在中段成为悬浮音，句末则留在高音区。
            if (step == 1 && phraseBar == peak) {
                degree = root + 3;
            } else if (slot + duration == slots && phraseBar == plan.bars() - 1) {
                degree = root + 7 + orbit;
            }
            int midi = style.midi(degree);
            boolean landing = slot + duration == slots && phraseBar == plan.bars() - 1;
            boolean breath =
                    !landing && step > 0 && !style.isBeatAtSixteenth(slot) && duration <= 3 && random.nextInt(4) == 0;
            notes.add(new int[] {
                slot,
                duration,
                breath ? REST : midi,
                breath ? 0 : (slot % 2 == 0 ? style.accentOf(slot / 2) : 68) - random.nextInt(5)
            });
            slot += duration;
            step++;
        }
        return notes;
    }

    private List<int[]> buildUndergroundPhrase(RandomSource random, PhraseGrammar.Plan plan, int phraseBar) {
        int slots = style.sixteenthsPerBar();
        int register = Math.floorMod(plan.signature(), UNDERGROUND_REGISTERS.length);
        int bass = style.midi(style.tonic()) + UNDERGROUND_REGISTERS[register];
        int tension = Math.floorMod(phraseBar + (int) (plan.signature() >>> 8), plan.bars());
        boolean close = tension >= plan.bars() / 2;
        int direction = (plan.signature() & 16) == 0 ? 1 : -1;
        int[] intervals = {0, direction, 6, 5, -2, 7};
        int slot = 0;
        int strike = 0;
        List<int[]> notes = new ArrayList<>();
        while (slot < slots) {
            int span = close ? 1 + random.nextInt(4) : 3 + random.nextInt(7);
            if (texture == Texture.SUSTAIN && strike == 0) {
                span += 2;
            }
            int duration = Math.min(slots - slot, span);
            int interval = intervals[
                    Math.floorMod(
                            plan.motif().steps()[strike % plan.motif().length()]
                                    + tension
                                    + random.nextInt(close ? 3 : 2),
                            intervals.length)];
            int midi = bass + interval;
            if (close && strike > 0 && random.nextInt(5) == 0) {
                midi += 12;
            }
            notes.add(new int[] {slot, duration, midi, close ? 73 + random.nextInt(25) : 63 + random.nextInt(17)});
            slot += duration;
            if (slot < slots && !style.isBeatAtSixteenth(slot) && (strike == 0 || random.nextBoolean())) {
                int silence = Math.min(slots - slot, 1 + random.nextInt(close ? 3 : 7));
                notes.add(new int[] {slot, silence, REST, 0});
                slot += silence;
            }
            strike++;
        }
        return notes;
    }

    /** 将乐型单元交界处的音符落到和弦音或单元终点音。 */
    private void snapCells(List<int[]> notes) {
        com.dawnduskterminal.modules.experiment.world.music.StyleTraits traits =
                com.dawnduskterminal.modules.experiment.world.music.StyleTraits.of(style);
        int cell = Math.max(1, traits.cellSlots()) * 2;
        int goal = traits.goalIndex(style);
        for (int i = 0; i < notes.size(); i++) {
            int[] row = notes.get(i);
            if (row[2] == REST) {
                continue;
            }
            int slot = row[0];
            boolean cellEnd = slot > 0 && slot % cell == 0;
            if (!cellEnd) {
                continue;
            }
            int index = style.nearestIndex(row[2]);
            if (contains(currentChord, index) || index == goal) {
                continue;
            }
            int chordIndex = nearestChord(currentChord, index);
            int target = Math.abs(style.scale()[goal] - row[2]) < Math.abs(style.scale()[chordIndex] - row[2])
                    ? goal
                    : chordIndex;
            row[2] = style.scale()[target];
        }
    }

    private List<int[]> buildMelody(
            RandomSource random, PhraseGrammar.Plan plan, int phraseBar, int center, int slots) {
        FrigidPhrasing phrasing = style == StyleTable.FRIGID ? FrigidPhrasing.of(plan.motif()) : null;
        boolean frigidAnswer = phrasing == FrigidPhrasing.RESPONSE && phraseBar == plan.bars() / 2;
        Motif motif = frigidAnswer ? plan.motif().invert() : vary(plan.motif(), phraseBar, random);
        // 长线条在隔小节的长音后接短音；短脉冲则让弱位的音跨过第二拍。
        // 其余小节继续发展原动机，句尾沿用当前乐句所选的收束。
        if (phraseBar % 2 == 0 && (phrasing == FrigidPhrasing.BROAD || phrasing == FrigidPhrasing.PULSE)) {
            int[] steps = motif.steps();
            int direction = steps[0] >= 0 ? 1 : -1;
            if (phrasing == FrigidPhrasing.BROAD) {
                int hold = 4 + Math.floorMod(steps[0] + phraseBar, 3);
                motif = new Motif(
                        new int[] {hold, 1, slots - hold - 1},
                        new int[] {steps[0], steps[0] + direction, steps[steps.length - 1]});
            } else {
                int pickup = 1 + Math.floorMod(steps[0], 2);
                motif = new Motif(
                        new int[] {pickup, 3 - pickup, 3, 2},
                        new int[] {steps[0], steps[0] + direction, steps[0], steps[steps.length - 1]});
            }
        }
        List<int[]> notes = new ArrayList<>();
        int slot = 0;
        boolean phraseStart = phraseBar == 0;
        boolean frigidQuestionEnd = phrasing == FrigidPhrasing.RESPONSE && phraseBar + 1 == plan.bars() / 2;
        int motifEnd = frigidQuestionEnd ? slots / 2 : slots;
        for (int i = 0; i < motif.length() && slot < motifEnd; i++) {
            int units = motif.sixteenths()[i];
            int duration = Math.min(Math.abs(units), motifEnd - slot);
            if (duration <= 0) {
                break;
            }
            if (units < 0) {
                notes.add(new int[] {slot, duration, REST, 0});
            } else {
                boolean strong = style.isBeatAtSixteenth(slot);
                int index = chooseIndex(
                        random, currentChord, style.fold(center + motif.steps()[i]), strong, phraseStart && i == 0);
                int midi = style.midi(index);
                push(midi);
                int accent = slot % 2 == 0 ? style.accentOf(slot / 2) : 68;
                notes.add(new int[] {slot, duration, midi, accent});
            }
            slot += duration;
        }
        if (frigidQuestionEnd) {
            int dominant = nearestOctave(style.midi(style.tonic() + 4), previousMidi);
            notes.add(new int[] {motifEnd, slots - motifEnd, dominant, style.accentOf(motifEnd / 2)});
            push(dominant);
        } else if (slot < slots) {
            // 余下的格并进最后一个音，避免在拍点补一个休止。
            if (!notes.isEmpty()) {
                notes.get(notes.size() - 1)[1] += slots - slot;
            } else {
                notes.add(new int[] {0, slots, REST, 0});
            }
        }
        return notes;
    }

    private void ensurePeriodicRest(List<int[]> notes) {
        for (int[] note : notes) {
            if (note[2] == REST) {
                barsSinceRest = 0;
                return;
            }
        }
        if (++barsSinceRest < 3) {
            return;
        }
        // 小节最后一个十六分位总在弱位。若原有音符占据该位置，保留音头并缩短时值。
        int[] last = notes.getLast();
        int lastSlot = last[0] + last[1] - 1;
        if (texture == Texture.SUSTAIN && last[1] <= 4 && notes.size() > 1) {
            notes.removeLast();
            last = notes.getLast();
            last[1] = lastSlot + 1 - last[0];
        }
        if (last[1] == 1) {
            last[2] = REST;
            last[3] = 0;
        } else {
            last[1]--;
            notes.add(new int[] {last[0] + last[1], 1, REST, 0});
        }
        barsSinceRest = 0;
    }

    private boolean isLastBeforeCadence() {
        if (cadenceStart >= barMidi.length) {
            return false;
        }
        for (int next = cursor + 1; next < cadenceStart; next++) {
            if (barMidi[next] != REST) {
                return false;
            }
        }
        return true;
    }

    private int approachLeadingTone(int midi, int leadingTone) {
        var traits = com.dawnduskterminal.modules.experiment.world.music.StyleTraits.of(style);
        if (intervalOverflow(midi, leadingTone, traits) == 0
                && (emittedLast == REST || intervalOverflow(emittedLast, midi, traits) == 0)) {
            return midi;
        }
        int best = midi;
        int bestDistance = Integer.MAX_VALUE;
        for (int index = style.lowIndex(); index <= style.highIndex(); index++) {
            int candidate = style.scale()[index];
            if (leadingTone - candidate > traits.ascentStep() || candidate - leadingTone > traits.descentStep()) {
                continue;
            }
            if (emittedLast != REST
                    && (candidate - emittedLast > traits.ascentStep()
                            || emittedLast - candidate > traits.descentStep())) {
                continue;
            }
            int distance = Math.abs(candidate - midi);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    private List<int[]> buildArpeggio(RandomSource random, int center, int slots) {
        boolean rising = random.nextBoolean();
        int start = nearestLadder(currentChord, center) + random.nextInt(5) - 2;
        int gaps = random.nextInt(1 << (slots / 2));
        List<int[]> notes = new ArrayList<>();
        int size = currentChord.length;
        for (int slot = 0; slot < slots; slot++) {
            boolean strong = style.isBeat(slot);
            boolean gap = (slot & 1) != 0 && (gaps & (1 << (slot / 2))) != 0;
            int onset = slot * 2;
            if (slot != 0 && !strong && (gap || random.nextFloat() < style.restChance())) {
                notes.add(new int[] {onset, 2, REST, 0});
                continue;
            }
            int position = rising ? start + slot : start - slot;
            int midi = style.midi(currentChord[Math.floorMod(position, size)]);
            push(midi);
            int delay = slot != 0 && random.nextBoolean() ? 1 : 0;
            if (delay != 0) {
                notes.getLast()[1]++;
            }
            notes.add(new int[] {onset + delay, 2 - delay, midi, strong ? 100 : 82});
        }
        return notes;
    }

    private List<int[]> buildSustain(RandomSource random, int slots) {
        List<int[]> notes = new ArrayList<>();
        int slot = 0;
        while (slot < slots) {
            int remaining = slots - slot;
            if (remaining == 1 && !notes.isEmpty()) {
                // 余下一格并入前一个音，避免出现一拍以内的碎音。
                notes.get(notes.size() - 1)[1] += 1;
                break;
            }
            int duration = remaining <= 3 ? remaining : (random.nextFloat() < style.longNoteRatio() ? 3 : 2);
            int position = random.nextInt(currentChord.length);
            int midi = style.midi(currentChord[position]);
            // 长音纹理同样不得连续同音：撞上了就换一个和弦音。
            if (midi == previousMidi) {
                midi = style.midi(currentChord[(position + 1) % currentChord.length]);
            }
            if (slot != 0 && random.nextFloat() < style.restChance()) {
                notes.add(new int[] {slot, duration, REST, 0});
            } else {
                push(midi);
                notes.add(new int[] {slot, duration, midi, style.accentOf(slot) - 4});
            }
            slot += duration;
        }
        return notes;
    }

    /**
     * 打击纹理在三格或四格内抽取多个节奏型，部分弱位延迟半个八分时值。
     * 首格保留重音，且每个节奏型至少保留一个空拍。
     */
    private List<int[]> buildPercussion(RandomSource random, int slots) {
        int base = style.scale()[style.tonic()];
        int cellLength = slots % 3 == 0 && random.nextBoolean() ? 3 : 4;
        int optionalHits = (1 << (cellLength - 1)) - 2;
        int pattern = ((1 + random.nextInt(optionalHits)) << 1) | 1;
        List<int[]> notes = new ArrayList<>();
        for (int slot = 0; slot < slots; slot++) {
            int cellSlot = slot % cellLength;
            int onset = slot * 2;
            if ((pattern & (1 << cellSlot)) == 0) {
                notes.add(new int[] {onset, 2, REST, 0});
                continue;
            }
            boolean accent = cellSlot == 0;
            int offset = accent ? 0 : (random.nextBoolean() ? 1 : -1);
            int midi = base + offset;
            if (midi == previousMidi) {
                midi = base + (offset == 0 ? (random.nextBoolean() ? 1 : -1) : -offset);
            }
            push(midi);
            int delay = !accent && random.nextBoolean() ? 1 : 0;
            if (delay != 0) {
                notes.add(new int[] {onset, delay, REST, 0});
            }
            notes.add(new int[] {onset + delay, 2 - delay, midi, accent ? 100 : 66});
        }
        return notes;
    }

    /** 将最后一个发声音落到就近八度的目标音，并交给发音阶段保护。 */
    private int placeMelodyLanding(List<int[]> notes, int destination) {
        int last = -1;
        int reference = emittedLast;
        for (int i = notes.size() - 1; i >= 0; i--) {
            int pitch = notes.get(i)[2];
            if (pitch == REST) {
                continue;
            }
            if (last >= 0) {
                reference = pitch;
                break;
            }
            last = i;
        }
        if (last < 0) {
            return Integer.MAX_VALUE;
        }
        notes.get(last)[2] = nearestOctave(destination, reference);
        return last;
    }

    private int applyCadence(List<int[]> notes, HarmonyWalk.Cadence cadence) {
        int tonic = style.midi(style.tonic());
        // 五声音阶以第五个音作替代落点，避免按七声音阶的下标跨回主音。
        int alternateDegree = style.degreesPerOctave() == 5 ? 4 : 5;
        int destination =
                cadence == HarmonyWalk.Cadence.DECEPTIVE ? style.midi(style.tonic() + alternateDegree) : tonic;
        boolean explicitLeadingTone = cadence == HarmonyWalk.Cadence.AUTHENTIC && style.leadingTone() >= 0;
        if (!explicitLeadingTone && texture == Texture.MELODY) {
            return placeMelodyLanding(notes, destination);
        }
        int last = -1;
        int penult = -1;
        for (int i = notes.size() - 1; i >= 0; i--) {
            if (notes.get(i)[2] == REST) {
                continue;
            }
            if (last < 0) {
                last = i;
            } else {
                penult = i;
                break;
            }
        }
        if (penult < 0 && last >= 0 && explicitLeadingTone) {
            int[] closing = notes.get(last);
            if (closing[1] > 1) {
                // 单个长音也可先分出一个短导音，再落到主音。
                int lead = Math.min(2, closing[1] - 1);
                notes.add(last, new int[] {closing[0], lead, closing[2], closing[3]});
                closing[0] += lead;
                closing[1] -= lead;
                penult = last;
                last++;
            }
        }
        if (penult < 0) {
            return Integer.MAX_VALUE;
        }
        int before = penult > 0 ? notes.get(penult - 1)[2] : (previousMidi == REST ? tonic : previousMidi);
        int target = style.nearestIndex(before);
        int penultMidi;
        int lastMidi;
        switch (cadence) {
            case AUTHENTIC -> {
                penultMidi =
                        style.leadingTone() >= 0 ? style.leadingTone() : style.midi(nearestChord(currentChord, target));
                lastMidi = tonic;
            }
            case PLAGAL -> {
                penultMidi = style.midi(nearestChord(currentChord, target));
                lastMidi = tonic;
            }
            default -> {
                penultMidi = style.midi(nearestChord(currentChord, target));
                lastMidi = destination;
            }
        }
        notes.get(penult)[2] = penultMidi;
        notes.get(last)[2] = lastMidi;
        if (explicitLeadingTone && penult == 0 && emittedLast != REST) {
            int approach = approachLeadingTone(emittedLast, penultMidi);
            int[] lead = notes.get(penult);
            if (approach != emittedLast && lead[1] > 1) {
                // 前一小节与导音距离过大时，从导音的时值中分出一个经过音。
                int span = lead[1] / 2;
                notes.add(0, new int[] {lead[0], span, approach, lead[3]});
                lead[0] += span;
                lead[1] -= span;
                penult++;
            }
        }
        return explicitLeadingTone ? penult : Integer.MAX_VALUE;
    }

    private int nearestOctave(int pitch, int reference) {
        int closest = pitch;
        for (int index = style.lowIndex(); index <= style.highIndex(); index++) {
            int candidate = style.scale()[index];
            if (samePitchClass(candidate, pitch) && Math.abs(candidate - reference) < Math.abs(closest - reference)) {
                closest = candidate;
            }
        }
        return closest;
    }

    private Motif vary(Motif motif, int phraseBar, RandomSource random) {
        // 起句与第三小节共用节奏骨架，第三小节以倒影回应起句。
        if (phraseBar == 0 || phraseBar == 2) {
            return phraseBar == 0 ? motif : motif.invert();
        }
        Motif varied = motif;
        if (phraseBar > 0) {
            if (random.nextFloat() < 0.5F) {
                varied = PhraseGrammar.drawMotif(style, random);
            } else {
                varied = switch (phraseBar % 4) {
                    case 1 -> motif.transpose(random.nextBoolean() ? 2 : -2);
                    case 2 -> motif.invert();
                    case 3 -> motif.rotate();
                    default -> motif;
                };
            }
        }
        if (varied.slots() != style.sixteenthsPerBar()) {
            return motif;
        }
        if (random.nextFloat() < style.ornamentChance()) {
            varied = varied.ornament(random.nextInt(varied.length()), 1, random.nextBoolean() ? 1 : -1);
        }
        if (varied.slots() != style.sixteenthsPerBar()) {
            return motif;
        }
        // 变形不得把休止挪到拍点上。
        return restsOffBeat(varied) ? varied : motif;
    }

    /** 休止是否全部落在弱拍。 */
    private boolean restsOffBeat(Motif motif) {
        int slot = 0;
        for (int units : motif.sixteenths()) {
            if (units < 0 && style.isBeatAtSixteenth(slot)) {
                return false;
            }
            slot += Math.abs(units);
        }
        return true;
    }

    private int chooseIndex(RandomSource random, int[] chord, int target, boolean strong, boolean phraseStart) {
        for (int attempt = 0; attempt < 3; attempt++) {
            int limit = (strong ? style.strongStep() : style.weakStep()) << attempt;
            int best = pick(random, chord, target, strong, phraseStart, limit);
            if (best >= 0) {
                return best;
            }
        }
        int fallback = strong ? nearestChord(chord, target) : style.nearestIndex(style.midi(target));
        if (previousMidi != REST && style.scale()[fallback] == previousMidi) {
            int alternate = fallback + (random.nextBoolean() ? 1 : -1);
            if (alternate >= style.lowIndex() && alternate <= style.highIndex()) {
                fallback = alternate;
            }
        }
        return fallback;
    }

    /** 在给定的半音步长内挑一个音级；挑不到返回 -1。 */
    private int pick(RandomSource random, int[] chord, int target, boolean strong, boolean phraseStart, int limit) {
        int best = -1;
        int bestScore = Integer.MAX_VALUE;
        for (int index = style.lowIndex(); index <= style.highIndex(); index++) {
            if (strong && !contains(chord, index)) {
                continue;
            }
            int midi = style.scale()[index];
            // 连续同音与「甲乙甲乙」的两音细胞反复都挡掉。
            if (isEcho(midi)) {
                continue;
            }
            int step = previousMidi == REST ? 0 : Math.abs(midi - previousMidi);
            if (!phraseStart && previousMidi != REST) {
                com.dawnduskterminal.modules.experiment.world.music.StyleTraits traits =
                        com.dawnduskterminal.modules.experiment.world.music.StyleTraits.of(style);
                int directional = midi >= previousMidi ? traits.ascentStep() : traits.descentStep();
                if (step > Math.min(limit, directional)) {
                    continue;
                }
            }
            int score = phraseStart
                    ? Math.abs(index - target) * 4 + random.nextInt(2)
                    : step * 3 + Math.abs(index - target) + random.nextInt(2);
            // 暗示与实现：大跳之后必须反向级进，这是让旋律听起来"顺"的通行做法。
            if (previousMidi != REST && Math.abs(lastInterval) >= 3) {
                boolean opposite = Integer.signum(midi - previousMidi) != Integer.signum(lastInterval);
                if (!opposite && step > 2) {
                    continue;
                }
                score += opposite ? -8 : 10;
                score += step <= 2 ? 0 : 4;
            }
            // 驻留音：各风格的支点音，靠近它的候选优先。
            score += Math.abs(index
                    - com.dawnduskterminal.modules.experiment.world.music.StyleTraits.of(style)
                            .dwellIndex(style));
            if (score < bestScore) {
                bestScore = score;
                best = index;
            }
        }
        return best;
    }

    /** 该音高会不会造成音符层面的复读。 */
    private boolean isEcho(int midi) {
        if (midi == previousMidi) {
            return true;
        }
        return previousMidi != REST
                && previousMidi2 != REST
                && previousMidi3 != REST
                && previousMidi == previousMidi3
                && midi == previousMidi2;
    }

    private void push(int midi) {
        lastInterval = previousMidi == REST || midi == REST ? 0 : midi - previousMidi;
        previousMidi3 = previousMidi2;
        previousMidi2 = previousMidi;
        previousMidi = midi;
    }

    private int nearestChord(int[] chord, int target) {
        int best = style.fold(chord[0]);
        int bestDistance = Integer.MAX_VALUE;
        for (int tone : chord) {
            int index = style.fold(tone);
            int distance = Math.abs(index - target);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = index;
            }
        }
        return best;
    }

    private static boolean contains(int[] values, int value) {
        for (int candidate : values) {
            if (candidate == value) {
                return true;
            }
        }
        return false;
    }

    private static int nearestLadder(int[] ladder, int target) {
        int best = 0;
        int bestDistance = Integer.MAX_VALUE;
        for (int i = 0; i < ladder.length; i++) {
            int distance = Math.abs(ladder[i] - target);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        return best;
    }

    private int arcCenter(int phraseBar, int bars) {
        float position = bars <= 1 ? 0.0F : (float) phraseBar / (bars - 1);
        float shape = 0.02F + 0.98F * (float) Math.sin(Math.PI * position);
        int low = style.lowIndex();
        int high = style.highIndex();
        return low + Math.round(shape * (high - low));
    }

    private void commitBar(List<int[]> notes) {
        int size = notes.size();
        barMidi = new int[size];
        barTicks = new int[size];
        barIntensity = new int[size];
        for (int i = 0; i < size; i++) {
            int[] note = notes.get(i);
            barMidi[i] = note[2];
            barIntensity[i] = note[3];
            barTicks[i] = style.tickAtSixteenth(note[0] + note[1]) - style.tickAtSixteenth(note[0]);
        }
        // 兜底去重：收束改写与鼓点换音都可能绕过选择逻辑，这里按实际发出顺序再筛两遍。
        // 打击纹理在生成阶段已经避开同音，且音高必须留在窄带里，不能在这里挪音级。
        boolean strict = texture != Texture.PERCUSSION && texture != Texture.IMITATE && !usesThemePhrase();
        for (int pass = 0; strict && pass < 2; pass++) {
            int carried = previousMidi;
            for (int i = 0; i < size; i++) {
                if (barMidi[i] == REST) {
                    continue;
                }
                int nextRaw = i + 1 < size ? barMidi[i + 1] : REST;
                if (i < cadenceStart && barMidi[i] == carried) {
                    barMidi[i] = nudge(barMidi[i], carried, nextRaw);
                }
                carried = barMidi[i];
            }
        }
        // 以本小节实际发出的最后三个音重建历史，收束改写也会被记进来。
        int[] tail = new int[HISTORY_DEPTH];
        int filled = 0;
        for (int i = size - 1; i >= 0 && filled < HISTORY_DEPTH; i--) {
            if (barMidi[i] != REST) {
                tail[filled++] = barMidi[i];
            }
        }
        previousMidi = filled > 0 ? tail[0] : REST;
        previousMidi2 = filled > 1 ? tail[1] : REST;
        previousMidi3 = filled > 2 ? tail[2] : REST;
        lastInterval = filled >= 2 ? tail[0] - tail[1] : 0;
        cursor = 0;
        consumed = 0;
    }

    /** 取一个与左右都不同的音级，用于兜底去重。 */
    private int nudge(int midi, int left, int right) {
        int index = style.nearestIndex(midi);
        for (int step : new int[] {1, -1, 2, -2}) {
            int value = style.scale()[style.fold(index + step)];
            if (value != midi && value != left && value != right) {
                return value;
            }
        }
        return midi;
    }

    private RandomSource nextRandom() {
        RandomSource random = RandomSource.create(randomState);
        randomState = random.nextLong();
        return random;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Style", style.name());
        tag.putString("Texture", texture.name());
        tag.putLong("RandomState", randomState);
        tag.putIntArray("BarMidi", barMidi);
        tag.putIntArray("BarTicks", barTicks);
        tag.putIntArray("BarIntensity", barIntensity);
        tag.putInt("Cursor", cursor);
        tag.putInt("Consumed", consumed);
        tag.putInt("BarIndex", barIndex);
        tag.putInt("BarsSinceRest", barsSinceRest);
        tag.putInt("CadenceStart", cadenceStart);
        tag.putInt("Previous", previousMidi);
        tag.putInt("Previous2", previousMidi2);
        tag.putInt("Previous3", previousMidi3);
        tag.putInt("EmittedLast", emittedLast);
        tag.putInt("EmittedSecond", emittedSecond);
        tag.putInt("EmittedThird", emittedThird);
        tag.put("Grammar", grammar.save());
        return tag;
    }

    public void load(CompoundTag tag) {
        reset(tag.getLong("RandomState"));
        StyleProfile stored = StyleTable.byName(tag.getString("Style"));
        if (stored != null) {
            style = stored;
        }
        try {
            texture = Texture.valueOf(tag.getString("Texture"));
        } catch (IllegalArgumentException ignored) {
            texture = Texture.MELODY;
        }
        barMidi = tag.getIntArray("BarMidi");
        barTicks = tag.getIntArray("BarTicks");
        barIntensity = tag.getIntArray("BarIntensity");
        if (barTicks.length != barMidi.length) {
            barMidi = new int[0];
            barTicks = new int[0];
            barIntensity = new int[0];
        }
        if (barIntensity.length != barMidi.length) {
            barIntensity = new int[barMidi.length];
            for (int i = 0; i < barIntensity.length; i++) {
                barIntensity[i] = 90;
            }
        }
        cursor = Mth.clamp(tag.getInt("Cursor"), 0, barMidi.length);
        consumed = Mth.clamp(tag.getInt("Consumed"), 0, style.barTicks());
        barIndex = tag.getInt("BarIndex");
        barsSinceRest = tag.getInt("BarsSinceRest");
        cadenceStart = tag.contains("CadenceStart") ? tag.getInt("CadenceStart") : Integer.MAX_VALUE;
        previousMidi = tag.contains("Previous") ? tag.getInt("Previous") : REST;
        previousMidi2 = tag.contains("Previous2") ? tag.getInt("Previous2") : REST;
        previousMidi3 = tag.contains("Previous3") ? tag.getInt("Previous3") : REST;
        lastInterval = previousMidi == REST || previousMidi2 == REST ? 0 : previousMidi - previousMidi2;
        emittedLast = tag.contains("EmittedLast") ? tag.getInt("EmittedLast") : REST;
        emittedSecond = tag.contains("EmittedSecond") ? tag.getInt("EmittedSecond") : REST;
        emittedThird = tag.contains("EmittedThird") ? tag.getInt("EmittedThird") : REST;
        grammar.load(tag.getCompound("Grammar"));
        PhraseGrammar.Plan plan = grammar.plan();
        if (plan != null && grammar.bar() > 0) {
            currentRoot = plan.chordRoots()[grammar.bar() - 1];
            currentChord = HarmonyWalk.tones(style, currentRoot);
        }
    }

    /** 一个音：MIDI 编号、时值与力度；休止用 {@link #REST} 表示。 */
    public record Note(int midi, int ticks, float intensity) {}
}
