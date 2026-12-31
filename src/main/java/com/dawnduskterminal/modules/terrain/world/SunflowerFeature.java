package com.dawnduskterminal.modules.terrain.world;

import com.dawnduskterminal.modules.terrain.block.AbstractSunflowerBlock;
import com.dawnduskterminal.modules.terrain.content.Sunflowers;
import com.dawnduskterminal.world.ChronoLineState;
import com.dawnduskterminal.world.ChronoSun;
import com.dawnduskterminal.world.UnderIslandSurface;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * 向日葵的一簇：在半径 7 的方形范围内撒 40 次，每次尝试一株 1~3 格的花
 *
 * <p>原版 {@code patch_sunflower} 为 {@code random_patch} 的 {@code tries 96 / xz_spread 7}。
 *
 * <p>顶层与单层候选点取邻列的 {@code MOTION_BLOCKING} 顶面，仅下层候选点限制高差以免跨层。
 *
 * <p>每一段用一次 {@code setBlock} 写入完整状态（段号与是否顶段一次给全），
 * 以免中途出现段号或顶段标志错误的中间状态。
 */
public class SunflowerFeature extends Feature<SunflowerFeature.Configuration> {
    /** 顶段长成鬼花而不是向日葵的概率 */
    public static final float GHOFLOWER_CHANCE = 0.03F;

    /** 一簇的参数：半径（格）与株数 */
    public record Configuration(int radius, int count) implements FeatureConfiguration {
        public static final Codec<Configuration> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                        Codec.intRange(1, 16).fieldOf("radius").forGetter(Configuration::radius),
                        Codec.intRange(0, 256).fieldOf("count").forGetter(Configuration::count))
                .apply(instance, Configuration::new));
    }

    public SunflowerFeature() {
        super(Configuration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Configuration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        Configuration config = context.config();
        if (!level.hasChunkAt(origin)) {
            return false;
        }
        boolean lower = level.getHeight(Heightmap.Types.MOTION_BLOCKING, origin.getX(), origin.getZ()) > origin.getY();
        int diameter = config.radius() * 2 + 1;
        boolean placed = false;
        for (int index = 0; index < config.count(); index++) {
            int x = origin.getX() + random.nextInt(diameter) - config.radius();
            int z = origin.getZ() + random.nextInt(diameter) - config.radius();
            if (level.hasChunkAt(new BlockPos(x, origin.getY(), z))) {
                placed |= placeOne(level, random, x, origin.getY(), z, lower);
            }
        }
        return placed;
    }

    /** 一株：脚下是土类，上面 1~3 格都能替换 */
    private static boolean placeOne(WorldGenLevel level, RandomSource random, int x, int y, int z, boolean lower) {
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        // 两层落点至少相隔 MIN_GAP + 1 格，下层的容差不得使相邻两层的取值范围重叠。
        int slope = UnderIslandSurface.MIN_GAP / 2;
        if (lower && surface > y + slope) {
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            // findGround 不检查下界本身，故下界须比最低允许的土壤再低一格。
            int bottom = Math.max(level.getMinBuildHeight(), y - slope - 2);
            for (int i = 0; i < UnderIslandSurface.MAX_LAYERS && surface > y + slope; i++) {
                surface = UnderIslandSurface.findGround(
                        (cx, cy, cz) -> level.getBlockState(cursor.set(cx, cy, cz)),
                        Heightmap.Types.MOTION_BLOCKING,
                        bottom,
                        x,
                        z,
                        surface);
            }
        }
        if (lower && (surface < y - slope || surface > y + slope)) {
            return false;
        }
        BlockPos base = new BlockPos(x, surface, z);
        return level.getBlockState(base.below()).is(BlockTags.DIRT) && plant(level, random, base);
    }

    private static boolean plant(WorldGenLevel level, RandomSource random, BlockPos base) {
        if (level.isOutsideBuildHeight(base)) {
            return false;
        }
        int height = 1 + random.nextInt(AbstractSunflowerBlock.MAX_HEIGHT);
        // 晨昏线的哪一侧决定这一株是向日葵还是月葵；鬼花只可能出现在顶段
        boolean night = ChronoSun.isNight(ChronoLineState.serverLine(), base.getX() + 0.5D, base.getZ() + 0.5D);
        Block stemBlock = night ? Sunflowers.MOONFLOWER_STEM.get() : Sunflowers.SUNFLOWER_STEM.get();
        Block flowerBlock = night ? Sunflowers.MOONFLOWER.get() : Sunflowers.SUNFLOWER.get();
        Block ghostBlock = night ? Sunflowers.LUNAR_GHOFLOWER.get() : Sunflowers.GHOFLOWER.get();
        Block topBlock = random.nextFloat() < GHOFLOWER_CHANCE ? ghostBlock : flowerBlock;
        if (base.getY() + height > level.getMaxBuildHeight()) {
            return false;
        }
        for (int index = 0; index < height; index++) {
            if (!level.getBlockState(base.above(index)).canBeReplaced()) {
                return false;
            }
        }
        for (int index = 0; index < height; index++) {
            Block block = index == height - 1 ? topBlock : stemBlock;
            level.setBlock(
                    base.above(index),
                    block.defaultBlockState()
                            .setValue(AbstractSunflowerBlock.SEGMENT, index)
                            .setValue(AbstractSunflowerBlock.HEAD, index == height - 1),
                    Block.UPDATE_CLIENTS);
        }
        return true;
    }
}
