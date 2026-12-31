package com.dawnduskterminal.modules.experiment.e056.music;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 乐句语法：决定句子多长、怎么收束、动机长什么样，并执行重复政策。
 * <p>
 * 允许的重复是「句内动机重复」与「乐句再现」；禁止的是原样复读且没有终点。
 * 签名相同的乐句在最近的历史里出现到 {@link #REPEAT_LIMIT} 次时，强制改写动机。
 */
public final class PhraseGrammar {
    public record Plan(int bars, HarmonyWalk.Cadence cadence, int[] chordRoots, Motif motif, long signature) {}

    private static final int HISTORY = 64;
    private static final int REPEAT_LIMIT = 3;
    private static final int MAX_ATTEMPTS = 6;
    private static final int[] DURATIONS = {1, 2, 3, 4, 6, 8};
    private static final int[] STEPS = {0, 1, 1, -1, -1, 2, 2, -2, 3, -3};

    private final long[] history = new long[HISTORY];
    // 只统计环形历史窗口内的出现次数；同一签名可能重复，淘汰一项时只能扣除一次。
    private final Map<Long, Integer> seen = new LinkedHashMap<>();
    private int historyCursor;
    private int historyCount;
    private long previousSignature;

    private Plan plan;
    private int bar;
    private Motif lastMotif;

    public Plan plan() {
        return plan;
    }

    public int bar() {
        return bar;
    }

    public int bars() {
        return plan == null ? 0 : plan.bars();
    }

    public void reset() {
        Arrays.fill(history, 0L);
        seen.clear();
        historyCursor = 0;
        historyCount = 0;
        previousSignature = 0L;
        plan = null;
        bar = 0;
        lastMotif = null;
    }

    /** 进入下一小节；必要时开启新乐句。 */
    public void advance(StyleProfile style, RandomSource random) {
        if (plan == null || bar >= plan.bars()) {
            plan = draw(style, random);
            bar = 0;
        }
    }

    public void consumeBar() {
        bar++;
    }

    private Plan draw(StyleProfile style, RandomSource random) {
        Plan chosen = null;
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            int bars = pickBars(random);
            HarmonyWalk.Cadence cadence = pickCadence(random);
            Motif motif = drawMotif(style, random);
            if (lastMotif != null && random.nextFloat() < 0.25F) {
                // 乐句再现：动机原样回来，和弦进行重新走，属于允许的重复。
                motif = lastMotif.transpose(random.nextBoolean() ? 0 : 2);
                if (motif.slots() != style.sixteenthsPerBar()) {
                    motif = lastMotif;
                }
            }
            int[] roots = HarmonyWalk.drawPhrase(style, random, bars, cadence, motif);
            long signature = signature(bars, cadence, motif, roots);
            chosen = new Plan(bars, cadence, roots, motif, signature);
            boolean recentRepeat = seen.getOrDefault(signature, 0) >= REPEAT_LIMIT;
            boolean sameAsPrevious = historyCount > 0 && signature == previousSignature;
            if (!recentRepeat && !sameAsPrevious) {
                break;
            }
        }
        // 候选仍达到重复上限时，尝试移调动机。
        for (int guard = 0;
                chosen != null && seen.getOrDefault(chosen.signature(), 0) >= REPEAT_LIMIT && guard < 8;
                guard++) {
            Motif shifted = chosen.motif().transpose(guard % 2 == 0 ? 1 : -1);
            int[] roots = chosen.chordRoots();
            chosen = new Plan(
                    chosen.bars(),
                    chosen.cadence(),
                    roots,
                    shifted,
                    signature(chosen.bars(), chosen.cadence(), shifted, roots));
        }
        if (chosen != null) {
            remember(chosen.signature());
            lastMotif = chosen.motif();
        }
        return chosen;
    }

    private void remember(long signature) {
        if (historyCount == HISTORY) {
            long expired = history[historyCursor];
            seen.computeIfPresent(expired, (key, count) -> count == 1 ? null : count - 1);
        }
        history[historyCursor] = signature;
        historyCursor = (historyCursor + 1) % HISTORY;
        historyCount = Math.min(historyCount + 1, HISTORY);
        previousSignature = signature;
        seen.merge(signature, 1, Integer::sum);
    }

    private static int pickBars(RandomSource random) {
        int roll = random.nextInt(10);
        if (roll < 5) {
            return 4;
        }
        return roll < 8 ? 6 : 8;
    }

    private static HarmonyWalk.Cadence pickCadence(RandomSource random) {
        int roll = random.nextInt(4);
        return switch (roll) {
            case 0 -> HarmonyWalk.Cadence.PLAGAL;
            case 1 -> HarmonyWalk.Cadence.DECEPTIVE;
            default -> HarmonyWalk.Cadence.AUTHENTIC;
        };
    }

    public static Motif drawMotif(StyleProfile style, RandomSource random) {
        Motif motif = drawRawMotif(style, random);
        // 小节内的两音细胞反复听起来像卡带，重抽到不成细胞为止。
        for (int attempt = 0; attempt < 4 && repeatsCell(motif); attempt++) {
            motif = drawRawMotif(style, random);
        }
        return motif;
    }

    private static boolean repeatsCell(Motif motif) {
        int[] rhythm = motif.sixteenths();
        int[] steps = motif.steps();
        int length = rhythm.length;
        if (length >= 2 && period(rhythm, 1) && period(steps, 1)) {
            return true;
        }
        return length >= 4 && period(rhythm, 2) && period(steps, 2);
    }

    private static boolean period(int[] values, int period) {
        for (int i = period; i < values.length; i++) {
            if (values[i] != values[i - period]) {
                return false;
            }
        }
        return true;
    }

    private static Motif drawRawMotif(StyleProfile style, RandomSource random) {
        int slots = style.sixteenthsPerBar();
        int[] rhythm = new int[slots];
        int slot = 0;
        int count = 0;
        // 寒带乐句可将第一拍分成两个音，第二拍继续自由生成。
        if (style == StyleTable.FRIGID && random.nextBoolean()) {
            int first = 1 + random.nextInt(3);
            rhythm[count++] = first;
            rhythm[count++] = 4 - first;
            slot = 4;
        }
        while (slot < slots) {
            int nextBeat = slot + 1;
            while (nextBeat < slots && !style.isBeatAtSixteenth(nextBeat)) {
                nextBeat++;
            }
            int previous = count > 0 ? Math.abs(rhythm[count - 1]) : 0;
            int duration = pickDuration(style, random, slot, nextBeat, previous);
            boolean rest = slot != 0
                    && !style.isBeatAtSixteenth(slot)
                    && duration <= nextBeat - slot
                    && slot + duration < slots
                    && random.nextFloat() < style.restChance();
            rhythm[count++] = rest ? -duration : duration;
            slot += duration;
        }
        int[] contour = new int[count];
        for (int i = 0; i < count; i++) {
            contour[i] = STEPS[random.nextInt(STEPS.length)];
        }
        if (style == StyleTable.FRIGID && count > 1) {
            // 起句以相邻音级或三度唱出，答句复用节奏时可以倒转方向。
            int direction = random.nextBoolean() ? 1 : -1;
            contour[1] = contour[0] + direction * (1 + random.nextInt(2));
        }
        return new Motif(Arrays.copyOf(rhythm, count), contour);
    }

    /** 按拍位、上一个时值与剩余位置，对能够落入小节的时值加权。 */
    private static int pickDuration(StyleProfile style, RandomSource random, int slot, int nextBeat, int previous) {
        boolean onBeat = style.isBeatAtSixteenth(slot);
        int remaining = style.sixteenthsPerBar() - slot;
        float longBias = style.longNoteRatio();
        float[] weights = {
            onBeat ? 0.12F : 0.32F, 1.5F, onBeat ? 0.34F : 0.21F, 0.7F, 0.08F + 0.5F * longBias, 0.02F + 0.3F * longBias
        };
        if (previous == 1) {
            weights[0] *= 0.60F;
        }
        // 寒带常以附点接短音，干旱档在弱位加花，潮湿档保留摇摆八分的律动。
        if (style == StyleTable.FRIGID) {
            weights[2] *= onBeat ? 2.4F : 1.0F;
            weights[0] *= previous == 3 ? 3.0F : 1.0F;
        } else if (style == StyleTable.DESERT && !onBeat) {
            weights[0] *= 2.4F;
        } else if (style == StyleTable.SWAMP) {
            weights[1] *= 1.6F;
        }
        float total = 0;
        for (int i = 0; i < DURATIONS.length && DURATIONS[i] <= remaining; i++) {
            if (slot + DURATIONS[i] == nextBeat) {
                weights[i] *= 1.45F;
            }
            total += weights[i];
        }
        float roll = random.nextFloat() * total;
        for (int i = 0; i < DURATIONS.length && DURATIONS[i] <= remaining; i++) {
            roll -= weights[i];
            if (roll < 0) {
                return DURATIONS[i];
            }
        }
        return 1;
    }

    static long signature(int bars, HarmonyWalk.Cadence cadence, Motif motif, int[] roots) {
        long hash = 0x9E3779B97F4A7C15L;
        hash = mix(hash, bars);
        hash = mix(hash, cadence.ordinal());
        for (int duration : motif.sixteenths()) {
            hash = mix(hash, duration);
        }
        for (int step : motif.steps()) {
            hash = mix(hash, step);
        }
        for (int root : roots) {
            hash = mix(hash, root);
        }
        return hash;
    }

    private static long mix(long hash, int value) {
        long mixed = hash ^ (value * 0x100000001B3L);
        mixed *= 0xFF51AFD7ED558CCDL;
        mixed ^= mixed >>> 33;
        return mixed;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Bar", bar);
        tag.putLong("Previous", previousSignature);
        tag.putLongArray("History", Arrays.copyOf(history, HISTORY));
        tag.putInt("HistoryCursor", historyCursor);
        tag.putInt("HistoryCount", historyCount);
        if (plan != null) {
            tag.putInt("Bars", plan.bars());
            tag.putInt("Cadence", plan.cadence().ordinal());
            tag.putIntArray("Roots", plan.chordRoots());
            tag.putIntArray("Sixteenths", plan.motif().sixteenths());
            tag.putIntArray("Steps", plan.motif().steps());
            tag.putLong("Signature", plan.signature());
            if (lastMotif != null) {
                tag.putIntArray("LastSixteenths", lastMotif.sixteenths());
                tag.putIntArray("LastSteps", lastMotif.steps());
            }
        }
        return tag;
    }

    public void load(CompoundTag tag) {
        reset();
        if (!tag.contains("Bars")) {
            return;
        }
        int[] sixteenths = readRhythm(tag, "Sixteenths", "Eighths");
        int[] steps = tag.getIntArray("Steps");
        if (sixteenths.length == 0 || sixteenths.length != steps.length) {
            return;
        }
        Motif motif = new Motif(sixteenths, steps);
        int bars = Math.max(1, tag.getInt("Bars"));
        int[] roots = tag.getIntArray("Roots");
        if (roots.length != bars) {
            return;
        }
        HarmonyWalk.Cadence cadence =
                HarmonyWalk.Cadence.values()[Math.floorMod(tag.getInt("Cadence"), HarmonyWalk.Cadence.values().length)];
        plan = new Plan(bars, cadence, roots, motif, tag.getLong("Signature"));
        bar = Math.clamp(tag.getInt("Bar"), 0, bars);
        previousSignature = tag.getLong("Previous");
        long[] stored = tag.getLongArray("History");
        System.arraycopy(stored, 0, history, 0, Math.min(stored.length, HISTORY));
        historyCursor = Math.floorMod(tag.getInt("HistoryCursor"), HISTORY);
        historyCount = Math.clamp(tag.getInt("HistoryCount"), 0, Math.min(stored.length, HISTORY));
        for (int i = 0; i < historyCount; i++) {
            seen.merge(history[i], 1, Integer::sum);
        }
        int[] lastSixteenths = readRhythm(tag, "LastSixteenths", "LastEighths");
        int[] lastSteps = tag.getIntArray("LastSteps");
        if (lastSixteenths.length > 0 && lastSixteenths.length == lastSteps.length) {
            lastMotif = new Motif(lastSixteenths, lastSteps);
        }
    }

    private static int[] readRhythm(CompoundTag tag, String key, String oldKey) {
        if (tag.contains(key)) {
            return tag.getIntArray(key);
        }
        int[] rhythm = tag.getIntArray(oldKey);
        for (int i = 0; i < rhythm.length; i++) {
            rhythm[i] *= 2;
        }
        return rhythm;
    }
}
