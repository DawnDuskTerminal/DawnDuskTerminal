package com.dawnduskterminal.modules.creature.ranger;

import com.dawnduskterminal.modules.food.content.SusCakes;
import com.dawnduskterminal.modules.trophy.content.RangerFigurine;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.jetbrains.annotations.Nullable;
import twilightforest.init.TFItems;

import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;

public final class RangerContract {
    private static final int[] PRICES = {32, 8, 8, 6, 6, 4, 2, 1};
    private static final int[] HEALTH = {30, 30, 32, 34, 36, 40, 45, 50};
    private static final int FINAL_HIRE = PRICES.length;

    private static final int DAY = 24000;
    // 解约后仍按玩家保留雇用与引荐记录，供下次报价和确定雇用等级时使用。
    private final Map<UUID, History> histories = new HashMap<>();
    // 每次报价都重建副本与原交易的对应关系，成交时按副本实例将使用次数写回原交易。
    private final Map<MerchantOffer, MerchantOffer> originals = new IdentityHashMap<>();

    @Nullable
    private UUID owner;

    private long expires;
    private boolean permanent;
    private boolean mischievous;
    private boolean gifted;
    // 同一雇主在合约有效期内续约时，已有的攻击次数仍计入解约判定。
    private int hits;

    @Nullable
    private MerchantOffer service;

    private static final class History {
        int hires;
        int referrals;
    }

    @Nullable
    UUID permanentOwner() {
        return permanent ? owner : null;
    }

    boolean permanent() {
        return permanent;
    }

    boolean hasHireHistory() {
        return histories.values().stream().anyMatch(history -> history.hires > 0);
    }

    int maxHealth() {
        History history = histories.get(owner);
        return history == null || history.hires == 0 ? 30 : HEALTH[history.hires - 1];
    }

    boolean active(long now) {
        return owner != null && (permanent || now < expires);
    }

    boolean owns(Player player) {
        return player.getUUID().equals(owner) && active(player.level().getGameTime());
    }

    @Nullable
    Player employer(ForestRangerEntity ranger) {
        return active(ranger.level().getGameTime()) ? ranger.level().getPlayerByUUID(owner) : null;
    }

    boolean mischievous() {
        return mischievous;
    }

    boolean breaksOnHit(Player player, float damage) {
        if (!owns(player) || permanent || damage <= 0) return false;
        if (++hits <= histories.get(owner).hires && damage < 10) return false;
        endHire();
        return true;
    }

    boolean expire(long now) {
        if (owner == null || active(now)) return false;
        endHire();
        return true;
    }

    private void endHire() {
        owner = null;
        expires = 0;
    }

    static void sort(MerchantOffers offers) {
        offers.sort(Comparator.comparingInt((MerchantOffer offer) -> sells(offer)
                        ? offer.getCostA().getCount()
                        : offer.getResult().getCount())
                .thenComparing(offer -> BuiltInRegistries.ITEM.getKey(
                        (sells(offer) ? offer.getResult() : offer.getCostA()).getItem())));
    }

    private static boolean sells(MerchantOffer offer) {
        return offer.getCostA().is(TFItems.STEELEAF_INGOT.get());
    }

    MerchantOffers quote(Player player, MerchantOffers base) {
        originals.clear();
        service = null;
        var offers = new MerchantOffers();
        var history = histories.getOrDefault(player.getUUID(), new History());
        int percent = Math.min(40, 5 * history.hires + 2 * history.referrals);
        for (var original : base) {
            MerchantOffer offer = original.copy();
            if (sells(offer)) {
                offer.addToSpecialPriceDiff(-offer.getBaseCostA().getCount() * percent / 100);
            } else {
                int count = original.getResult().getCount();
                offer.getResult().setCount(Math.min(64, count + count * percent / 100));
            }
            offers.add(offer);
            originals.put(offer, original);
        }
        if (!permanent && (!active(player.level().getGameTime()) || owns(player))) {
            boolean alliance = history.hires >= FINAL_HIRE;
            ItemCost cost = alliance
                    ? new ItemCost(Items.CAKE)
                    : new ItemCost(TFItems.STEELEAF_INGOT.get(), PRICES[history.hires]);
            var preview = new ItemStack(RangerFigurine.ITEM.get());
            String label = alliance ? "ally" : gifted ? "renew" : "hire";
            preview.set(DataComponents.CUSTOM_NAME, Component.translatable("trade.dawnduskterminal." + label));
            service = new MerchantOffer(cost, preview, 1, 0, 0);
            offers.add(service);
        }
        sort(offers);
        return offers;
    }

    void recordSale(MerchantOffer offer) {
        offer.increaseUses();
        var original = originals.get(offer);
        if (original != null) original.increaseUses();
    }

    boolean isService(MerchantOffer offer) {
        return service != null && offer == service;
    }

    boolean needsGift() {
        return !gifted;
    }

    public static boolean specialCake(ItemStack stack) {
        return stack.is(TFItems.EXPERIMENT_115.get())
                || SusCakes.SLICES.values().stream().anyMatch(item -> stack.is(item.get()));
    }

    void purchase(ForestRangerEntity ranger, Player player, boolean special) {
        long now = player.level().getGameTime();
        if (!owns(player)) {
            hits = 0;
            expires = now;
        }
        owner = player.getUUID();
        var history = histories.computeIfAbsent(owner, ignored -> new History());
        if (history.hires == FINAL_HIRE) {
            permanent = true;
            mischievous = special;
        } else {
            history.hires++;
            expires += DAY;
            for (var neighbor : ranger.level()
                    .getEntitiesOfClass(
                            ForestRangerEntity.class,
                            ranger.getBoundingBox().inflate(32),
                            other -> other != ranger
                                    && other.isAlive()
                                    && other.getAppearance() != ForestRangerEntity.Appearance.FOREST_RANGER_3
                                    && other.distanceToSqr(ranger) <= 32 * 32)) {
                var referral = neighbor.contract.histories.computeIfAbsent(owner, ignored -> new History());
                referral.referrals = Math.min(8, referral.referrals + 1);
            }
        }
        ranger.applyContract();
        gifted = true;
        service = null;
    }

    void save(CompoundTag tag) {
        if (histories.isEmpty()) return;
        var data = new CompoundTag();
        if (owner != null) data.putUUID("Owner", owner);
        data.putLong("Expires", expires);
        data.putBoolean("Permanent", permanent);
        data.putBoolean("Mischievous", mischievous);
        data.putBoolean("Gifted", gifted);
        data.putInt("Hits", hits);
        ListTag list = new ListTag();
        histories.forEach((id, history) -> {
            var entry = new CompoundTag();
            entry.putUUID("Player", id);
            entry.putInt("Hires", history.hires);
            entry.putInt("Referrals", history.referrals);
            list.add(entry);
        });
        data.put("History", list);
        tag.put("RangerContract", data);
    }

    void load(CompoundTag tag) {
        var data = tag.getCompound("RangerContract");
        owner = data.hasUUID("Owner") ? data.getUUID("Owner") : null;
        expires = data.getLong("Expires");
        permanent = data.getBoolean("Permanent");
        mischievous = data.getBoolean("Mischievous");
        gifted = data.getBoolean("Gifted");
        hits = data.getInt("Hits");
        histories.clear();
        for (Tag value : data.getList("History", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) value;
            var history = new History();
            history.hires = Math.clamp(entry.getInt("Hires"), 0, FINAL_HIRE);
            history.referrals = entry.getInt("Referrals");
            histories.put(entry.getUUID("Player"), history);
        }
        if (owner != null && !permanent && !histories.containsKey(owner)) {
            var history = new History();
            history.hires = 1;
            histories.put(owner, history);
        }
    }
}
