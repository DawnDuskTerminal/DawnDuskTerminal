package com.dawnduskterminal.modules.creature.mosquito.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;
import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.spawnEgg;

import com.dawnduskterminal.modules.creature.mosquito.MosquitoEntity;
import com.dawnduskterminal.modules.creature.mosquito.MosquitoSpawns;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class Mosquito {
    public static final String ID = "mosquito";
    public static final DeferredHolder<EntityType<?>, EntityType<MosquitoEntity>> ENTITY = entity(
            ID,
            EntityType.Builder.of(MosquitoEntity::new, MobCategory.MONSTER)
                    .sized(0.15F, 0.11F)
                    .eyeHeight(0.07F)
                    .clientTrackingRange(8));
    public static final DeferredItem<DeferredSpawnEggItem> SPAWN_EGG = spawnEgg(ENTITY, 0x514139, 0xA9D1CC);

    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(ENTITY.get(), MosquitoEntity.createAttributes().build());
    }

    public static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(
                ENTITY.get(),
                MosquitoSpawns::fits,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                MosquitoSpawns::checkRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    public static void touch() {}

    private Mosquito() {}
}
