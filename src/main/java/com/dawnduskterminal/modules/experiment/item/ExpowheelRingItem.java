package com.dawnduskterminal.modules.experiment.item;

import com.dawnduskterminal.common.WeaponDamage;
import com.dawnduskterminal.modules.equipment.item.EnchantableWeaponItem;
import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;
import com.dawnduskterminal.modules.experiment.entity.ExpowheelRingEntity;
import com.dawnduskterminal.modules.experiment.upgrade.SilenceEffect;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class ExpowheelRingItem extends EnchantableWeaponItem {
    public ExpowheelRingItem() {
        super(new Properties().stacksTo(1), 15);
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Nullable
    public static InteractionHand attackHand(Player player) {
        if (player.getMainHandItem().is(ExpowheelFleshbook.RING.get())) return InteractionHand.MAIN_HAND;
        if (player.getMainHandItem().isEmpty() && player.getOffhandItem().is(ExpowheelFleshbook.RING.get())) {
            return InteractionHand.OFF_HAND;
        }
        return null;
    }

    public static void attack(Player player, boolean held) {
        if (!(player.level() instanceof ServerLevel level)
                || !player.isAlive()
                || player.isSpectator()
                || player.isUsingItem()
                || player.getCooldowns().isOnCooldown(ExpowheelFleshbook.RING.get())) return;
        var hand = attackHand(player);
        if (hand == null) return;
        var ring = ExpowheelRingEntity.active(player);
        if (ring == null) {
            if (SilenceEffect.blocksLaunch(player)) return;
            ring = ExpowheelRingEntity.launch(player, hand);
            if (!level.addFreshEntity(ring)) return;
            player.awardStat(Stats.ITEM_USED.get(ExpowheelFleshbook.RING.get()));
            level.playSound(null, player, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.8F);
        }
        if (held && hand == ring.hand()) ring.setHeld(true);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WeaponDamage.line(4.0D + WeaponDamage.targetDamageBonus(stack)));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        if (!level.isClientSide()) {
            var ring = ExpowheelRingEntity.active(player);
            if (ring != null) ring.discard();
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BLOCK;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return ItemAbilities.DEFAULT_SHIELD_ACTIONS.contains(ability) || super.canPerformAction(stack, ability);
    }
}
