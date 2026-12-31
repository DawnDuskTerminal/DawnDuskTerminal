package com.dawnduskterminal.modules.food.content;

import static com.dawnduskterminal.modules.food.registry.FoodRegistry.BLOCKS;
import static com.dawnduskterminal.modules.food.registry.FoodRegistry.ITEMS;

import com.dawnduskterminal.modules.food.block.SusCakeBlock;
import com.dawnduskterminal.modules.food.common.FoodValue;
import com.dawnduskterminal.modules.food.enums.SusCakeFlavor;
import com.dawnduskterminal.modules.food.item.SusCakeItem;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * 食品模块的七种可疑蛋糕（{@code sus_cake_<口味>}）：
 * <p>
 * 暮色森林试验物品 115 {@link twilightforest.init.TFItems#EXPERIMENT_115}/{@link twilightforest.init.TFBlocks#EXPERIMENT_115} 的衍生物，能吃能摆
 */
public final class SusCakes {
    /**
     * 七种可疑蛋糕的方块，键是口味，顺序同枚举声明
     */
    public static final Map<SusCakeFlavor, DeferredBlock<SusCakeBlock>> CAKES = registerBlocks();

    /**
     * 七种可疑蛋糕的物品，键与 {@link #CAKES} 一一对应
     */
    public static final Map<SusCakeFlavor, DeferredItem<SusCakeItem>> SLICES = registerItems();

    /**
     * 触发本类静态初始化：注册字段只有在这一刻才会进入注册表
     */
    public static void touch() {}

    private static Map<SusCakeFlavor, DeferredBlock<SusCakeBlock>> registerBlocks() {
        Map<SusCakeFlavor, DeferredBlock<SusCakeBlock>> map = new EnumMap<>(SusCakeFlavor.class);
        for (SusCakeFlavor flavor : SusCakeFlavor.values()) {
            map.put(
                    flavor,
                    BLOCKS.registerBlock(
                            flavor.cakeId(),
                            properties -> new SusCakeBlock(properties, flavor.foodValue()),
                            cakeProperties()));
        }
        return Collections.unmodifiableMap(map);
    }

    /**
     * 方块属性照搬 115 {@link twilightforest.init.TFBlocks#EXPERIMENT_115}，外加 {@code randomTicks()}：这一版不需要先撒红石粉，吃到一半靠随机刻自己补片。
     */
    private static BlockBehaviour.Properties cakeProperties() {
        return BlockBehaviour.Properties.of()
                .noLootTable()
                .pushReaction(PushReaction.DESTROY)
                .sound(SoundType.WOOL)
                .strength(0.5F)
                .randomTicks();
    }

    private static Map<SusCakeFlavor, DeferredItem<SusCakeItem>> registerItems() {
        Map<SusCakeFlavor, DeferredItem<SusCakeItem>> map = new EnumMap<>(SusCakeFlavor.class);
        for (SusCakeFlavor flavor : SusCakeFlavor.values()) {
            DeferredBlock<SusCakeBlock> block = CAKES.get(flavor);
            map.put(flavor, ITEMS.register(flavor.cakeId(), () -> slice(block.get())));
        }
        return Collections.unmodifiableMap(map);
    }

    /**
     * 一个物品就是一片，一片的食物数值由方块那边的 {@link SusCakeBlock#foodValue()} 给
     */
    private static SusCakeItem slice(SusCakeBlock cake) {
        FoodValue foodValue = cake.foodValue();
        return new SusCakeItem(
                cake,
                new Item.Properties()
                        .food(new FoodProperties.Builder()
                                .nutrition(foodValue.nutrition())
                                .saturationModifier(foodValue.saturationModifier())
                                .build()));
    }

    private SusCakes() {}
}
