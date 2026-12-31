package com.dawnduskterminal.modules.equipment;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.registry.ArmorMaterialRegistry;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class CarminiteArmor {
    private CarminiteArmor() {}

    @SubscribeEvent
    public static void onMeleeHit(LivingDamageEvent.Post event) {
        var source = event.getSource();
        var victim = event.getEntity();
        if (victim.level().isClientSide
                || event.getNewDamage() <= 0
                || !(source.getEntity() instanceof LivingEntity attacker)
                || attacker == victim
                || source.getDirectEntity() != attacker
                || !(source.is(DamageTypes.MOB_ATTACK)
                        || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
                        || source.is(DamageTypes.PLAYER_ATTACK))) return;
        int pieces = count(victim);
        if (pieces > 0 && victim.getRandom().nextFloat() < pieces * 0.15F) {
            attacker.addEffect(new MobEffectInstance(MobEffects.POISON, 100), victim);
        }
        if (count(attacker) == 4) {
            victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100), attacker);
        }
    }

    private static int count(LivingEntity wearer) {
        int pieces = 0;
        for (var stack : wearer.getArmorSlots()) {
            if (stack.getItem() instanceof ArmorItem armor
                    && armor.getMaterial().is(ArmorMaterialRegistry.CARMINITE.getKey())
                    && wearer.getItemBySlot(armor.getEquipmentSlot()) == stack) pieces++;
        }
        return pieces;
    }
}
