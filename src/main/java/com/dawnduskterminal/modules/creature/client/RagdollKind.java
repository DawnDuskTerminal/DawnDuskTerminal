package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.modules.creature.ghast.GhaslimeEntity;
import com.dawnduskterminal.modules.creature.ghast.content.Ghasbigail;
import com.dawnduskterminal.modules.creature.ghast.content.Ghaslime;
import com.dawnduskterminal.modules.creature.ghast.content.GhastElite;
import com.dawnduskterminal.modules.creature.ghast.content.GhastFruity;
import com.dawnduskterminal.modules.creature.ghast.content.Ghayelliupiter;
import com.dawnduskterminal.modules.creature.ghast.content.TestGhast592;
import com.dawnduskterminal.modules.creature.ghast.content.TowerGhast;
import com.dawnduskterminal.modules.creature.goblinknight.content.GoblinKnight;
import com.dawnduskterminal.modules.creature.livingarmor.content.LivingArmor;
import com.dawnduskterminal.modules.creature.ranger.content.ForestRanger;
import com.dawnduskterminal.modules.creature.virtualimage.content.VirtualImage;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import twilightforest.init.TFEntities;

import java.util.function.Supplier;

enum RagdollKind {
    FOREST_RANGER(() -> ForestRanger.FOREST_RANGER.get()),
    GOBLIN_KNIGHT(() -> GoblinKnight.ENTITY.get()),
    LIVING_ARMOR(() -> LivingArmor.LIVING_ARMOR.get()),
    GHAST_ELITE(() -> GhastElite.GHAST_ELITE.get()),
    GHAST_FRUITY(() -> GhastFruity.GHASTFRUITY.get()),
    VIRTUAL_IMAGE(() -> VirtualImage.VIRTUAL_IMAGE.get()),
    TEST_GHAST_592(() -> TestGhast592.ENTITY.get()),
    TOWER_GHAST(() -> TowerGhast.TOWER_GHAST.get()),
    ZOMBIE(() -> EntityType.ZOMBIE),
    LOYAL_ZOMBIE(() -> TFEntities.LOYAL_ZOMBIE.get()),
    GHAYELLIUPITER(() -> Ghayelliupiter.MOTHER.get()),
    GHASBIGAIL(() -> Ghasbigail.DRONE.get()),
    GHASLIME(() -> Ghaslime.ENTITY.get()),
    GHASLIME_HATCHLING(() -> Ghaslime.HATCHLING.get());

    private static final RagdollKind[] ALL = values();
    private final Supplier<EntityType<?>> source;

    RagdollKind(Supplier<EntityType<?>> source) {
        this.source = source;
    }

    boolean standardZombie() {
        return this == ZOMBIE || this == LOYAL_ZOMBIE;
    }

    static RagdollKind of(Mob mob) {
        for (var kind : ALL) {
            if (kind.source.get() != mob.getType()) continue;
            if (kind.standardZombie() && (mob.isBaby() || mob.getScale() != 1.0f)) return null;
            if (kind == GHASLIME || kind == GHASLIME_HATCHLING) {
                int size = kind == GHASLIME ? ((GhaslimeEntity) mob).getSize() : 1;
                if (!withinTerrainBudget(size, mob.getBbWidth())) return null;
            }
            return kind;
        }
        return null;
    }

    static boolean withinTerrainBudget(int size, float width) {
        // 两种实体的注册宽度均为半格，成年个体的尺寸与实体缩放会依次作用于宽度。
        int maxSize = 24;
        return size >= 1 && size <= maxSize && width > 0 && width <= .5F * maxSize;
    }
}
