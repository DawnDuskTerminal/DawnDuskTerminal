package com.dawnduskterminal.modules.creature.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;

/** 活体盔甲的尸体：与 {@link RangerCorpse} 同一套实体类，体型由 {@link RagdollSkeleton#LIVING_ARMOR} 决定。 */
public final class LivingArmorCorpse {
    public static final String ID = "living_armor_corpse";
    public static final DeferredHolder<EntityType<?>, EntityType<RagdollCorpseEntity>> TYPE = entity(
            ID,
            EntityType.Builder.<RagdollCorpseEntity>of(
                            (type, level) -> RagdollCorpseEntity.create(type, level, RagdollSkeleton.LIVING_ARMOR),
                            MobCategory.MISC)
                    .sized(0.6F, 0.6F)
                    .noSave()
                    .noSummon()
                    .clientTrackingRange(8)
                    .updateInterval(2));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private LivingArmorCorpse() {}
}
