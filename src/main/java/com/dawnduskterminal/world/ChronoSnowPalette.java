package com.dawnduskterminal.world;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

import java.util.List;

/** 晨昏线雪片贴图及各自的出现权重。 */
public final class ChronoSnowPalette {
    /** 一种雪片：贴图、权重、写给人看的名字 */
    public record Variant(ResourceLocation texture, float weight, String label) {}

    public static final List<Variant> VARIANTS = List.of(
            new Variant(DawnDuskTerminal.id("textures/environment/chrono_snow.png"), 0.75F, "canopy_frost"),
            new Variant(DawnDuskTerminal.id("textures/environment/chrono_snow_oxygen.png"), 0.10F, "oxygen"),
            new Variant(DawnDuskTerminal.id("textures/environment/chrono_snow_nitrogen.png"), 0.07F, "nitrogen"),
            new Variant(DawnDuskTerminal.id("textures/environment/chrono_snow_methane.png"), 0.04F, "methane"),
            new Variant(DawnDuskTerminal.id("textures/environment/chrono_snow_hydrogen.png"), 0.04F, "hydrogen"));

    private ChronoSnowPalette() {}

    /** 按权重抽一片雪的颜色；浮点累加越界时退回主色 */
    public static ResourceLocation pick(RandomSource random) {
        float roll = random.nextFloat();
        float cumulative = 0.0F;
        for (Variant variant : VARIANTS) {
            cumulative += variant.weight();
            if (roll < cumulative) {
                return variant.texture();
            }
        }
        return VARIANTS.getFirst().texture();
    }

    /** 权重之和，游戏测试断言它等于 1 */
    public static float totalWeight() {
        float total = 0.0F;
        for (Variant variant : VARIANTS) {
            total += variant.weight();
        }
        return total;
    }
}
