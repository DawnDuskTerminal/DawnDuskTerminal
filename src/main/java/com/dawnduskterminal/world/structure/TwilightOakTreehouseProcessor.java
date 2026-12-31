package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.ranger.ForestRangerEntity;
import com.dawnduskterminal.modules.creature.ranger.content.ForestRanger;
import com.dawnduskterminal.registry.ProcessorRegistry;
import com.dawnduskterminal.structure.BandProcessor;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import twilightforest.block.HugeLilyPadBlock;
import twilightforest.enums.HugeLilypadPiece;
import twilightforest.init.TFBlocks;

import javax.annotation.Nullable;

/** 树屋不采用破损规则；处理结构空位、花盆有无、巨型睡莲的旋转以及已有的随机盆栽与画作规则。 */
public final class TwilightOakTreehouseProcessor extends StructureProcessor {
    public static final MapCodec<TwilightOakTreehouseProcessor> CODEC =
            Codec.LONG.fieldOf("seed").xmap(TwilightOakTreehouseProcessor::new, processor -> processor.seed);

    private final long seed;
    private final BandProcessor decorations;

    @Nullable
    private final BlockPos rangerTreehouse;

    public TwilightOakTreehouseProcessor(long seed) {
        this(seed, null);
    }

    public TwilightOakTreehouseProcessor(long seed, @Nullable BlockPos rangerTreehouse) {
        this.seed = seed;
        this.rangerTreehouse = rangerTreehouse;
        this.decorations = new BandProcessor(Integer.MIN_VALUE, Integer.MAX_VALUE, BandProcessor.Phase.ALL, 0, seed);
    }

    /** 不依赖落块顺序的局部随机值，树屋种子由结构件保存。 */
    public static int randomAt(BlockPos position, long seed) {
        long value = Mth.getSeed(position) ^ seed;
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return (int) (value ^ (value >>> 31));
    }

    /**
     * 巨型睡莲的两格见方由四片拼成，而 {@link HugeLilyPadBlock} 没有重写 {@code rotate}，
     * 模板旋转后四片会留在原象限，拼不成一个圆。这里按旋转把每片换到旋转后的那一角，
     * 朝向也跟着转：顺时针一格时西北片移到东北，`facing` 同样顺时针一格。
     */
    static BlockState rotateLilyPad(BlockState state, Rotation rotation) {
        return state.setValue(HugeLilyPadBlock.PIECE, rotatedPiece(state.getValue(HugeLilyPadBlock.PIECE), rotation))
                .setValue(HugeLilyPadBlock.FACING, rotation.rotate(state.getValue(HugeLilyPadBlock.FACING)));
    }

    private static HugeLilypadPiece rotatedPiece(HugeLilypadPiece piece, Rotation rotation) {
        return switch (rotation) {
            case NONE -> piece;
            case CLOCKWISE_90 ->
                switch (piece) {
                    case NW -> HugeLilypadPiece.NE;
                    case NE -> HugeLilypadPiece.SE;
                    case SE -> HugeLilypadPiece.SW;
                    case SW -> HugeLilypadPiece.NW;
                };
            case CLOCKWISE_180 ->
                switch (piece) {
                    case NW -> HugeLilypadPiece.SE;
                    case NE -> HugeLilypadPiece.SW;
                    case SE -> HugeLilypadPiece.NW;
                    case SW -> HugeLilypadPiece.NE;
                };
            case COUNTERCLOCKWISE_90 ->
                switch (piece) {
                    case NW -> HugeLilypadPiece.SW;
                    case NE -> HugeLilypadPiece.NW;
                    case SE -> HugeLilypadPiece.NE;
                    case SW -> HugeLilypadPiece.SE;
                };
        };
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ProcessorRegistry.TWILIGHT_OAK_TREEHOUSE.get();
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
        if (raw.state().is(Blocks.STRUCTURE_VOID)) {
            return null;
        }
        if (current.state().is(TFBlocks.HUGE_LILY_PAD.get())) {
            // 先自行旋转，再交给装饰处理器，以免后续规则拿到未旋转的睡莲状态。
            current = new StructureTemplate.StructureBlockInfo(
                    current.pos(), rotateLilyPad(current.state(), settings.getRotation()), current.nbt());
        }
        if (current.state().getBlock() instanceof FlowerPotBlock
                && Math.floorMod(randomAt(current.pos(), this.seed), 2) == 0) {
            // 必须写空气，而不是跳过；否则原树方块会留在消失的花盆处。
            return new StructureTemplate.StructureBlockInfo(current.pos(), Blocks.AIR.defaultBlockState(), null);
        }
        if (this.rangerTreehouse != null
                && current.nbt() != null
                && current.nbt().getString("id").equals("minecraft:chest")) {
            var nbt = current.nbt().copy();
            var persistent = nbt.getCompound("NeoForgeData");
            persistent.putLong(ForestRangerEntity.TREEHOUSE_TAG, this.rangerTreehouse.asLong());
            nbt.put("NeoForgeData", persistent);
            current = new StructureTemplate.StructureBlockInfo(current.pos(), current.state(), nbt);
        }
        return this.decorations.process(level, pos, pivot, raw, current, settings, template);
    }

    @Override
    @Nullable
    public StructureTemplate.StructureEntityInfo processEntity(
            LevelReader level,
            BlockPos pos,
            StructureTemplate.StructureEntityInfo raw,
            StructureTemplate.StructureEntityInfo current,
            StructurePlaceSettings settings,
            @Nullable StructureTemplate template) {
        if (current.nbt
                .getString("id")
                .equals(DawnDuskTerminal.id(ForestRanger.ID).toString())) {
            if (this.rangerTreehouse == null) {
                return null;
            }
            var nbt = current.nbt.copy();
            if (nbt.getByte("Appearance") == -1) {
                nbt.putByte("Appearance", (byte) Math.floorMod(randomAt(raw.blockPos, this.seed), 2));
            }
            nbt.putLong(ForestRangerEntity.TREEHOUSE_TAG, this.rangerTreehouse.asLong());
            return new StructureTemplate.StructureEntityInfo(current.pos, current.blockPos, nbt);
        }
        return this.decorations.processEntity(level, pos, raw, current, settings, template);
    }
}
