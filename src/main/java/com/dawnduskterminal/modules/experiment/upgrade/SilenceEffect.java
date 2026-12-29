package com.dawnduskterminal.modules.experiment.upgrade;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.ModEffects;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;

/** 沉默按伤害的所有者判定，因此同时阻止近战、射弹与可追溯来源的爆炸伤害。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class SilenceEffect extends MobEffect {
    public SilenceEffect() {
        super(MobEffectCategory.HARMFUL, 0x9D649C);
    }

    @SubscribeEvent
    public static void preventDamage(EntityInvulnerabilityCheckEvent event) {
        var source = event.getSource();
        var attacker = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
        if (attacker instanceof LivingEntity living
                && living != event.getEntity()
                && living.hasEffect(ModEffects.SILENCE)) {
            event.setInvulnerable(true);
        }
    }
}
