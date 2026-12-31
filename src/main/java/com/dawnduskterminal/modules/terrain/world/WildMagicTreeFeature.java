package com.dawnduskterminal.modules.terrain.world;

import com.dawnduskterminal.modules.terrain.content.RosyGround;
import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.world.ChronoRain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import twilightforest.init.TFBlocks;

public final class WildMagicTreeFeature extends Feature<WildMagicTreeFeature.Configuration> {
    private static final ThreadLocal<Boolean> PLACING_WILD_TREE = new ThreadLocal<>();

    public WildMagicTreeFeature() {
        super(ConfiguredFeature.CODEC
                .fieldOf("tree")
                .xmap(Configuration::new, Configuration::tree)
                .codec());
    }

    public record Configuration(Holder<ConfiguredFeature<?, ?>> tree) implements FeatureConfiguration {}

    @Override
    public boolean place(FeaturePlaceContext<Configuration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        if (!level.getLevel().dimension().equals(DimensionRegistry.CHRONO)) {
            return false;
        }

        BlockState ground = level.getBlockState(origin.below());
        if ((!ground.is(RosyGround.ROSY_GRASS.get()) && !ground.is(Blocks.GRASS_BLOCK))
                || !level.getFluidState(origin).isEmpty()
                || ChronoRain.snowsAt(level, origin)) {
            return false;
        }

        // 并行生成时，每个线程仅在当前树木的放置调用中替换核心。
        Boolean previous = PLACING_WILD_TREE.get();
        PLACING_WILD_TREE.set(true);
        try {
            return context.config().tree().value().place(level, context.chunkGenerator(), context.random(), origin);
        } finally {
            if (previous == null) {
                PLACING_WILD_TREE.remove();
            } else {
                PLACING_WILD_TREE.set(previous);
            }
        }
    }

    public static boolean isPlacingWildTree() {
        return Boolean.TRUE.equals(PLACING_WILD_TREE.get());
    }

    public static BlockState replaceCore(BlockState state) {
        if (!isPlacingWildTree()) {
            return state;
        }
        BlockState log;
        if (state.is(TFBlocks.TIME_LOG_CORE.get())) {
            log = TFBlocks.TIME_LOG.get().defaultBlockState();
        } else if (state.is(TFBlocks.MINING_LOG_CORE.get())) {
            log = TFBlocks.MINING_LOG.get().defaultBlockState();
        } else if (state.is(TFBlocks.TRANSFORMATION_LOG_CORE.get())) {
            log = TFBlocks.TRANSFORMATION_LOG.get().defaultBlockState();
        } else if (state.is(TFBlocks.SORTING_LOG_CORE.get())) {
            log = TFBlocks.SORTING_LOG.get().defaultBlockState();
        } else {
            return state;
        }
        return log.setValue(RotatedPillarBlock.AXIS, state.getValue(RotatedPillarBlock.AXIS));
    }
}
