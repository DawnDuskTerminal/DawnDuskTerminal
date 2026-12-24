package com.dawnduskterminal.modules.machine.content;

import com.dawnduskterminal.modules.machine.block.DroneBuiltBlock;
import com.dawnduskterminal.modules.machine.registry.MachineRegistry;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;

public final class DroneBuilt {
    public static final String ID = "drone_built";
    public static final DeferredBlock<DroneBuiltBlock> BLOCK = MachineRegistry.BLOCKS.registerBlock(
            ID,
            DroneBuiltBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(50, 2000)
                    .noOcclusion()
                    .noLootTable()
                    .dynamicShape());

    public static void touch() {}

    private DroneBuilt() {}
}
