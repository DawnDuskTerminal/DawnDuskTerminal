package com.dawnduskterminal.modules.creature.ranger;

import com.dawnduskterminal.advancement.ChronoAdvancements;
import com.dawnduskterminal.modules.trophy.content.RangerFigurine;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;

/** 服务条目由服务端直接结算，展示用的雕像始终留在结果槽中。 */
final class RangerMenu extends MerchantMenu {
    private final ForestRangerEntity ranger;

    RangerMenu(int id, Inventory inventory, ForestRangerEntity ranger) {
        super(id, inventory, ranger);
        this.ranger = ranger;
    }

    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player) && ranger.canTradeWith(player);
    }

    private boolean isPreview(int slot) {
        return slot == 2 && getSlot(2).getItem().is(RangerFigurine.ITEM.get());
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (!isPreview(slot)) {
            super.clicked(slot, button, type, player);
            return;
        }
        if (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE) {
            purchase(player);
        }
        if (player.containerMenu == this) broadcastFullState();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        if (!isPreview(slot)) return super.quickMoveStack(player, slot);
        purchase(player);
        return ItemStack.EMPTY;
    }

    private void purchase(Player player) {
        var trade = (MerchantContainer) getSlot(2).container;
        var offer = trade.getActiveOffer();
        var contract = ranger.contract;
        if (!stillValid(player) || !contract.isService(offer) || offer.isOutOfStock()) return;
        int paymentSlot = trade.getItem(0).isEmpty() ? 1 : 0;
        var payment = trade.getItem(paymentSlot);
        boolean special = RangerContract.specialCake(payment);
        boolean gift = contract.needsGift();
        var statue = new ItemStack(RangerFigurine.ITEM.get());
        if (gift
                && player.getInventory().getFreeSlot() < 0
                && player.getInventory().getSlotWithRemainingSpace(statue) < 0) return;
        if (!offer.take(payment, trade.getItem(1 - paymentSlot))) return;
        contract.purchase(ranger, player, special);
        if (player instanceof ServerPlayer buyer) {
            ChronoAdvancements.award(buyer, "trade");
            ChronoAdvancements.award(buyer, contract.permanent() ? "ally" : "hire");
        }
        if (gift) player.getInventory().add(statue);
        // 续聘将改变条目顺序，余款不得自动匹配原位置上的新商品。
        trade.setItem(paymentSlot, ItemStack.EMPTY);
        if (!payment.isEmpty()) player.getInventory().placeItemBackInInventory(payment);
        if (contract.permanent()) player.closeContainer();
        else ranger.refreshQuote();
    }
}
