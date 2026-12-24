package com.dawnduskterminal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.world.structure.TreehouseTravellersGearFunction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class LootFunctionRegistry {
    private static final DeferredRegister<LootItemFunctionType<?>> TYPES =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, DawnDuskTerminal.MOD_ID);

    public static final DeferredHolder<LootItemFunctionType<?>, LootItemFunctionType<TreehouseTravellersGearFunction>>
            TREEHOUSE_TRAVELLERS_GEAR = TYPES.register(
                    "treehouse_travellers_gear",
                    () -> new LootItemFunctionType<>(TreehouseTravellersGearFunction.CODEC));

    private LootFunctionRegistry() {}

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }
}
