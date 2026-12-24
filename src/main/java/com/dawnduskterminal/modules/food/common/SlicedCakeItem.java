package com.dawnduskterminal.modules.food.common;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

/**
 * 分片蛋糕方块的共用物品行为：既能吃又能摆
 *
 * <p>{@link #useOn} 逐行照暮色森林的试验物品 115：点在自己那一块上不动手（把交互让给方块，方块自己补片或取片），
 * 不是潜行就摆，摆不下才转成吃
 */
public class SlicedCakeItem extends BlockItem {
    public SlicedCakeItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().getBlockState(context.getClickedPos()).is(this.getBlock())) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (player != null && !player.isShiftKeyDown()) {
            InteractionResult result = this.place(new BlockPlaceContext(context));
            return !result.consumesAction() && context.getItemInHand().get(DataComponents.FOOD) != null
                    ? this.use(context.getLevel(), player, context.getHand()).getResult()
                    : result;
        }
        return InteractionResult.PASS;
    }
}
