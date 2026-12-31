package com.dawnduskterminal.modules.trophy.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.trophy.content.ArmorStatue;
import com.dawnduskterminal.modules.trophy.content.Paintings;
import com.dawnduskterminal.modules.trophy.content.RangerFigurine;
import com.dawnduskterminal.modules.trophy.content.Trophies;
import com.dawnduskterminal.modules.trophy.entity.RangerFigurineEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 奖杯模块的注册表。
 */
public final class TrophyRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DawnDuskTerminal.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DawnDuskTerminal.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, DawnDuskTerminal.MOD_ID);

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, DawnDuskTerminal.MOD_ID);

    /**
     * 被红石信号甩出去的游侠雕像：飞行、伤害与落地变回方块都在实体里，
     * 见 {@link RangerFigurineEntity}。碰撞箱取雕像方块的形状，逐 tick 同步位置
     */
    public static final DeferredHolder<EntityType<?>, EntityType<RangerFigurineEntity>> RANGER_FIGURINE = register(
            RangerFigurine.ID,
            EntityType.Builder.<RangerFigurineEntity>of(RangerFigurineEntity::new, MobCategory.MISC)
                    .sized(RangerFigurineEntity.WIDTH, RangerFigurineEntity.HEIGHT)
                    .clientTrackingRange(8)
                    .updateInterval(1));

    /**
     * 实体类型的登记入口。{@link EntityType.Builder#build(String)} 要的 id 与注册名是同一个，
     * 两者都由本方法的 {@code name} 传下去，调用点因此只写一次名字
     */
    public static <T extends Entity> DeferredHolder<EntityType<?>, EntityType<T>> register(
            String name, EntityType.Builder<T> builder) {
        return ENTITIES.register(name, () -> builder.build(name));
    }

    public static void register(IEventBus bus) {
        RangerFigurine.touch();
        ArmorStatue.touch();
        BLOCKS.register(bus);
        BLOCK_ENTITIES.register(bus);
        Trophies.touch();
        Paintings.touch();
        ITEMS.register(bus);
        ENTITIES.register(bus);
    }

    private TrophyRegistry() {}
}
