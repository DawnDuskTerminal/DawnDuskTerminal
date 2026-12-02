package com.dawnduskterminal.modules.experiment.world.music;

import java.util.List;

/**
 * 各风格的三到四条惯用规则。
 * <p>
 * 风格不能只靠音阶与速度：中东的走向、蓝调的蓝音与起句、俄式的终止都要写进生成过程。
 * 这里只写规则，不写任何现成旋律。
 */
public enum Idiom {
    /** 无附加规则。 */
    PLAIN,
    /** 俄式：句尾落到主音或属音。 */
    RUSSIAN,
    /** 中东：大跳之后立即反向级进，形成装饰性的回落。 */
    MAQAM,
    /** 蓝调：小节头优先落在降三、降五、降七。 */
    BLUES;

    public static Idiom of(StyleProfile style) {
        return switch (style.name()) {
            case "frigid" -> RUSSIAN;
            case "desert" -> MAQAM;
            case "swamp" -> BLUES;
            default -> PLAIN;
        };
    }

    /** 在一小节生成完之后修正：只调整已生成的音，不新增素材。 */
    public List<int[]> apply(List<int[]> notes, StyleProfile style, boolean phraseEnd) {
        if (notes.isEmpty()) {
            return notes;
        }
        switch (this) {
            case RUSSIAN -> {
                if (phraseEnd) {
                    landOnTonalDegree(notes, style);
                }
            }
            case BLUES -> startOnBlueDegree(notes, style);
            case MAQAM -> repairLeap(notes, style);
            default -> {}
        }
        return notes;
    }

    /** 句尾音移到最近的主音、属音或中音。 */
    private static void landOnTonalDegree(List<int[]> notes, StyleProfile style) {
        for (int i = notes.size() - 1; i >= 0; i--) {
            if (notes.get(i)[2] != com.dawnduskterminal.modules.experiment.world.Experiment056Melody.REST) {
                int[] targets = {
                    style.scale()[style.tonic()],
                    style.scale()[Math.min(style.scale().length - 1, style.tonic() + 4)],
                    style.scale()[Math.min(style.scale().length - 1, style.tonic() + 2)]
                };
                int best = notes.get(i)[2];
                int bestDistance = Integer.MAX_VALUE;
                for (int target : targets) {
                    int distance = Math.abs(target - notes.get(i)[2]);
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = target;
                    }
                }
                notes.get(i)[2] = best;
                return;
            }
        }
    }

    /** 小节头优先落到降三、降五、降七。 */
    private static void startOnBlueDegree(List<int[]> notes, StyleProfile style) {
        for (int[] row : notes) {
            if (row[2] == com.dawnduskterminal.modules.experiment.world.Experiment056Melody.REST) {
                continue;
            }
            int[] blue = {
                style.scale()[Math.min(style.scale().length - 1, style.tonic() + 2)],
                style.scale()[Math.min(style.scale().length - 1, style.tonic() + 4)],
                style.scale()[Math.min(style.scale().length - 1, style.tonic() + 6)]
            };
            int best = row[2];
            int bestDistance = Integer.MAX_VALUE;
            for (int target : blue) {
                int distance = Math.abs(target - row[2]);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = target;
                }
            }
            row[2] = best;
            return;
        }
    }

    /** 安第斯：连续上行时优先三度平行，这是该风格最容易被听出的织体。 */
    public static void parallelThirds(List<int[]> notes, StyleProfile style) {
        for (int i = 1; i < notes.size(); i++) {
            int previous = notes.get(i - 1)[2];
            int current = notes.get(i)[2];
            if (previous == com.dawnduskterminal.modules.experiment.world.Experiment056Melody.REST
                    || current == com.dawnduskterminal.modules.experiment.world.Experiment056Melody.REST) {
                continue;
            }
            if (current <= previous) {
                continue;
            }
            int index = style.nearestIndex(previous) + 2;
            if (index > style.highIndex()) {
                continue;
            }
            notes.get(i)[2] = style.scale()[index];
            return;
        }
    }

    /** 大跳之后补一个反向级进。 */
    private static void repairLeap(List<int[]> notes, StyleProfile style) {
        for (int i = 1; i < notes.size(); i++) {
            int previous = notes.get(i - 1)[2];
            int current = notes.get(i)[2];
            if (previous == com.dawnduskterminal.modules.experiment.world.Experiment056Melody.REST
                    || current == com.dawnduskterminal.modules.experiment.world.Experiment056Melody.REST) {
                continue;
            }
            if (Math.abs(current - previous) < 3) {
                continue;
            }
            int direction = Integer.signum(previous - current);
            int steps = direction >= 0 ? 1 : -1;
            int index = style.nearestIndex(current);
            int repaired = Math.max(style.lowIndex(), Math.min(style.highIndex(), index + steps));
            notes.get(i)[2] = style.scale()[repaired];
            return;
        }
    }
}
