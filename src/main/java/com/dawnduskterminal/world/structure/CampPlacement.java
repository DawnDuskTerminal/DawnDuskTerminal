package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.registry.StructureRegistry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Vec3i;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

import java.util.Optional;

/** 营地按原版随机分布选点，除倒木外还须避让高大暮色橡树所在的候选区块。 */
public final class CampPlacement extends RandomSpreadStructurePlacement {
    public static final MapCodec<CampPlacement> CODEC = RecordCodecBuilder.<CampPlacement>mapCodec(instance ->
                    instance.group(
                                    Vec3i.offsetCodec(16)
                                            .optionalFieldOf("locate_offset", Vec3i.ZERO)
                                            .forGetter(CampPlacement::locateOffset),
                                    FrequencyReductionMethod.CODEC
                                            .optionalFieldOf(
                                                    "frequency_reduction_method", FrequencyReductionMethod.DEFAULT)
                                            .forGetter(CampPlacement::frequencyReductionMethod),
                                    Codec.floatRange(0, 1)
                                            .optionalFieldOf("frequency", 1.0F)
                                            .forGetter(CampPlacement::frequency),
                                    ExtraCodecs.NON_NEGATIVE_INT.fieldOf("salt").forGetter(CampPlacement::salt),
                                    ExclusionZone.CODEC
                                            .optionalFieldOf("exclusion_zone")
                                            .forGetter(CampPlacement::exclusionZone),
                                    Codec.intRange(1, 4096).fieldOf("spacing").forGetter(CampPlacement::spacing),
                                    Codec.intRange(0, 4096)
                                            .fieldOf("separation")
                                            .forGetter(CampPlacement::separation),
                                    RandomSpreadType.CODEC
                                            .fieldOf("spread_type")
                                            .forGetter(CampPlacement::spreadType),
                                    ExclusionZone.CODEC
                                            .fieldOf("tree_exclusion_zone")
                                            .forGetter(p -> p.trees))
                            .apply(instance, CampPlacement::new))
            .validate(p -> p.spacing() > p.separation()
                    ? DataResult.success(p)
                    : DataResult.error(() -> "Camp spacing must exceed separation"));

    private final ExclusionZone trees;

    private CampPlacement(
            Vec3i offset,
            FrequencyReductionMethod reduction,
            float frequency,
            int salt,
            Optional<ExclusionZone> trunks,
            int spacing,
            int separation,
            RandomSpreadType spread,
            ExclusionZone trees) {
        super(offset, reduction, frequency, salt, trunks, spacing, separation, spread);
        this.trees = trees;
    }

    @Override
    public boolean applyInteractionsWithOtherStructures(ChunkGeneratorStructureState state, int x, int z) {
        return super.applyInteractionsWithOtherStructures(state, x, z)
                && !state.hasStructureChunkInRange(trees.otherSet(), x, z, trees.chunkCount());
    }

    @Override
    public StructurePlacementType<?> type() {
        return StructureRegistry.CAMP_PLACEMENT.get();
    }
}
