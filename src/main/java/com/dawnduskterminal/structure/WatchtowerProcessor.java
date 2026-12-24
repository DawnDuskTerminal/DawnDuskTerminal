package com.dawnduskterminal.structure;

import com.dawnduskterminal.registry.ModProcessors;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import twilightforest.block.HorizontalHollowLogBlock;
import twilightforest.init.TFBlocks;

import javax.annotation.Nullable;

/** 按塔的种子和方块位置选择旧化变体。花盆沿用现有的非空盆栽选择规则。 */
public final class WatchtowerProcessor extends StructureProcessor {
    public static final MapCodec<WatchtowerProcessor> CODEC =
            Codec.LONG.fieldOf("seed").xmap(WatchtowerProcessor::new, processor -> processor.seed);

    private final long seed;
    private final BandProcessor plants;

    public WatchtowerProcessor(long seed) {
        this.seed = seed;
        this.plants = new BandProcessor(Integer.MIN_VALUE, Integer.MAX_VALUE, BandProcessor.Phase.ALL, 0, seed);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModProcessors.WATCHTOWER.get();
    }

    @Override
    @Nullable
    public StructureTemplate.StructureBlockInfo process(
            LevelReader level,
            BlockPos pos,
            BlockPos pivot,
            StructureTemplate.StructureBlockInfo raw,
            StructureTemplate.StructureBlockInfo current,
            StructurePlaceSettings settings,
            @Nullable StructureTemplate template) {
        var state = current.state();
        if (state.getBlock() instanceof FlowerPotBlock) {
            return plants.process(level, pos, pivot, raw, current, settings, template);
        }
        if (state.isAir()) {
            return current;
        }
        // 暮色森林的横向空心原木未实现水平旋转，仅在转过四分之一圈时交换 X 与 Z。
        Rotation rotation = settings.getRotation();
        if (state.getBlock() instanceof HorizontalHollowLogBlock
                && (rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90)) {
            return new StructureTemplate.StructureBlockInfo(
                    current.pos(), state.cycle(HorizontalHollowLogBlock.HORIZONTAL_AXIS), current.nbt());
        }
        int roll = Math.floorMod(BandProcessor.positionHash(current.pos(), seed), 5);
        if (roll > 1) {
            return current;
        }
        Block replacement;
        if (state.is(TFBlocks.TOWERWOOD.get())) {
            replacement = roll == 0 ? TFBlocks.MOSSY_TOWERWOOD.get() : TFBlocks.CRACKED_TOWERWOOD.get();
        } else if (state.is(TFBlocks.UNDERBRICK.get())) {
            replacement = roll == 0 ? TFBlocks.MOSSY_UNDERBRICK.get() : TFBlocks.CRACKED_UNDERBRICK.get();
        } else if (state.is(Blocks.STONE_BRICKS)) {
            replacement = roll == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.CRACKED_STONE_BRICKS;
        } else if (roll == 0 && state.is(Blocks.STONE_BRICK_STAIRS)) {
            replacement = Blocks.MOSSY_STONE_BRICK_STAIRS;
        } else if (roll == 0 && state.is(Blocks.COBBLESTONE_WALL)) {
            replacement = Blocks.MOSSY_COBBLESTONE_WALL;
        } else {
            return current;
        }
        return new StructureTemplate.StructureBlockInfo(
                current.pos(), replacement.withPropertiesOf(state), current.nbt());
    }
}
