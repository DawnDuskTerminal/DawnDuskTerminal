package com.dawnduskterminal.modules.terrain.world;

import com.dawnduskterminal.modules.experiment.e115.content.Experiment115Pillar;
import com.dawnduskterminal.modules.terrain.content.WhiteLand;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import twilightforest.block.Experiment115Block;
import twilightforest.init.TFBlocks;

public final class WhiteLandFeature extends Feature<NoneFeatureConfiguration> {
    public WhiteLandFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var random = context.random();
        var origin = context.origin();
        boolean placed = false;
        if (random.nextInt(24) == 0) placed = cluster(level, origin, random, true);
        if (random.nextInt(12) == 0) placed |= cluster(level, origin, random, false);
        for (int i = 0; i < 32; i++) {
            var pos = surface(level, origin.offset(random.nextInt(16), 0, random.nextInt(16)));
            if (!free(level, pos, 1)) continue;
            if (random.nextInt(4) == 0 && free(level, pos, 2)) {
                DoublePlantBlock.placeAt(level, WhiteLand.TALL.get().defaultBlockState(), pos, Block.UPDATE_CLIENTS);
            } else {
                setBlock(level, pos, WhiteLand.TUFT.get().defaultBlockState());
            }
            placed = true;
        }
        return placed;
    }

    private boolean cluster(WorldGenLevel level, BlockPos origin, RandomSource random, boolean pillars) {
        int radius = pillars ? 5 : 3;
        var center =
                origin.offset(radius + random.nextInt(16 - 2 * radius), 0, radius + random.nextInt(16 - 2 * radius));
        int count = pillars ? 8 + random.nextInt(7) : 5 + random.nextInt(8);
        int placed = 0;
        for (int i = 0; i < (pillars ? 96 : 32) && placed < count; i++) {
            var pos = surface(
                    level,
                    center.offset(
                            random.nextInt(radius + 1) - random.nextInt(radius + 1),
                            0,
                            random.nextInt(radius + 1) - random.nextInt(radius + 1)));
            int height = !pillars ? 0 : placed < 2 ? placed : random.nextInt(5);
            if (!free(level, pos, height + 1)) continue;
            if (pillars) {
                for (int y = 0; y < height; y++)
                    setBlock(
                            level,
                            pos.above(y),
                            Experiment115Pillar.PILLAR.get().defaultBlockState());
                boolean active = random.nextInt(16) == 0;
                var cap = active ? Experiment115Pillar.CAP.get() : TFBlocks.EXPERIMENT_115.get();
                setBlock(
                        level,
                        pos.above(height),
                        cap.defaultBlockState()
                                .setValue(Experiment115Block.BITES_TAKEN, 0)
                                .setValue(Experiment115Block.REGENERATE, random.nextBoolean()));
                if (active) level.scheduleTick(pos.above(height), cap, 10);
            } else {
                setBlock(level, pos, Experiment115Pillar.FLAKE.get().defaultBlockState());
            }
            placed++;
        }
        return placed > 0;
    }

    private static BlockPos surface(WorldGenLevel level, BlockPos pos) {
        return level.getHeightmapPos(
                level instanceof ServerLevel ? Heightmap.Types.OCEAN_FLOOR : Heightmap.Types.OCEAN_FLOOR_WG, pos);
    }

    private static boolean free(WorldGenLevel level, BlockPos pos, int height) {
        if (level.isOutsideBuildHeight(pos.above(height - 1))
                || !level.getBlockState(pos.below()).is(WhiteLand.GRASS.get())) return false;
        for (int i = 0; i < height; i++) if (!level.isEmptyBlock(pos.above(i))) return false;
        return true;
    }
}
