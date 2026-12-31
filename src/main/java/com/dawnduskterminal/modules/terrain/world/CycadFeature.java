package com.dawnduskterminal.modules.terrain.world;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.terrain.content.Cycad;
import com.dawnduskterminal.modules.terrain.content.RosyGround;
import com.dawnduskterminal.registry.DimensionRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class CycadFeature extends Feature<NoneFeatureConfiguration> {
    public CycadFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        if (!level.getLevel().dimension().equals(DimensionRegistry.CHRONO)) return false;
        var random = context.random();
        var origin = context.origin();

        for (int i = 0; i < 3; i++) {
            var base = level.getHeightmapPos(
                    Heightmap.Types.OCEAN_FLOOR_WG, origin.offset(random.nextInt(16), 0, random.nextInt(16)));
            if (!level.getBiome(base).is(HAS_CYCAD)) continue;
            var ground = level.getBlockState(base.below());
            if (!ground.is(RosyGround.ROSY_GRASS.get()) && !ground.is(Blocks.GRASS_BLOCK)) continue;
            int roll = random.nextInt(100);
            int height = roll < 15 ? 1 : roll < 45 ? 2 : roll < 75 ? 3 : roll < 93 ? 4 : 5;
            if (!clear(level, base, height)) continue;
            for (int y = 0; y < height; y++)
                level.setBlock(base.above(y), Cycad.STEM.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            return level.setBlock(base.above(height), Cycad.LEAVES.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        return false;
    }

    private static final TagKey<Biome> HAS_CYCAD = TagKey.create(Registries.BIOME, DawnDuskTerminal.id("has_cycad"));

    private boolean clear(WorldGenLevel level, BlockPos base, int height) {
        var crown = base.above(height);
        if (level.isOutsideBuildHeight(crown.above(3))) return false;
        for (int y = 0; y < height; y++) {
            var state = level.getBlockState(base.above(y));
            if (!state.canBeReplaced() || !state.getFluidState().isEmpty()) return false;
        }
        for (var pos : BlockPos.betweenClosed(crown.offset(-3, -1, -3), crown.offset(3, 2, 3))) {
            if (pos.distSqr(crown) > 10) continue;
            var state = level.getBlockState(pos);
            if (!state.isAir()
                    && (pos.equals(crown)
                            || !state.canBeReplaced()
                            || !state.getFluidState().isEmpty())) return false;
        }
        return true;
    }
}
