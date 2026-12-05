package com.dawnduskterminal.common;

import com.dawnduskterminal.modules.creature.entity.GhastEliteTear;
import com.dawnduskterminal.modules.experiment.entity.ExpowheelEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** 不同射弹连续命中时，仅略过同类射弹造成的受击冷却。 */
public final class VolleyDamage {
    private VolleyDamage() {}

    public static boolean hurt(LivingEntity target, DamageSource source, float amount) {
        DamageSource previous = target.getLastDamageSource();
        Entity shot = source.getDirectEntity();
        Entity last = previous == null ? null : previous.getDirectEntity();
        boolean sameVolleyType = (shot instanceof ExpowheelEntity && last instanceof ExpowheelEntity)
                || (shot instanceof GhastEliteTear tear
                        && tear.isRain()
                        && last instanceof GhastEliteTear other
                        && other.isRain());
        if (target.invulnerableTime <= 10 || shot == last || !sameVolleyType) {
            return target.hurt(source, amount);
        }

        int cooldown = target.invulnerableTime;
        target.invulnerableTime = 0;
        try {
            return target.hurt(source, amount);
        } finally {
            target.invulnerableTime = Math.max(cooldown, target.invulnerableTime);
        }
    }
}
