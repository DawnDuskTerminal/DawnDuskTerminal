package com.dawnduskterminal.modules.portal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.portal.content.Canocan;
import com.dawnduskterminal.modules.portal.content.NetherGate;
import com.dawnduskterminal.modules.portal.content.PortalFluid;
import com.dawnduskterminal.modules.portal.content.PortalFluidBlock;
import com.dawnduskterminal.modules.portal.content.PortalWaterfall;
import com.dawnduskterminal.modules.portal.content.TwilightPoolPortal;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * 传送门模块的注册表：流体、方块与方块实体各一张表，另带门所需的一方块兴趣点
 *
 * <p>{@code DeferredRegister} 的条目在字段初始化时收集，所以每个内容类都必须被调用一次
 * {@code touch()} 才会注册。{@link #register(IEventBus)} 先按依赖顺序触达全部内容类，再逐张表注册。
 */
public final class ModPortal {
    /** 流体类型与流体处于两个注册表，但共用同一个 ID，见 {@link PortalFluid} */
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
        PortalFluid.touch();
        PortalFluidBlock.touch();
        NetherGate.touch();
        TwilightPoolPortal.touch();
        PortalWaterfall.touch();
        Canocan.touch();
        FLUID_TYPES.register(bus);
        FLUIDS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        ModPortalPois.register(bus);
    }

    private ModPortal() {}
}
