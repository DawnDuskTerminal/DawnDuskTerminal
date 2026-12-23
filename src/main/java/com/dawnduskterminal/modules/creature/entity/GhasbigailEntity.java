package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.ysm.GhasbigailYsm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

public final class GhasbigailEntity extends GhastFruityEntity {
    public GhasbigailEntity(EntityType<? extends GhastFruityEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return GhastFruityEntity.createAttributes()
                .add(Attributes.FOLLOW_RANGE, 124)
                .add(Attributes.MAX_HEALTH, 36)
                .add(Attributes.ARMOR, 2);
    }

    @Override
    public YsmModel defaultYsmModel() {
        return GhasbigailYsm.MAIN;
    }

    @Override
    public void setHeldBlock(HeldBlock block) {
        super.setHeldBlock(HeldBlock.NONE);
    }
}
