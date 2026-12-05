package com.dawnduskterminal.modules.trophy.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.trophy.content.Paintings;
import com.dawnduskterminal.modules.trophy.content.Trophies;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 奖杯模块的物品注册表
 */
public final class ModTrophies {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DawnDuskTerminal.MOD_ID);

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

    public static void register(IEventBus bus) {
        Trophies.touch();
        Paintings.touch();
        ITEMS.register(bus);
        ENTITIES.register(bus);
    }

    private ModTrophies() {}
}
