package com.dawnduskterminal.modules.creature.ghast;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

/** 同族射弹在撞击结算前改向。泪滴在候选目标筛选阶段穿过同族。 */
public final class GhastDeflect {
    public static final double MIN_SPEED = 0.1D;

    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof Mob mob)
                || !GhastKin.isGhastFamily(mob)) return;
        Projectile shot = event.getProjectile();
        if (shot instanceof GhastEliteTear) return;
        // 本模组恶魂沿用原有的大型火球反射规则，原版恶魂仍可被玩家反击。
        boolean largeFireball = shot instanceof LargeFireball
                && BuiltInRegistries.ENTITY_TYPE
                        .getKey(mob.getType())
                        .getNamespace()
                        .equals(DawnDuskTerminal.MOD_ID);
        if (!largeFireball && !GhastKin.isFamilyShot(shot)) return;
        event.setCanceled(true);
        if (mob.level().isClientSide) return;

        Vec3 incoming = shot.getDeltaMovement();
        Vec3 direction = incoming.lengthSqr() > 1.0E-6D ? incoming.normalize().reverse() : mob.getLookAngle();
        LivingEntity target = mob.getTarget();
        if (target != null && target.isAlive() && !GhastKin.isGhastFamily(target)) {
            Vec3 aim = target.getEyePosition().subtract(mob.getEyePosition());
            if (aim.lengthSqr() > 1.0E-6D) direction = aim.normalize();
        }

        // 按两个碰撞箱各自的半对角线计算最小间距，兼容不同体型及斜向反射。
        double clearance =
                mob.getBoundingBox().getCenter().distanceTo(mob.getBoundingBox().getMaxPosition())
                        + shot.getBoundingBox()
                                .getCenter()
                                .distanceTo(shot.getBoundingBox().getMaxPosition())
                        + .1;
        Vec3 center = mob.getBoundingBox().getCenter().add(direction.scale(clearance));
        var previousOwner = shot.getOwner();
        shot.setOwner(mob);
        GhastKin.markShot(shot);
        shot.setPos(center.add(shot.position().subtract(shot.getBoundingBox().getCenter())));
        shot.setDeltaMovement(direction.scale(Math.max(incoming.length(), MIN_SPEED)));
        shot.hasImpulse = true;
        GhastVolley.onGhastReturn(shot, mob, previousOwner);
        GhastVoice.playVoice(mob, SoundRegistry.GHAST_UNIVERSAL_DEFLECT.get());
    }

    private GhastDeflect() {}
}
