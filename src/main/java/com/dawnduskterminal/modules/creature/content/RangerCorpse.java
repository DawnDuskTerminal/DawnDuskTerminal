package com.dawnduskterminal.modules.creature.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class RangerCorpse {
    public static final String ID = "ranger_corpse";
    public static final DeferredHolder<EntityType<?>, EntityType<RagdollCorpseEntity>> TYPE = entity(
            ID,
            EntityType.Builder.<RagdollCorpseEntity>of(
                            (type, level) -> RagdollCorpseEntity.create(type, level, RagdollSkeleton.FOREST_RANGER),
                            MobCategory.MISC)
                    .sized(0.4F, 0.4F)
                    .noSave()
                    .noSummon()
                    .clientTrackingRange(8)
                    .updateInterval(2));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private RangerCorpse() {}
}
