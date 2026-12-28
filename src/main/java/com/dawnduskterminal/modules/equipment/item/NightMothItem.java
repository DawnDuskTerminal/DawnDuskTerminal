package com.dawnduskterminal.modules.equipment.item;

import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.equipment.entity.NightMothEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import twilightforest.init.TFItems;
import twilightforest.init.TFSounds;
import twilightforest.item.MoonwormQueenItem;
import twilightforest.util.TFItemStackUtils;

/** 夜蛾沿用月光蠕虫女王的放置与蓄力方式，蓄力时间越长，释放多只小飞蛾的概率越高。 */
public final class NightMothItem extends MoonwormQueenItem {
    private static final int MIN_CHARGE = FIRING_TIME + 1;
    private static final int FULL_CHARGE = 30;
    private static final int MAX_MOTHS = 4;
    private static final float MAX_EXTRA_CHANCE = 0.75F;

    public NightMothItem(Properties properties) {
        super(properties);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int timeLeft) {
        int charge = getUseDuration(stack, user) - timeLeft;
        if (!(level instanceof ServerLevel server)
                || charge < MIN_CHARGE
                || stack.getDamageValue() + 1 >= stack.getMaxDamage()) return;

        int count = mothCount(charge, user.getRandom());
        Vec3 right = Vec3.directionFromRotation(0, user.getYRot() + 90.0F);
        boolean launched = false;
        for (int i = 0; i < count; i++) {
            var moth = new NightMothEntity(Weapons.NIGHT_MOTH_ENTITY.get(), server);
            moth.launch(user);
            // 同批小飞蛾从略微错开的位置出发，靠近墙面时保留原发射位置。
            Vec3 offset = right.scale((i - (count - 1) * 0.5) * moth.getBbWidth());
            if (count > 1 && server.noCollision(moth, moth.getBoundingBox().move(offset))) {
                moth.setPos(moth.position().add(offset));
            }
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

    // 暮色森林的工作台修复配方仅识别月光蠕虫女王，夜蛾可在铁砧上使用火炬浆果修复。
    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack ingredient) {
        return ingredient.is(TFItems.TORCHBERRIES.get());
    }
}
