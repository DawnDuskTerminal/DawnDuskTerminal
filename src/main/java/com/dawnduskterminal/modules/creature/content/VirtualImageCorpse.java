package com.dawnduskterminal.modules.creature.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class VirtualImageCorpse {
    public static final String ID = "virtual_image_corpse";
    public static final DeferredHolder<EntityType<?>, EntityType<RagdollCorpseEntity>> TYPE = entity(
            ID,
            EntityType.Builder.<RagdollCorpseEntity>of(
                            (type, level) -> RagdollCorpseEntity.create(type, level, RagdollSkeleton.VIRTUAL_IMAGE),
                            MobCategory.MISC)
                    .sized(0.6f, 1.875f)
                    .noSave()
                    .noSummon()
                    .clientTrackingRange(10)
                    .updateInterval(2));

    public static void touch() {}

    private VirtualImageCorpse() {}
}
