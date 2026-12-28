package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.ysm.TestGhast592Ysm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** 沿用高塔恶魂的行为、同族判定与模型包同步。 */
public final class TestGhast592Entity extends TowerGhastEntity {
    public TestGhast592Entity(EntityType<? extends TestGhast592Entity> type, Level level) {
        super(type, level);
    }

    @Override
    public String mainAnimation(boolean moving) {
        return moving ? "walk" : "idle";
    }

    @Override
    public YsmModel defaultYsmModel() {
        return TestGhast592Ysm.MAIN;
    }
}
