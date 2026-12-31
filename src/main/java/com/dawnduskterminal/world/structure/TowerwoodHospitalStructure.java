package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.StructureRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** 塔木医院使用整体模板，生成时为各酿造台独立配置药水。 */
public final class TowerwoodHospitalStructure extends TowerwoodStructure {
    public static final String ID = "towerwood_hospital";
    public static final MapCodec<TowerwoodHospitalStructure> CODEC = simpleCodec(TowerwoodHospitalStructure::new);

    public TowerwoodHospitalStructure(StructureSettings settings) {
        super(settings, DawnDuskTerminal.id(ID + "/main"));
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return surfaceBuilding(context, HospitalProcessor.INSTANCE);
    }

    @Override
    public StructureType<?> type() {
        return StructureRegistry.TOWERWOOD_HOSPITAL.get();
    }
}
