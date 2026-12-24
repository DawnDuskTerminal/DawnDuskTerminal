package com.dawnduskterminal.modules.terrain.world;

import com.dawnduskterminal.modules.terrain.content.CharnockitePebbles;
import com.dawnduskterminal.modules.terrain.content.TerrainStones;
import com.dawnduskterminal.registry.DimensionRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class CharnockitePebblesFeature extends Feature<NoneFeatureConfiguration> {
    public CharnockitePebblesFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        if (!level.getLevel().dimension().equals(DimensionRegistry.CHRONO)) return false;
        var random = context.random();
        var origin = context.origin();

        boolean placed = false;
        var pos = new BlockPos.MutableBlockPos();
        // 奇数步长遍历模 256 的列号，避免重复采样。
        int step = 2 * random.nextInt(128) + 1;
        int index = random.nextInt(256);
        for (int i = 0; i < 24; i++, index += step) {
            int x = origin.getX() + (index & 15), z = origin.getZ() + ((index >> 4) & 15);
            int surfaces = 0;
            for (int y = 7; y >= level.getMinBuildHeight() && surfaces < 3; y--) {
                pos.set(x, y, z);
                if (!available(level, pos)) continue;
                surfaces++;
                if (random.nextFloat() >= 0.35F) continue;
                placed |= placePile(level, pos);
                int radius = 2 + random.nextInt(3);
                for (int k = 3 + random.nextInt(5); k > 0; k--) {
                    int dx = random.nextIntBetweenInclusive(-radius, radius),
                            dz = random.nextIntBetweenInclusive(-radius, radius);
                    if (dx * dx + dz * dz > radius * radius) continue;
                    for (int dy = 2; dy >= -2; dy--) {
                        pos.set(x + dx, y + dy, z + dz);
                        if (pos.getY() <= 7 && available(level, pos)) {
                            placed |= placePile(level, pos);
                            break;
                        }
                    }
                }
            }
        }
        return placed;
    }

    private boolean available(WorldGenLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(TerrainStones.CHARNOCKITE.get()) && level.isEmptyBlock(pos.above());
    }

    private boolean placePile(WorldGenLevel level, BlockPos pos) {
        return level.setBlock(pos.above(), CharnockitePebbles.BLOCK.get().defaultBlockState(), Block.UPDATE_CLIENTS);
    }
}
