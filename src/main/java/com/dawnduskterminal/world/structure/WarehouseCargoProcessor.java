package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.registry.ProcessorRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import javax.annotation.Nullable;

/** 货物只能占用货架上的空位，保留仓库原有的梁柱和装饰。 */
public final class WarehouseCargoProcessor extends StructureProcessor {
    public static final MapCodec<WarehouseCargoProcessor> CODEC = MapCodec.unit(new WarehouseCargoProcessor());

    private WarehouseCargoProcessor() {}

    @Override
    protected StructureProcessorType<?> getType() {
        return ProcessorRegistry.WAREHOUSE_CARGO.get();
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
        var box = settings.getBoundingBox();
        if ((box != null && !box.isInside(current.pos())) || !level.isEmptyBlock(current.pos())) {
            return null;
        }
        return TowerwoodStructure.rotateHollowLog(current, settings.getRotation());
    }
}
