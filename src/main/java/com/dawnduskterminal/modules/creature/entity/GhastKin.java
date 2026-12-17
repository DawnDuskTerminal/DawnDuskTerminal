package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.world.ChronoRain;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import twilightforest.entity.boss.UrGhast;

/** 继承原版恶魂的实体自动加入同族，使用其他基类的恶魂实现 Member 即可。 */
public final class GhastKin {
    public interface Member {}

    private static final String CARMINITE_SHOT = "dawnduskterminal:carminite_shot";
    private static final String KIN_SHOT = "dawnduskterminal:ghast_projectile";

    public static boolean isGhastFamily(Entity entity) {
        return entity instanceof Ghast || entity instanceof Member || entity instanceof UrGhast;
    }

    public static boolean isKin(Entity owner, Entity other) {
        return owner == other || isGhastFamily(owner) && isGhastFamily(other);
    }

    /** 发射者死亡或卸载后仍保留射弹所属阵营。发生反射时以当前所有者为准。 */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide
                && !event.loadedFromDisk()
                && event.getEntity() instanceof Projectile shot
                && (isGhastFamily(shot.getOwner()) || shot.getOwner() == null && shot instanceof GhastEliteTear)) {
            markShot(shot);
        }
    }

    public static void markShot(Projectile shot) {
        shot.getPersistentData().putBoolean(KIN_SHOT, true);
        if (usesCarminiteFire(shot.getOwner())) shot.getPersistentData().putBoolean(CARMINITE_SHOT, true);
    }

    public static boolean usesCarminiteFire(Entity owner) {
        return owner instanceof GhayelliupiterEntity
                || owner instanceof GhasbigailEntity
                || owner instanceof GhaslimeEntity
                || owner instanceof GhaslimeHatchling
                || owner instanceof GhastFruityEntity fruity && fruity.isCarrierDrone()
                || isGhastFamily(owner) && ChronoRain.isWhiteLand(owner.level().getBiome(owner.blockPosition()));
    }

    public static boolean carminiteIgnition(Entity source, Level level, BlockPos pos) {
        if (source instanceof Projectile shot) {
            if (shot.getPersistentData().getBoolean(CARMINITE_SHOT)) return true;
            if (!isFamilyShot(shot)) return false;
            return usesCarminiteFire(shot.getOwner())
                    || ChronoRain.isWhiteLand(level.getBiome(pos))
                    || ChronoRain.isWhiteLand(level.getBiome(shot.blockPosition()));
        }
        return usesCarminiteFire(source) || isGhastFamily(source) && ChronoRain.isWhiteLand(level.getBiome(pos));
    }

    public static boolean isFamilyShot(Projectile shot) {
        Entity owner = shot.getOwner();
        // 无主泪滴只来自白地泪雨，属于恶魂同族射弹；玩家武器射出的泪滴有玩家发射者，不算同族。
        if (owner != null) return isGhastFamily(owner);
        return shot instanceof GhastEliteTear || shot.getPersistentData().getBoolean(KIN_SHOT);
    }

    public static boolean blocksDamage(Entity victim, DamageSource source) {
        if (!isGhastFamily(victim)) return false;
        Entity direct = source.getDirectEntity();
        return isGhastFamily(source.getEntity())
                || isGhastFamily(direct)
                || direct instanceof Projectile shot && isFamilyShot(shot);
    }

    public static void onInvulnerability(EntityInvulnerabilityCheckEvent event) {
        if (blocksDamage(event.getEntity(), event.getSource())) event.setInvulnerable(true);
    }

    private GhastKin() {}
}
