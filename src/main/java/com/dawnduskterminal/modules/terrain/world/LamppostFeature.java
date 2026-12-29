package com.dawnduskterminal.modules.terrain.world;

import com.dawnduskterminal.modules.terrain.content.RosyGround;
import com.dawnduskterminal.modules.terrain.content.WhiteLand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import twilightforest.init.TFBlocks;

/** 暮色森林的灯柱仅接受原版草方块，晨昏线的灯柱还可立在霞草方块与白地草方块上。 */
public final class LamppostFeature extends Feature<NoneFeatureConfiguration> {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    public LamppostFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var origin = context.origin();
        var random = context.random();
        // 与暮色森林的选择器相同，先选虫罐，再检查落点并确定柱高。
        var jar = random.nextFloat() < 0.1F ? TFBlocks.CICADA_JAR : TFBlocks.FIREFLY_JAR;
        var ground = level.getBlockState(origin.below());
        if (!ground.is(RosyGround.ROSY_GRASS.get())
                && !ground.is(WhiteLand.GRASS.get())
                && !ground.is(Blocks.GRASS_BLOCK)) {
            return false;
        }

        int height = 1 + random.nextInt(4);
        if (level.isOutsideBuildHeight(origin.above(height))) return false;
        for (int i = 0; i <= height; i++) {
            var state = level.getBlockState(origin.above(i));
            if (!state.isAir() && !state.canBeReplaced()) return false;
        }

        var fence = TFBlocks.CANOPY_FENCE.get().defaultBlockState();
        for (int i = 0; i < height; i++) {
            level.setBlock(origin.above(i), fence, FLAGS);
        }
        var top = jar.get().defaultBlockState().rotate(Rotation.getRandom(random));
        return level.setBlock(origin.above(height), top, FLAGS);
    }
}
