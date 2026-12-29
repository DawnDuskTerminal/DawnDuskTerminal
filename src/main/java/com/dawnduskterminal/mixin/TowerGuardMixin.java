package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.experiment.upgrade.TowerGuard;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** NeoForge 从当前伤害容器读取护甲结算的输入值。 */
@Mixin(Player.class)
abstract class TowerGuardMixin extends LivingEntity {
    protected TowerGuardMixin(EntityType<? extends LivingEntity> type, Level level) {
        super(type, level);
    }

    @Inject(method = "actuallyHurt", at = @At("HEAD"))
    private void ddt$guardBeforeArmor(DamageSource source, float amount, CallbackInfo ci) {
        if (!damageContainers.empty()) {
            TowerGuard.reduce((Player) (Object) this, damageContainers.peek());
        }
    }
}
