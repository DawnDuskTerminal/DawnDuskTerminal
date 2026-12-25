package com.dawnduskterminal.modules.portal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.portal.content.NetherGate;
import com.dawnduskterminal.modules.portal.content.TwilightPoolPortal;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 传送门模块的注册表：门方块一张表，另带门所需的一方块兴趣点
 *
 * <p>流体、瀑布与容器由流体模块持有，见 {@code FluidRegistry}。
 */
public final class PortalRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DawnDuskTerminal.MOD_ID);

    public static void register(IEventBus bus) {
        NetherGate.touch();
        TwilightPoolPortal.touch();
        BLOCKS.register(bus);
        PortalPoiRegistry.register(bus);
    }

    private PortalRegistry() {}
}
