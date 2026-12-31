package com.dawnduskterminal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.world.structure.BandProcessor;
import com.dawnduskterminal.world.structure.HospitalProcessor;
import com.dawnduskterminal.world.structure.TwilightOakTreehouseProcessor;
import com.dawnduskterminal.world.structure.WarehouseCargoProcessor;
import com.dawnduskterminal.world.structure.WatchtowerProcessor;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ProcessorRegistry {
    public static final DeferredRegister<StructureProcessorType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, DawnDuskTerminal.MOD_ID);

    /** 只保留某个 y 区间的方块，见 {@link BandProcessor} */
    public static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<BandProcessor>> BAND =
            TYPES.register("band", () -> () -> BandProcessor.CODEC);

    public static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<TwilightOakTreehouseProcessor>>
            TWILIGHT_OAK_TREEHOUSE =
                    TYPES.register("twilight_oak_treehouse", () -> () -> TwilightOakTreehouseProcessor.CODEC);

    public static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<WatchtowerProcessor>>
            WATCHTOWER = TYPES.register("watchtower", () -> () -> WatchtowerProcessor.CODEC);

    public static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<WarehouseCargoProcessor>>
            WAREHOUSE_CARGO = TYPES.register("warehouse_cargo", () -> () -> WarehouseCargoProcessor.CODEC);

    public static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<HospitalProcessor>> HOSPITAL =
            TYPES.register("hospital", () -> () -> HospitalProcessor.CODEC);

    private ProcessorRegistry() {}

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }
}
