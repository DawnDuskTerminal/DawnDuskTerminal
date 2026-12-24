package com.dawnduskterminal.modules.creature.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;

/** 两种弦共用同一尸体类型。首帧携带体型和缩放。 */
public final class StringCorpse {
    public static final String ID = "string_corpse";
    public static final DeferredHolder<EntityType<?>, EntityType<RagdollCorpseEntity>> TYPE = entity(
            ID,
            EntityType.Builder.<RagdollCorpseEntity>of(
                            (type, level) -> RagdollCorpseEntity.create(type, level, RagdollSkeleton.STRING_SMALL),
                            MobCategory.MISC)
                    .sized(2.25f, 2.25f)
                    .noSave()
                    .noSummon()
                    .clientTrackingRange(10)
                    .updateInterval(2));

    public static void touch() {}

    private StringCorpse() {}
}
