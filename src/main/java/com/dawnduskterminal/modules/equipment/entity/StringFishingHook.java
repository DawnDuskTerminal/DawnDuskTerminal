package com.dawnduskterminal.modules.equipment.entity;

import com.dawnduskterminal.modules.equipment.content.StringFishingRod;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** 鱼钩记录抛竿时使用的手，避免双持时将普通钓鱼竿误认为弦制钓鱼竿。 */
public interface StringFishingHook {
    void ddt$bindString(InteractionHand hand);

    @Nullable
    InteractionHand ddt$stringHand();

    /** 玩家交换双手后，钓线随弦制钓鱼竿移动。 */
    @Nullable
    static InteractionHand activeHand(@Nullable FishingHook hook) {
        if (hook == null) return null;
        InteractionHand hand = ((StringFishingHook) hook).ddt$stringHand();
        if (hand == null) return null;
        Player player = hook.getPlayerOwner();
        if (player == null) return null;
        if (player.getItemInHand(hand).is(StringFishingRod.ITEM)) return hand;
        InteractionHand other =
                hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        return player.getItemInHand(other).is(StringFishingRod.ITEM) ? other : null;
    }

    static boolean isCast(Player player, ItemStack stack) {
        InteractionHand hand = activeHand(player.fishing);
        return hand != null && player.getItemInHand(hand) == stack;
    }
}
