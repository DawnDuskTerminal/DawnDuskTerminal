package com.dawnduskterminal.modules.food.common;

/**
 * 一份食物的饥饿点数 {@link #nutrition} 与饱和度点数 {@link #saturation}
 */
public record FoodValue(int nutrition, float saturation) {
    public FoodValue {
        if (nutrition <= 0 || saturation <= 0.0F) {
            throw new IllegalArgumentException(
                    "a foodValue must feed something, got " + nutrition + " and " + saturation);
        }
    }

    /**
     * 原版 {@code FoodData#eat} 收的饱和度系数：点数 = 系数 × 饥饿 × 2，反算即成
     */
    public float saturationModifier() {
        return saturation / (nutrition * 2.0F);
    }
}
