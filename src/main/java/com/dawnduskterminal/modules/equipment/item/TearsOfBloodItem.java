package com.dawnduskterminal.modules.equipment.item;

import com.dawnduskterminal.common.WeaponDamage;
import com.dawnduskterminal.modules.creature.ghast.GhastEliteTear;
import com.dawnduskterminal.modules.material.content.LeatherBlocks;
import com.dawnduskterminal.registry.AttachmentRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class TearsOfBloodItem extends EnchantableWeaponItem {
    private static final int INTERVAL = 20;

    public TearsOfBloodItem(Properties properties) {
        super(
                properties,
                18,
                Enchantments.POWER,
                Enchantments.QUICK_CHARGE,
                Enchantments.MULTISHOT,
                Enchantments.PIERCING);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isUsingItem() || stack.getDamageValue() >= stack.getMaxDamage()) {
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        if (level instanceof ServerLevel server && player.isUsingItem() && player.getUsedItemHand() == hand) {
            prepay(server, stack, player);
        }
        return InteractionResultHolder.consume(stack);
    }

    private static void prepay(ServerLevel level, ItemStack stack, Player player) {
        if (stack.isDamageableItem() && !player.hasInfiniteMaterials()) {
            stack.setDamageValue(stack.getDamageValue() + EnchantmentHelper.processDurabilityChange(level, stack, 1));
        }
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel server) || !(user instanceof Player player)) {
            return;
        }
        int elapsed = getUseDuration(stack, user) - remaining;
        int windowTick = elapsed % INTERVAL;
        int multishot = Math.min(1, enchantmentLevel(stack, Enchantments.MULTISHOT));
        int shots = 10 + 5 * (quickCharge(stack) + multishot) / 2;
        if (windowTick == 0) {
            if (elapsed > 0) {
                if (stack.getDamageValue() >= stack.getMaxDamage()) {
                    user.stopUsingItem();
                    return;
                }
                prepay(server, stack, player);
            }
            player.setData(AttachmentRegistry.TEARS_OF_BLOOD_CENTER_SHOT, server.random.nextInt(shots));
        }
        int shot = windowTick * shots / INTERVAL;
        if (windowTick == 0 || shot != (windowTick - 1) * shots / INTERVAL) {
            boolean center = shot == player.getData(AttachmentRegistry.TEARS_OF_BLOOD_CENTER_SHOT);
            int power = Math.min(5, enchantmentLevel(stack, Enchantments.POWER));
            int piercing = Math.min(4, enchantmentLevel(stack, Enchantments.PIERCING));
            GhastEliteTear.spawnRain(server, player, aim(server, player), center, power, piercing);
        }
        if (windowTick == INTERVAL - 1 && stack.getDamageValue() >= stack.getMaxDamage()) {
            user.stopUsingItem();
        }
    }

    @Override
    public void onStopUsing(ItemStack stack, LivingEntity user, int remaining) {
        if (!user.level().isClientSide && stack.getDamageValue() >= stack.getMaxDamage()) {
            user.onEquippedItemBroken(this, LivingEntity.getSlotForHand(user.getUsedItemHand()));
            stack.shrink(1);
        }
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack ingredient) {
        return ingredient.is(LeatherBlocks.CARMINITED_LEATHER_ITEM.get());
    }

    /** 单次直击伤害，力量附魔每级加 1 点，最高按 5 级计。 */
    public static double directDamage(ItemStack stack) {
        return GhastEliteTear.DAMAGE + Math.min(5, WeaponDamage.enchantmentLevel(stack, Enchantments.POWER));
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WeaponDamage.line(directDamage(stack)));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        // 退出游戏会丢失正在使用的状态，已付清最后一段耐久的物品应在恢复时清除。
        if (!level.isClientSide
                && stack.getDamageValue() >= stack.getMaxDamage()
                && (!(entity instanceof LivingEntity living) || living.getUseItem() != stack)) {
            stack.shrink(1);
        }
    }

    public static Vec3 aim(ServerLevel level, Player player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(100));
        Vec3 stop = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
                .getLocation();
        Vec3 nearest = stop;
        for (LivingEntity target : level.getEntitiesOfClass(
                LivingEntity.class,
                new AABB(eye, stop).inflate(0.01),
                entity -> entity != player && entity.isAlive() && entity.isPickable() && !entity.isSpectator())) {
            AABB box = target.getBoundingBox();
            if (box.contains(eye)) {
                return eye;
            }
            nearest = box.clip(eye, nearest).orElse(nearest);
        }
        return nearest;
    }
}
