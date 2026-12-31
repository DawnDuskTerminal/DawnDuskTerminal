package com.dawnduskterminal.modules.creature.ghast.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;
import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.spawnEgg;

import com.dawnduskterminal.modules.creature.ghast.TestGhast592Entity;
import com.dawnduskterminal.modules.creature.ghast.TowerGhastEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** 测试恶魂592仅通过命令或刷怪蛋生成。 */
public final class TestGhast592 {
    public static final String ID = "test_ghast_592";
    public static final DeferredHolder<EntityType<?>, EntityType<TestGhast592Entity>> ENTITY = entity(
            ID,
            EntityType.Builder.of(TestGhast592Entity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .eyeHeight(1.62F)
                    .clientTrackingRange(10)
                    .updateInterval(3));
    public static final DeferredItem<DeferredSpawnEggItem> SPAWN_EGG = spawnEgg(ENTITY, 0xF8E8E5, 0xAD003D);

    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(ENTITY.get(), TowerGhastEntity.createAttributes().build());
    }

    public static void touch() {}

    private TestGhast592() {}
}
