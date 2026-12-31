package com.dawnduskterminal.modules.terrain.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.terrain.content.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 地形模块的注册表：方块与物品各一张表
 *
 * <p>{@code DeferredRegister} 的条目在字段初始化时收集，所以每个内容类都必须被调用一次
 * {@code touch()} 才会注册。{@link #register(IEventBus)} 先逐个触达内容类，再逐张表注册。
 */
public final class TerrainRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DawnDuskTerminal.MOD_ID);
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
        RosyGround.touch();
        WhiteLand.touch();
        Jupitrooms.touch();
        BloodOrange.touch();
        TerrainStones.touch();
        TerrainStoneVariants.touch();
        Sands.touch();
        Lichen.touch();
        LichenTuft.touch();
        CharnockitePebbles.touch();
        Cycad.touch();
        SteeleafOre.touch();
        CanopyFrost.touch();
        ChaosStone.touch();
        BlazingBlock.touch();
        TowerWood.touch();
        TowerRunes.touch();
        GhastFoot.touch();
        QuarterStrips.touch();
        Countertops.touch();
        WroughtIronGlass.touch();
        SkygatePine.touch();
        ScarletMolybdenumOre.touch();
        FairyDianthus.touch();
        Sunflowers.touch();
        NightGlowBush.touch();
        LunarLog.touch();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
    }

    private TerrainRegistry() {}
}
