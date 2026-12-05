package com.dawnduskterminal.modules.experiment.world.music;

/**
 * 各风格的惯用参数：驻留音、上行与下行的步长、乐型单元与终点。
 * <p>
 * 风格差异不能只落在音阶上。中东的 maqam 有驻留音（ghammaz）与走向；
 * 印度的 raga 上行与下行用不同的音阶（aroha 与 avaroha）；印尼的 balungan 以四拍 gatra 为单元，
 * 每个单元落到 seleh；安第斯用三度平行；蓝调靠蓝音的滑入。
 * 这里把这些写成可枚举的参数，由生成器逐条执行。
 */
public record StyleTraits(
        int dwellDegree, int ascentStep, int descentStep, int cellSlots, int goalDegree, boolean parallelThirds) {
    private static final StyleTraits FRIGID = new StyleTraits(0, 4, 3, 2, 0, false);
    private static final StyleTraits DESERT = new StyleTraits(7, 5, 3, 4, 7, false);
    private static final StyleTraits JUNGLE = new StyleTraits(2, 3, 2, 4, 2, false);
    private static final StyleTraits SWAMP = new StyleTraits(3, 4, 4, 4, 0, false);
    private static final StyleTraits TEMPERATE = new StyleTraits(0, 5, 3, 4, 0, false);
    private static final StyleTraits MOUNTAINS = new StyleTraits(2, 3, 3, 3, 2, true);
    private static final StyleTraits DEFAULT = new StyleTraits(0, 4, 4, 4, 0, false);

    /** 按风格名取参数。没有列出的风格用中性值。 */
    public static StyleTraits of(StyleProfile style) {
        return switch (style.name()) {
            case "frigid" -> FRIGID;
            case "desert" -> DESERT;
            case "jungle" -> JUNGLE;
            case "swamp" -> SWAMP;
            case "temperate" -> TEMPERATE;
            case "mountains" -> MOUNTAINS;
            default -> DEFAULT;
        };
    }

    /** 驻留音的音级下标。 */
    public int dwellIndex(StyleProfile style) {
        return Math.floorMod(style.tonic() + dwellDegree, style.scale().length);
    }

    /** 单元终点音的音级下标。 */
    public int goalIndex(StyleProfile style) {
        return Math.floorMod(style.tonic() + goalDegree, style.scale().length);
    }
}
