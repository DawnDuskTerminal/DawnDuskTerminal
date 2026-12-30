package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.machine.world.CampCarminiteFireAura;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FoodData.class)
abstract class CampfireDietMixin implements CampCarminiteFireAura.Diet {
    @Unique
    private static final String DDT_CAMPFIRE_NUTRITION = "dawnduskterminal:campfire_nutrition";

    @Shadow
    private int foodLevel;

    @Shadow
    private float saturationLevel;

    @Unique
    private float ddt$campfireNutrition;

    @Override
    public float ddt$campfireNutrition() {
        return ddt$campfireNutrition;
    }

    @Override
    public void ddt$setCampfireNutrition(float value) {
        ddt$campfireNutrition = value;
    }

    /** 手持食物、蛋糕方块及再生符文均由此处结算进食。 */
    @Inject(method = "add", at = @At("HEAD"))
    private void ddt$stopDietOnMeal(CallbackInfo ci) {
        ddt$campfireNutrition = 0;
    }

    @Inject(method = "setFoodLevel", at = @At("HEAD"))
    private void ddt$stopDietOnHungerGain(int value, CallbackInfo ci) {
        if (value > foodLevel) ddt$campfireNutrition = 0;
    }

    @Inject(method = "setSaturation", at = @At("HEAD"))
    private void ddt$stopDietOnSaturationGain(float value, CallbackInfo ci) {
        if (value > saturationLevel) ddt$campfireNutrition = 0;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void ddt$saveDiet(CompoundTag tag, CallbackInfo ci) {
        if (ddt$campfireNutrition > 0) tag.putFloat(DDT_CAMPFIRE_NUTRITION, ddt$campfireNutrition);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void ddt$loadDiet(CompoundTag tag, CallbackInfo ci) {
        ddt$campfireNutrition = tag.getFloat(DDT_CAMPFIRE_NUTRITION);
    }
}
