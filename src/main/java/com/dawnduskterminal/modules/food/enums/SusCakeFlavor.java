package com.dawnduskterminal.modules.food.enums;

import com.dawnduskterminal.modules.food.common.FoodValue;

/**
 * 可疑蛋糕的七种口味：注册 ID 中间那一段与一片的数值都写在这里，方块与物品两边照它生成
 */
public enum SusCakeFlavor {
    BLOOD_ORANGE("blood_orange", FoodValues.EIGHT),
    CHEESE("cheese", FoodValues.DEFAULT),
    CHERRY_CHEESE("cherry_cheese", FoodValues.DEFAULT),
    LAMINGTON("lamington", FoodValues.DEFAULT),
    PAVLOVA("pavlova", FoodValues.DEFAULT),
    PINE_APPLE("pineapple", FoodValues.DEFAULT),
    RED_VELVET("red_velvet", FoodValues.EIGHT);

    /**
     * 两档每片的数值。枚举常量先于本类的静态字段初始化，故放在嵌套类里供常量引用
     */
    public static final class FoodValues {
        /**
         * 默认的一片：6 点饥饿、4 点饱和度
         */
        public static final FoodValue DEFAULT = new FoodValue(6, 4.0F);

        /**
         * 8 点饥饿、8 点饱和度那一档：血橙（配方指定的值）与红丝绒（暂无配方，数值单给）
         */
        public static final FoodValue EIGHT = new FoodValue(8, 8.0F);
    }

    /**
     * 口味名，组成注册 ID，见 {@link #cakeId()}
     */
    private final String flavorId;

    private final FoodValue foodValue;

    SusCakeFlavor(String flavorId, FoodValue foodValue) {
        this.flavorId = flavorId;
        this.foodValue = foodValue;
    }

    /**
     * 方块与物品共用的注册 ID：{@code sus_cake_<口味>}
     */
    public String cakeId() {
        return "sus_cake_" + flavorId;
    }

    public FoodValue foodValue() {
        return foodValue;
    }
}
