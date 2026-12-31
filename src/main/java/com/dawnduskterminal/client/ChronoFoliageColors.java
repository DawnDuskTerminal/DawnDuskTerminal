package com.dawnduskterminal.client;

import com.dawnduskterminal.world.ChronoPlantTints;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;

import javax.annotation.Nullable;
import java.util.function.Function;

/**
 * 把晨昏线维度的群系副本接到 {@link ChronoPlantTints} 上
 *
 * <p>暮色森林用 ASM 改写 {@code BiomeColors} 的两个取色器，再按它自己的群系 ID 查表上色。晨昏线的副本在
 * {@code dawnduskterminal:*} 命名空间下，查表必然落空，草与树叶只会用普通的颜色。这里补上 ID 解析，
 * 规则本身在公共包 {@link ChronoPlantTints} 里（那里能跑游戏测试）
 *
 * <p>接入点是 {@code BiomeColorsPlantMixin}：两个取色器都被包了一层，原取色器照常算，只对我们认得出来的
 * 群系改结果，因此暮色森林自己的补丁与其他所有群系都不受影响
 */
public final class ChronoFoliageColors {
    // 登录时一次性发布取色表。区块工作线程只查询，不会在断开连接后回写旧群系。
    @Nullable
    private static volatile Function<Biome, ResourceLocation> biomeIdLookup;

    private ChronoFoliageColors() {}

    /** 树叶色 */
    public static int resolve(int original, Biome biome, double x, double z) {
        return ChronoPlantTints.foliage(id(biome), (int) x, (int) z, original);
    }

    /** 草方块色 */
    public static int resolveGrass(int original, Biome biome, double x, double z) {
        return ChronoPlantTints.grass(id(biome), (int) x, (int) z, original);
    }

    @Nullable
    private static ResourceLocation id(Biome biome) {
        Function<Biome, ResourceLocation> lookup = biomeIdLookup;
        return lookup == null ? null : lookup.apply(biome);
    }

    static void bind(Function<Biome, ResourceLocation> lookup) {
        biomeIdLookup = lookup;
    }

    static void unbind() {
        biomeIdLookup = null;
    }
}
