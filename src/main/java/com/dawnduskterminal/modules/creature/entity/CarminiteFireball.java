package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.material.content.Materials;
import com.dawnduskterminal.world.CarminiteBlast;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

public final class CarminiteFireball extends LargeFireball {
    public static final float DAMAGE_POWER = 6.0F;
    public static final float BLOCK_POWER = 2.0F;

    public CarminiteFireball(EntityType<? extends LargeFireball> type, Level level) {
        super(type, level);
        setItem(new ItemStack(Materials.CARMINITE_BALL.get()));
    }

    @Override
    protected void onHit(HitResult hit) {
        if (level() instanceof ServerLevel server && hit.getType() != HitResult.Type.MISS) {
            var p = hit.getLocation();
            CarminiteBlast.fireball(server, this, p.x, p.y, p.z);
            discard();
        }
    }
}
