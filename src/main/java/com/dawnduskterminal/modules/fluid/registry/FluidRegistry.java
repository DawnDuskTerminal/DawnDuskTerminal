package com.dawnduskterminal.modules.fluid.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.fluid.content.Canocan;
import com.dawnduskterminal.modules.fluid.content.PassionateTwilight;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import com.dawnduskterminal.modules.fluid.content.Waterfall;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * 流体模块的注册表：流体类型、流体、方块、物品、方块实体与数据组件各一张表
 */
public final class FluidRegistry {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, DawnDuskTerminal.MOD_ID);

    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, DawnDuskTerminal.MOD_ID);

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DawnDuskTerminal.MOD_ID);

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DawnDuskTerminal.MOD_ID);

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, DawnDuskTerminal.MOD_ID);

    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, DawnDuskTerminal.MOD_ID);

    public static void register(IEventBus bus) {
        COMPONENTS.register(bus);
        bus.addListener(Canocan::registerCapabilities);
        UnstableLiquid.touch();
        PassionateTwilight.touch();
        Waterfall.touch();
        Canocan.touch();
        FLUID_TYPES.register(bus);
        FLUIDS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
    }

    /**
     * 流体流动形态的注册名：{@code flowing_} 前缀加静止形态的 id
     */
    public static String flowingFluidId(String id) {
        return "flowing_" + id;
    }

    private FluidRegistry() {}
}
