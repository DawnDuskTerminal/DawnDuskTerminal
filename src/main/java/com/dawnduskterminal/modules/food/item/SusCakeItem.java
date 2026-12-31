package com.dawnduskterminal.modules.food.item;

import com.dawnduskterminal.modules.food.common.SlicedCakeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * 可疑蛋糕（{@code sus_cake_<口味>}）：既能吃又能摆的方块物品
 */
public class SusCakeItem extends SlicedCakeItem {
    public SusCakeItem(Block block, Item.Properties properties) {
        super(block, properties);
    }
}
