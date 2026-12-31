package com.dawnduskterminal.modules.creature.surface.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;

import com.dawnduskterminal.modules.creature.surface.SurfaceAnomalyEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * 生物模块的「液面异常」：贴在液面裂缝上的不可见标记实体。
 */
public final class SurfaceAnomaly {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "surface_anomaly";

    /**
     * 液面异常本体：碰撞箱 0.1 见方，无属性、不参与刷怪表，落点由
     * {@link com.dawnduskterminal.modules.creature.surface.SurfaceAnomalySpawner} 自行判定
     *
     * <p>{@code noSave} 与 {@code noSummon} 都是刻意的：它只是液面裂缝的可视与判定占位，
     * 存档重载后由刷怪器重新算一遍，玩家手里也不该有一枚能放出它的物品
     */
    public static final DeferredHolder<EntityType<?>, EntityType<SurfaceAnomalyEntity>> ENTITY = entity(
            ID,
            EntityType.Builder.of(SurfaceAnomalyEntity::new, MobCategory.MISC)
                    .sized(0.1F, 0.1F)
                    .noSave()
                    .noSummon()
                    .clientTrackingRange(4)
                    .updateInterval(1));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private SurfaceAnomaly() {}
}
