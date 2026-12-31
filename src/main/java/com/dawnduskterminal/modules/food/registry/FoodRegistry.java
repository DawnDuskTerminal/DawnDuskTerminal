package com.dawnduskterminal.modules.food.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.food.content.SusCakes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 食品模块的注册表
 */
public final class FoodRegistry {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DawnDuskTerminal.MOD_ID);

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DawnDuskTerminal.MOD_ID);

    public static void register(IEventBus bus) {
        SusCakes.touch();
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }

    private FoodRegistry() {}
}
