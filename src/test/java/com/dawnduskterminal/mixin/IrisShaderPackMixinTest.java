package com.dawnduskterminal.mixin;

import java.lang.reflect.Method;
import java.util.Properties;

/** 检查光影包维度映射对晨昏线维度的合并规则。 */
public final class IrisShaderPackMixinTest {
    private static final String CHRONO = "dawnduskterminal:chrono";

    public static void main(String[] args) throws Exception {
        Method align =
                IrisShaderPackMixin.class.getDeclaredMethod("ddt$alignChronoDimension", Properties.class, String.class);
        align.setAccessible(true);

        // 本机 Mellow 的原始四键映射，回退键与主世界键不同。
        check(
                align,
                props(
                        "dimension.world0", "minecraft:overworld",
                        "dimension.world-1", "minecraft:the_nether",
                        "dimension.world1", "minecraft:the_end",
                        "dimension.world_modded", "*"),
                props(
                        "dimension.world0", "minecraft:overworld " + CHRONO,
                        "dimension.world-1", "minecraft:the_nether",
                        "dimension.world1", "minecraft:the_end",
                        "dimension.world_modded", "*"));
        check(
                align,
                props(
                        "dimension.world2", "*",
                        "dimension.world3", "overworld",
                        "dimension.world4", "the_nether"),
                props(
                        "dimension.world2", "*",
                        "dimension.world3", "overworld " + CHRONO,
                        "dimension.world4", "the_nether"));
        check(
                align,
                props(
                        "dimension.world0", "minecraft:overworld",
                        "dimension.world1", "*",
                        "dimension.world2", CHRONO),
                props(
                        "dimension.world0", "minecraft:overworld",
                        "dimension.world1", "*",
                        "dimension.world2", CHRONO));
        check(align, props(), props());
        check(
                align,
                props("custom.world0", "overworld", "custom.world1", "*"),
                props("custom.world0", "overworld", "custom.world1", "*"));
        check(
                align,
                props("dimension.world0", "minecraft:overworld", "dimension.world1", "the_nether"),
                props("dimension.world0", "minecraft:overworld", "dimension.world1", "the_nether"));
        check(
                align,
                props("dimension.world0", "*", "dimension.world1", "the_nether"),
                props("dimension.world0", "*", "dimension.world1", "the_nether"));
        check(
                align,
                props("dimension.world0", "minecraft:overworld *"),
                props("dimension.world0", "minecraft:overworld *"));
        check(
                align,
                props(
                        "dimension.world0", "  the_nether  ",
                        "dimension.world1", "  overworld   minecraft:the_end ",
                        "dimension.world2", "\t*\t"),
                props(
                        "dimension.world0",
                        "  the_nether  ",
                        "dimension.world1",
                        "  overworld   minecraft:the_end  " + CHRONO,
                        "dimension.world2",
                        "\t*\t"));
        System.out.println("Iris shader pack dimension mapping verified");
    }

    private static void check(Method align, Properties input, Properties expected) throws Exception {
        align.invoke(null, input, "dimension.");
        requireEqual(expected, input);
        align.invoke(null, input, "dimension.");
        requireEqual(expected, input);
    }

    private static void requireEqual(Properties expected, Properties actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("expected " + expected + ", got " + actual);
        }
    }

    private static Properties props(String... pairs) {
        var properties = new Properties();
        for (int i = 0; i < pairs.length; i += 2) {
            properties.setProperty(pairs[i], pairs[i + 1]);
        }
        return properties;
    }
}
