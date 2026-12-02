package com.dawnduskterminal.modules.experiment.world.music;

/**
 * 一个风格的全部参数：音阶、拍号、音区、节奏与装饰倾向。
 * <p>
 * 音阶是按八度重复排布的 MIDI 数组，长度是 {@code degreesPerOctave} 的整数倍；
 * 和弦不单独存，由音级序号加 {@link #chordOffsets()} 推出，因此调式曲风与五声曲风共用同一套推导。
 * 实例不可变，可以作为 Map 的键值长期持有。
 */
public record StyleProfile(
        String name,
        int[] scale,
        int tonic,
        int degreesPerOctave,
        int[] chordOffsets,
        int[] beatSlots,
        int slotsPerBar,
        int eighthTicks,
        int lowIndex,
        int highIndex,
        int strongStep,
        int weakStep,
        float longNoteRatio,
        float restChance,
        float ornamentChance,
        int leadingTone,
        boolean swing,
        Texture defaultTexture) {

    public StyleProfile {
        if (degreesPerOctave <= 0) {
            throw new IllegalArgumentException(name + ": 每八度音级数必须为正");
        }
        if (scale.length < 2 * degreesPerOctave) {
            throw new IllegalArgumentException(name + ": 音阶不足两个八度");
        }
        if (tonic < 0 || tonic >= scale.length) {
            throw new IllegalArgumentException(name + ": 主音越界");
        }
        if (lowIndex < 0 || highIndex >= scale.length || lowIndex >= highIndex) {
            throw new IllegalArgumentException(name + ": 音区越界");
        }
        if (leadingTone >= 0 && (leadingTone < scale[0] || leadingTone > scale[scale.length - 1])) {
            throw new IllegalArgumentException(name + ": 导音越界");
        }
        if (chordOffsets.length == 0 || beatSlots.length == 0) {
            throw new IllegalArgumentException(name + ": 和弦音或拍点为空");
        }
        if (slotsPerBar <= 0 || eighthTicks <= 0) {
            throw new IllegalArgumentException(name + ": 拍号非法");
        }
    }

    /** 一小节占多少游戏刻。 */
    public int barTicks() {
        return slotsPerBar * eighthTicks;
    }

    public int sixteenthsPerBar() {
        return slotsPerBar * 2;
    }

    public boolean isBeatAtSixteenth(int slot) {
        return slot % 2 == 0 && isBeat(slot / 2);
    }

    public int tickAtSixteenth(int slot) {
        int eighth = slot / 2;
        int tick = tickAtEighth(eighth);
        return slot % 2 == 0 ? tick : (tick + tickAtEighth(eighth + 1) + 1) / 2;
    }

    private int tickAtEighth(int slot) {
        int offset = swing && slot % 2 == 1 ? 1 : 0;
        return slot * eighthTicks + offset;
    }

    /** 把音级序号折回可发声的音区，越界时按整八度平移。 */
    public int fold(int index) {
        int value = index;
        while (value > highIndex) {
            value -= degreesPerOctave;
        }
        while (value < lowIndex) {
            value += degreesPerOctave;
        }
        return value;
    }

    public int midi(int index) {
        return scale[fold(index)];
    }

    /** 该八分位置是否落在拍点上。 */
    /**
     * 节拍层级：0 小节头，1 次强拍，2 拍点，3 弱位。
     * 力度与音高选择都按层级加权，音乐才有"重—轻"的层次，而不是两档。
     */
    public int beatLevel(int slot) {
        int within = Math.floorMod(slot, slotsPerBar);
        if (within == 0) {
            return 0;
        }
        if (isBeat(within)) {
            return 1;
        }
        return within % 2 == 0 ? 2 : 3;
    }

    /** 层级对应的力度：小节头一百，次强拍九十，拍点八十，弱位七十。 */
    public int accentOf(int slot) {
        return switch (beatLevel(slot)) {
            case 0 -> 100;
            case 1 -> 90;
            case 2 -> 80;
            default -> 70;
        };
    }

    public boolean isBeat(int slot) {
        for (int beat : beatSlots) {
            if (beat == slot) {
                return true;
            }
        }
        return false;
    }

    /** 离给定 MIDI 最近的音级序号，用于把外部音高拉回本调式。 */
    public int nearestIndex(int midi) {
        int best = lowIndex;
        int bestDistance = Integer.MAX_VALUE;
        for (int index = lowIndex; index <= highIndex; index++) {
            int distance = Math.abs(scale[index] - midi);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = index;
            }
        }
        return best;
    }
}
