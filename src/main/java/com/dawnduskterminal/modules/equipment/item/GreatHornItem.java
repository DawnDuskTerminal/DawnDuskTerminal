package com.dawnduskterminal.modules.equipment.item;

import com.dawnduskterminal.modules.equipment.network.GreatHornSmashPayload;
import com.dawnduskterminal.registry.ModDamageTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;
import twilightforest.item.CrumbleHornItem;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 大号角沿用暮色森林的方块粉碎逻辑，每次粉碎时对同一区域内的生物造成伤害。 */
public final class GreatHornItem extends CrumbleHornItem {
    private static final int RADIUS = 2;

    public GreatHornItem(Properties properties) {
        super(properties);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        super.onUseTick(level, user, stack, remaining);
        if (!(level instanceof ServerLevel server) || remaining <= 10 || remaining % 5 != 0) {
            return;
        }

        // 原型的 doCrumble 为私有方法。WorldUtil.getAllInBB 包含最大端点，实际遍历中心两侧各两格。
        BlockPos center = BlockPos.containing(
                user.getEyePosition().add(user.getLookAngle().scale(3.0D)));
        AABB area = new AABB(center).inflate(RADIUS);
        DamageSource source = level.damageSources().source(ModDamageTypes.GREAT_HORN, user);
        Set<BlockPos> impacts = new HashSet<>();
        for (LivingEntity target : level.getEntitiesOfClass(
                LivingEntity.class, area, entity -> entity != user && entity.isAlive() && !entity.isSpectator())) {
            BlockPos ground = target.getOnPos();
            if (target.hurt(source, 3.0F) && impacts.add(ground)) {
                level.playSound(null, ground.above(), SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        }
        if (!impacts.isEmpty()) {
            PacketDistributor.sendToPlayersNear(
                    server,
                    null,
                    center.getX(),
                    center.getY(),
                    center.getZ(),
                    40.0D,
                    new GreatHornSmashPayload(List.copyOf(impacts)));
        }
    }
}
