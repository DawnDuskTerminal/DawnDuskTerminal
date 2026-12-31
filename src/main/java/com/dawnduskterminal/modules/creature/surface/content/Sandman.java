package com.dawnduskterminal.modules.creature.surface.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;
import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.spawnEgg;

import com.dawnduskterminal.modules.creature.surface.SandmanEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** 沙人在蓝色沙漠的路之沙上自然生成。 */
public final class Sandman {
    public static final String ID = "sandman";
    public static final DeferredHolder<EntityType<?>, EntityType<SandmanEntity>> ENTITY = entity(
            ID,
            EntityType.Builder.of(SandmanEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F)
                    .eyeHeight(1.62F)
                    .clientTrackingRange(10));
    public static final DeferredItem<DeferredSpawnEggItem> SPAWN_EGG = spawnEgg(ENTITY, 0xCBDAD5, 0x98AABD);

    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(ENTITY.get(), SandmanEntity.createAttributes().build());
    }

    public static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(
                ENTITY.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SandmanEntity::checkSandmanSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    public static void touch() {}

    private Sandman() {}
}
