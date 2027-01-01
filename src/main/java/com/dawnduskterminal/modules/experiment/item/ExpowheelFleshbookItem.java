package com.dawnduskterminal.modules.experiment.item;

import com.dawnduskterminal.common.WeaponDamage;
import com.dawnduskterminal.modules.equipment.item.EnchantableWeaponItem;
import com.dawnduskterminal.modules.experiment.entity.ExpowheelEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 博览轮舞：试验物品 057 的加强版，右键打出一片会自己找目标的飞轮
 *
 * <p>锋利提高飞轮伤害，力量提高飞轮速度和转向速度，快速装填缩短发射间隔。
 *
 * <p>右键发射一片 {@link ExpowheelEntity}，一次扣 1 点耐久、冷却 {@value #COOLDOWN_TICKS} tick（1.5 秒）。
 * 与 057 一样不 {@code startUsingItem}：按一下就走完，不需要按住。
 *
 * <p>耐久 {@value #DURABILITY} 点沿用 057：需求没有改这一条，发射一次的代价也和 057 一样是 1 点。
 */
public class ExpowheelFleshbookItem extends EnchantableWeaponItem {
    public static final int DURABILITY = 512;

    /** 两次发射之间隔 1.5 秒 */
    public static final int COOLDOWN_TICKS = 30;

    /** 每发扣多少耐久 */
    private static final int DURABILITY_COST = 1;

    public ExpowheelFleshbookItem(Properties properties) {
        super(properties, 15, Enchantments.SHARPNESS, Enchantments.POWER, Enchantments.QUICK_CHARGE);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        int sharpness = Math.min(5, WeaponDamage.enchantmentLevel(stack, Enchantments.SHARPNESS));
        tooltip.add(WeaponDamage.line(ExpowheelEntity.CONTACT_DAMAGE + sharpness));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.pass(stack);
        }

        if (level instanceof ServerLevel server) {
            ExpowheelEntity.launch(server, player, stack);
            player.getCooldowns().addCooldown(this, cooldown(stack, COOLDOWN_TICKS));
            stack.hurtAndBreak(DURABILITY_COST, player, LivingEntity.getSlotForHand(hand));
            player.awardStat(Stats.ITEM_USED.get(this));
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
