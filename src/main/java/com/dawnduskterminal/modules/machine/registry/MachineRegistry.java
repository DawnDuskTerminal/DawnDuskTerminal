package com.dawnduskterminal.modules.machine.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.machine.content.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class MachineRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DawnDuskTerminal.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DawnDuskTerminal.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, DawnDuskTerminal.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, DawnDuskTerminal.MOD_ID);

    public static void register(IEventBus bus) {
        ScorchingTwilight.touch();
        E115Regenerator.touch();
        CarminiteFire.touch();
        CampCarminiteFire.touch();
        AntibuilderType2.touch();
        AntibuildBlockType2.touch();
        TowerdevBuilderType2.touch();
        TowerdevBuiltType2.touch();
        DroneBuilt.touch();
        LockedTower.touch();
        AntibuiltBlock.touch();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
    }

    private MachineRegistry() {}
}
