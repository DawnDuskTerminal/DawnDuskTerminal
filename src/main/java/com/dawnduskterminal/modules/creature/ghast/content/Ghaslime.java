package com.dawnduskterminal.modules.creature.ghast.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;
import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.spawnEgg;

import com.dawnduskterminal.modules.creature.ghast.GhaslimeEntity;
import com.dawnduskterminal.modules.creature.ghast.GhaslimeFireball;
import com.dawnduskterminal.modules.creature.ghast.GhaslimeHatchling;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class Ghaslime {

    public static final String ID = "ghaslime";

    public static final DeferredHolder<EntityType<?>, EntityType<GhaslimeEntity>> ENTITY = entity(
            ID,
            EntityType.Builder.of(GhaslimeEntity::new, MobCategory.MONSTER)
                    .sized(0.5F, 0.5F)
                    .eyeHeight(0.325F)
                    .fireImmune()
                    .clientTrackingRange(10));

    public static final DeferredHolder<EntityType<?>, EntityType<GhaslimeHatchling>> HATCHLING = entity(
            ID + "_hatchling",
            EntityType.Builder.of(GhaslimeHatchling::new, MobCategory.MONSTER)
                    .sized(0.5F, 0.5F)
                    .eyeHeight(0.25F)
                    .fireImmune()
                    .clientTrackingRange(10));
    public static final DeferredItem<DeferredSpawnEggItem> SPAWN_EGG = spawnEgg(ENTITY, 0xECE1DF, 0xA92139);

    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(ENTITY.get(), GhaslimeEntity.createAttributes().build());
        event.put(
                HATCHLING.get(),
                GhaslimeHatchling.createAttributes()
                        .add(Attributes.MAX_HEALTH, 3)
                        .add(Attributes.FOLLOW_RANGE, 24)
                        .build());
    }

    public static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(
                ENTITY.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                GhaslimeEntity::checkGhaslimeSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    public static final DeferredHolder<EntityType<?>, EntityType<GhaslimeFireball>> FIREBALL = entity(
            ID + "_fireball",
            EntityType.Builder.of(GhaslimeFireball::new, MobCategory.MISC)
                    .sized(0.35F, 0.35F)
                    .updateInterval(1));

    public static void touch() {}

    private Ghaslime() {}
}
