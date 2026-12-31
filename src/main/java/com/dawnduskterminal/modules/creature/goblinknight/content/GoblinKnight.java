package com.dawnduskterminal.modules.creature.goblinknight.content;

import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.entity;
import static com.dawnduskterminal.modules.creature.registry.CreatureRegistry.spawnEgg;

import com.dawnduskterminal.modules.creature.goblinknight.GoblinKnightEntity;
import com.dawnduskterminal.modules.ysm.GoblinKnightYsm;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** 测试哥布林593可通过刷怪蛋和召唤命令生成。 */
public final class GoblinKnight {
    public static final String ID = "goblin_knight";
    private static final float UNIT = GoblinKnightYsm.SCALE / 16.0F;

    public static final DeferredHolder<EntityType<?>, EntityType<GoblinKnightEntity>> ENTITY = entity(
            ID,
            EntityType.Builder.of(GoblinKnightEntity::new, MobCategory.MONSTER)
                    .sized(12.0F * UNIT, 35.5F * UNIT)
                    .eyeHeight(28.18F * UNIT)
                    .clientTrackingRange(10));

    public static final DeferredItem<DeferredSpawnEggItem> SPAWN_EGG = spawnEgg(ENTITY, 0x64733D, 0xD5DAE0);

    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(ENTITY.get(), GoblinKnightEntity.createAttributes().build());
    }

    public static void touch() {}

    private GoblinKnight() {}
}
