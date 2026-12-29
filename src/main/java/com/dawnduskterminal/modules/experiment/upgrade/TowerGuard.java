package com.dawnduskterminal.modules.experiment.upgrade;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.item.ExperimentArmorItem;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** 旧式持剑格挡只减免部分伤害，不触发盾牌的完全阻挡、反弹或破盾。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class TowerGuard {
    private TowerGuard() {}

    public static boolean enabled(ItemStack stack) {
        return UpgradeSlot.get(stack) == TowerRune.ANTIBUILDER && !(stack.getItem() instanceof ExperimentArmorItem);
    }

    @SubscribeEvent
    public static void start(PlayerInteractEvent.RightClickItem event) {
        var player = event.getEntity();
        if (!enabled(event.getItemStack())
                || player.isSpectator()
                || player.getCooldowns().isOnCooldown(event.getItemStack().getItem())) return;
        player.startUsingItem(event.getHand());
        event.setCancellationResult(InteractionResult.CONSUME);
        event.setCanceled(true);
    }

    /** 沿用 Java 版 1.8 的持剑格挡，在受击冷却差额结算后、护甲减伤前生效。 */
    public static void reduce(Player player, DamageContainer damage) {
        float amount = damage.getNewDamage();
        if (amount > 0.0F
                && player.isUsingItem()
                && player.getUseItem() == player.getItemInHand(player.getUsedItemHand())
                && enabled(player.getUseItem())
                && !damage.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) {
            damage.setNewDamage((amount + 1.0F) * 0.5F);
        }
    }
}
