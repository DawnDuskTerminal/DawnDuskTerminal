package com.dawnduskterminal.modules.equipment.item;

import com.dawnduskterminal.common.WeaponDamage;
import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.equipment.entity.NightMothEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import twilightforest.init.TFSounds;
import twilightforest.item.MoonwormQueenItem;
import twilightforest.util.TFItemStackUtils;

import java.util.List;

/** 夜蛾沿用月光蠕虫女王的蓄力方式，蓄力时间越长，释放多只小飞蛾的概率越高。 */
public final class NightMothItem extends MoonwormQueenItem {
    private static final int MIN_CHARGE = FIRING_TIME + 1;
    private static final int FULL_CHARGE = 30;
    private static final int MAX_MOTHS = 4;
    private static final float MAX_EXTRA_CHANCE = 0.75F;

    public NightMothItem(Properties properties) {
        super(properties);
    }

    /** 点击方块时继续执行普通蓄力流程，避免直接放置月光蠕虫。 */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        return InteractionResult.PASS;
    }

    /** 物品模型依次显示普通、开始蓄力、可发射和满蓄四种姿态。 */
    public static int chargeStage(ItemStack stack, @Nullable LivingEntity user) {
        if (user == null || !user.isUsingItem() || user.getUseItem() != stack || !hasDurability(stack)) return 0;
        int ticks = user.getTicksUsingItem();
        if (ticks >= FULL_CHARGE) return 3;
        return ticks >= MIN_CHARGE ? 2 : 1;
    }

    public static boolean isFullyCharged(ItemStack stack, @Nullable LivingEntity user) {
        return chargeStage(stack, user) == 3;
    }

    private static boolean hasDurability(ItemStack stack) {
        return stack.getDamageValue() + 1 < stack.getMaxDamage();
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int timeLeft) {
        int charge = getUseDuration(stack, user) - timeLeft;
        if (!(level instanceof ServerLevel server) || charge < MIN_CHARGE || !hasDurability(stack)) return;

        int count = mothCount(charge, user.getRandom());
        boolean launched = false;
        for (int i = 0; i < count; i++) {
            var moth = new NightMothEntity(Weapons.NIGHT_MOTH_ENTITY.get(), server);
            // 同批小飞蛾均从持物手前方起飞，横向间隔仅为一像素。
            moth.launch(user, (i - (count - 1) * 0.5) / 16.0);
            if (server.addFreshEntity(moth)) launched = true;
        }
        if (!launched) return;

        if (user instanceof Player player && !player.getAbilities().instabuild) {
            TFItemStackUtils.hurtButDontBreak(stack, 2, server, player);
        }
        server.playSound(
                null,
                user.getX(),
                user.getY(),
                user.getZ(),
                TFSounds.MOONWORM_SQUISH.get(),
                user instanceof Player ? SoundSource.PLAYERS : SoundSource.NEUTRAL,
                1.0F,
                1.0F);
    }

    private static int mothCount(int charge, RandomSource random) {
        float progress = (Math.min(charge, FULL_CHARGE) - MIN_CHARGE) / (float) (FULL_CHARGE - MIN_CHARGE);
        int count = 1;
        for (int i = 1; i < MAX_MOTHS; i++) {
            if (random.nextFloat() < progress * MAX_EXTRA_CHANCE) count++;
        }
        return count;
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WeaponDamage.line(2.0D));
    }
}
