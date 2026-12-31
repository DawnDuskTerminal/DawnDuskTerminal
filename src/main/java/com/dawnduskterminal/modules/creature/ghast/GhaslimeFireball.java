package com.dawnduskterminal.modules.creature.ghast;

import com.dawnduskterminal.modules.creature.ghast.content.Ghaslime;
import com.dawnduskterminal.modules.material.content.Materials;
import com.dawnduskterminal.world.CarminiteBlast;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

public final class GhaslimeFireball extends ThrowableItemProjectile {
    static void fire(LivingEntity owner, LivingEntity target, Vec3 muzzle) {
        var ball = new GhaslimeFireball(Ghaslime.FIREBALL.get(), owner.level());
        ball.setOwner(owner);
        ball.setPos(muzzle);
        ball.setDeltaMovement(
                target.getBoundingBox().getCenter().subtract(muzzle).normalize().scale(0.85));
        owner.level().addFreshEntity(ball);
    }

    public GhaslimeFireball(EntityType<? extends GhaslimeFireball> type, Level level) {
        super(type, level);
    }

    @Override
    protected Item getDefaultItem() {
        return Materials.CARMINITE_BALL.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount > 120) discard();
    }

    @Override
    protected void onHit(HitResult hit) {
        if (level() instanceof ServerLevel server) {
            var p = hit.getLocation();
            server.explode(this, p.x, p.y, p.z, 1, Level.ExplosionInteraction.MOB);
            if (getOwner() != null && EventHooks.canEntityGrief(server, getOwner()))
                CarminiteBlast.scatterFires(server, BlockPos.containing(p), 2, 4, 3);
            discard();
        }
    }
}
