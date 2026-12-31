package com.dawnduskterminal.modules.experiment.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;
import com.dawnduskterminal.modules.experiment.e115.content.Experiment115Pillar;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.SortedMap;

/** 试验物品模块的注册表与内容索引。 */
public final class ExperimentRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DawnDuskTerminal.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DawnDuskTerminal.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, DawnDuskTerminal.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, DawnDuskTerminal.MOD_ID);

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, DawnDuskTerminal.MOD_ID);

    /**
     * 实体类型的登记入口。{@link EntityType.Builder#build(String)} 要的 id 与注册名是同一个，
     * 两者都由本方法的 {@code name} 传下去，调用点因此只写一次名字
     */
    public static <T extends Entity> DeferredHolder<EntityType<?>, EntityType<T>> register(
            String name, EntityType.Builder<T> builder) {
        return ENTITIES.register(name, () -> builder.build(name));
    }

    private static ExperimentCatalog catalog;

    public static void register(IEventBus bus) {
        catalog = new ExperimentCatalog();
        Experiment115Pillar.touch();
        ExpowheelFleshbook.touch();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
    }

    /** 已经有自己那张图标的试验物品，按序号升序 */
    public static SortedMap<Integer, DeferredItem<Item>> textured() {
        return catalog.textured();
    }

    /** 真正的占位：图标还借 {@code experiment_temp.png} 的空号，按序号升序 */
    public static SortedMap<Integer, DeferredItem<Item>> placeholders() {
        return catalog.placeholders();
    }

    /** 有自己行为的试验物品，按序号升序 */
    public static SortedMap<Integer, DeferredItem<? extends Item>> behaviorItems() {
        return catalog.behaviorItems();
    }

    /** 所有没有行为的试验物品：有自己贴图的 + 占位，按序号升序 */
    public static SortedMap<Integer, DeferredItem<Item>> simpleItems() {
        return catalog.simpleItems();
    }

    /** 001~114 的全部试验物品，按序号升序。创造栏按这张表摆 */
    public static SortedMap<Integer, DeferredItem<? extends Item>> numberedItems() {
        return catalog.numberedItems();
    }

    private ExperimentRegistry() {}
}
