package com.dawnduskterminal.modules.terrain.world;

import com.dawnduskterminal.modules.terrain.content.RosyGround;
import com.dawnduskterminal.modules.terrain.content.SteeleafOre;
import com.dawnduskterminal.registry.DimensionRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class SteeleafOreFeature extends Feature<NoneFeatureConfiguration> {
    public SteeleafOreFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        if (!level.getLevel().dimension().equals(DimensionRegistry.CHRONO)) return false;
        var random = context.random();
        var origin = context.origin();

        int x = origin.getX() + random.nextInt(16);
        int z = origin.getZ() + random.nextInt(16);
        var cursor = new BlockPos.MutableBlockPos();
        int matches = 0;
        int chosen = 0;
        // 每次只检查一列。所有霞土和霞草等概率入选，地表不再单独获得额外尝试。
        for (int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1; y >= level.getMinBuildHeight(); y--) {
            cursor.set(x, y, z);
            if (isHost(level, cursor) && random.nextInt(++matches) == 0) chosen = y;
        }
        if (matches == 0) return false;
        var start = new BlockPos(x, chosen, z);
        if (!replaceHost(level, start)) return false;
        if (random.nextInt(4) == 0) {
            // 水平方向的权重为三，竖直方向的权重为一。相邻方块不合适时不重试。
            int roll = random.nextInt(14);
            var direction =
                    roll < 12 ? Direction.from2DDataValue(roll / 3) : roll == 12 ? Direction.DOWN : Direction.UP;
            var next = start.relative(direction);
            if (isHost(level, next)) replaceHost(level, next);
        }
        return true;
    }

    private boolean isHost(WorldGenLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.is(RosyGround.ROSY_DIRT.get()) || state.is(RosyGround.ROSY_GRASS.get());
    }

    private boolean replaceHost(WorldGenLevel level, BlockPos pos) {
        var ore = SteeleafOre.BLOCK.get().forHost(level.getBlockState(pos));
        return level.setBlock(pos, ore, Block.UPDATE_CLIENTS);
    }
}
