package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/** 把布娃娃各段碰撞形状提供给原版实体碰撞查询。 */
public final class RagdollCollision {
    private RagdollCollision() {}

    public static boolean skips(Entity source) {
        return !(source instanceof net.minecraft.world.entity.LivingEntity)
                || source.isSpectator()
                || source.noPhysics
                || source instanceof RagdollCorpseEntity;
    }

    public static List<VoxelShape> add(EntityGetter world, Entity source, AABB query) {
        if (skips(source) || query.getSize() < 1.0e-7) {
            return List.of();
        }
        List<RagdollCorpseEntity> corpses = world.getEntitiesOfClass(RagdollCorpseEntity.class, query);
        if (corpses.isEmpty()) {
            return List.of();
        }
        List<VoxelShape> shapes = new ArrayList<>();
        AABB expanded = query.inflate(1.0e-7);
        for (RagdollCorpseEntity corpse : corpses) {
            if (corpse == source || corpse.isRemoved()) continue;
            for (VoxelShape shape : corpse.collisionShapes()) {
                if (shape.bounds().intersects(expanded)) {
                    shapes.add(shape);
                }
            }
        }
        return shapes;
    }
}
