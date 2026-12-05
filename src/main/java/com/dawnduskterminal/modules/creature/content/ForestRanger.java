package com.dawnduskterminal.modules.creature.content;

import static com.dawnduskterminal.modules.creature.registry.ModCreatures.entity;
import static com.dawnduskterminal.modules.creature.registry.ModCreatures.spawnEgg;

import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** 森林游侠的实体、刷怪蛋与属性注册。 */
public final class ForestRanger {
    public static final String ID = "forest_ranger";

    public static final DeferredHolder<EntityType<?>, EntityType<ForestRangerEntity>> FOREST_RANGER = entity(
            ID,
            EntityType.Builder.of(ForestRangerEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F)
                    .eyeHeight(1.62F)
                    .clientTrackingRange(8));

    public static final DeferredItem<DeferredSpawnEggItem> SPAWN_EGG = spawnEgg(FOREST_RANGER, 0x36462E, 0xB7A483);

    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(FOREST_RANGER.get(), ForestRangerEntity.createAttributes().build());
    }

    public static void touch() {}

    private ForestRanger() {}
}
