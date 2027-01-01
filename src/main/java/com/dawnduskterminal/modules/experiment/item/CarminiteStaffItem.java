package com.dawnduskterminal.modules.experiment.item;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.item.EnchantableWeaponItem;
import com.dawnduskterminal.modules.experiment.entity.CarminiteBallEntity;
import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** 砷铅铁钼反应权杖可直接发射砷铅铁球，仅在近战与挖掘时消耗耐久度。 */
public class CarminiteStaffItem extends Item {
    private static final double ATTACK_DAMAGE = 7.0D;
    private static final double ATTACK_SPEED = -3.5D;
    private static final int COOLDOWN_TICKS = 140;
    private static final int COOLDOWN_PER_QUICK_CHARGE = 25;
    /** 快速装填的原版上限，命令给超过 3 级时冷却会算成负数 */
    private static final int MAX_QUICK_CHARGE = 3;

    private static final float VELOCITY = 1.0F;
    private static final float VELOCITY_PER_POWER = 0.2F;
    private static final float INACCURACY = 1.0F;
    /** 附魔性，源 mod 是 2 */
    private static final int ENCHANTMENT_VALUE = 2;
    /** 近战与挖掘的耐久消耗，照抄源 mod */
    private static final int HURT_ENEMY_DAMAGE = 2;

    private static final int MINE_BLOCK_DAMAGE = 1;

    public CarminiteStaffItem(Properties properties) {
        super(properties);
    }

    /** 单手武器的属性表，1.21.1 通过 {@link Item.Properties#attributes} 挂到物品上 */
    public static ItemAttributeModifiers createAttributes() {
        return ItemAttributeModifiers.builder()
                .add(
                        Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(
                                DawnDuskTerminal.id("staff_attack_damage"),
                                ATTACK_DAMAGE,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(
                        Attributes.ATTACK_SPEED,
                        new AttributeModifier(
                                DawnDuskTerminal.id("staff_attack_speed"),
                                ATTACK_SPEED,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            int power = EnchantableWeaponItem.enchantmentLevel(stack, Enchantments.POWER);
            CarminiteBallEntity ball = new CarminiteBallEntity(level, player, stack);
            ball.shootFromRotation(
                    player,
                    player.getXRot(),
                    player.getYRot(),
                    0.0F,
                    VELOCITY + VELOCITY_PER_POWER * power,
                    INACCURACY);
            if (!level.addFreshEntity(ball)) {
                return InteractionResultHolder.fail(stack);
            }
            level.playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    SoundRegistry.CARMINITE_STAFF_SHOOT.get(),
                    SoundSource.PLAYERS,
                    1.0F,
                    1.0F);
            player.awardStat(Stats.ITEM_USED.get(this));
            int quickCharge = Math.min(
                    MAX_QUICK_CHARGE, EnchantableWeaponItem.enchantmentLevel(stack, Enchantments.QUICK_CHARGE));
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS - COOLDOWN_PER_QUICK_CHARGE * quickCharge);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return ENCHANTMENT_VALUE;
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        if (enchantment.is(Enchantments.INFINITY)) {
            return false;
        }
        return super.supportsEnchantment(stack, enchantment);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(HURT_ENEMY_DAMAGE, attacker, EquipmentSlot.MAINHAND);
        return true;
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        stack.hurtAndBreak(MINE_BLOCK_DAMAGE, miner, EquipmentSlot.MAINHAND);
        return true;
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack ingredient) {
        return ExperimentRepair.isIngredient(ingredient);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("item.dawnduskterminal.carminite_molybdenum_reactor_staff.desc")
                .withStyle(ChatFormatting.GRAY));
    }
}
