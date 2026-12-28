package com.dawnduskterminal.modules.creature.content;

import static com.dawnduskterminal.modules.creature.registry.ModCreatures.entity;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class TestGhast592Corpse {
    public static final String ID = TestGhast592.ID + "_corpse";
    public static final DeferredHolder<EntityType<?>, EntityType<RagdollCorpseEntity>> TYPE = entity(
            ID,
            EntityType.Builder.<RagdollCorpseEntity>of(
                            (type, level) -> RagdollCorpseEntity.create(type, level, RagdollSkeleton.TEST_GHAST_592),
                            MobCategory.MISC)
                    .sized(0.6F, 0.6F)
                    .noSave()
                    .noSummon()
                    .clientTrackingRange(8)
                    .updateInterval(2));

    public static void touch() {}

    private TestGhast592Corpse() {}
}
