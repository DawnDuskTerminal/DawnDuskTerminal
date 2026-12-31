package com.dawnduskterminal.modules.creature.ghast;

import com.dawnduskterminal.advancement.ChronoAdvancements;
import com.dawnduskterminal.registry.DimensionRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;

import javax.annotation.Nullable;

/** 每颗射弹分别记录同一名玩家与同一只恶魂之间的连续往返。 */
public final class GhastVolley {
    private static final String RALLY = "dawnduskterminal:ghast_volley";

    /** 原版完成改向后、移交射弹归属前调用，此时仍可确认来球的发射者。 */
    public static void onDeflection(Projectile shot, @Nullable Entity deflector, boolean playerReturn) {
        var data = shot.getPersistentData();
        if (!playerReturn
                || !(deflector instanceof ServerPlayer player)
                || !shot.level().dimension().equals(DimensionRegistry.CHRONO)
                || !(shot.getOwner() instanceof Mob ghast)
                || !GhastKin.isGhastFamily(ghast)) {
            data.remove(RALLY);
            return;
        }
        CompoundTag rally = data.getCompound(RALLY);
        if (!samePair(rally, player, ghast) || rally.getBoolean("Outbound")) {
            rally = new CompoundTag();
            rally.putUUID("Player", player.getUUID());
            rally.putUUID("Ghast", ghast.getUUID());
            data.put(RALLY, rally);
        }
        rally.putBoolean("Outbound", true);
    }

    static void onGhastReturn(Projectile shot, Mob ghast, @Nullable Entity previousOwner) {
        var data = shot.getPersistentData();
        if (!data.contains(RALLY)) return;
        CompoundTag rally = data.getCompound(RALLY);
        if (!(previousOwner instanceof ServerPlayer player)
                || !shot.level().dimension().equals(DimensionRegistry.CHRONO)
                || !rally.getBoolean("Outbound")
                || !samePair(rally, player, ghast)) {
            data.remove(RALLY);
            return;
        }
        if (rally.getBoolean("CompletedOne")) {
            data.remove(RALLY);
            ChronoAdvancements.award(player, "ping_pong");
        } else {
            rally.putBoolean("Outbound", false);
            rally.putBoolean("CompletedOne", true);
        }
    }

    private static boolean samePair(CompoundTag rally, ServerPlayer player, Mob ghast) {
        return rally.hasUUID("Player")
                && rally.getUUID("Player").equals(player.getUUID())
                && rally.hasUUID("Ghast")
                && rally.getUUID("Ghast").equals(ghast.getUUID());
    }

    private GhastVolley() {}
}
