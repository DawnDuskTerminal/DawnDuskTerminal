package com.dawnduskterminal.modules.food.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.food.block.SusCakeBlock;
import com.dawnduskterminal.modules.food.content.SusCakes;
import com.dawnduskterminal.modules.food.item.SusCakeItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Map;

/**
 * 食品模块的注册表：方块与物品各一张表
 *
 * <p>{@code DeferredRegister} 的条目在字段初始化时收集，所以 {@link SusCakes} 必须被调用一次
 * {@code touch()} 才会注册。{@link #register(IEventBus)} 先触达内容类，再逐张表注册。
 */
public final class SusCakeRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DawnDuskTerminal.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DawnDuskTerminal.MOD_ID);

    public static void register(IEventBus bus) {
        SusCakes.touch();
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }

    /** 七种可疑蛋糕的方块，按口味表顺序 */
    public static Map<String, DeferredBlock<SusCakeBlock>> susCakes() {
        return SusCakes.CAKES;
    }

    /** 七种可疑蛋糕的物品，键与 {@link #susCakes()} 一一对应 */
    public static Map<String, DeferredItem<SusCakeItem>> items() {
        return SusCakes.SLICES;
    }

    private SusCakeRegistry() {}
}
