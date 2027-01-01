package com.dawnduskterminal.modules.equipment.item;

import com.dawnduskterminal.modules.equipment.entity.StringFishingHook;
import com.dawnduskterminal.modules.material.content.Materials;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class StringFishingRodItem extends FishingRodItem {
    public StringFishingRodItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack ingredient) {
        return ingredient.is(Materials.STRING.get());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        boolean casting = player.fishing == null;
        InteractionResultHolder<ItemStack> result = super.use(level, player, hand);
        // 只绑定本次抛出的鱼钩，避免换竿时将已有的普通鱼钩转为专用鱼钩。
        if (casting && player.fishing != null) {
            ((StringFishingHook) player.fishing).ddt$bindString(hand);
        }
        return result;
    }
}
