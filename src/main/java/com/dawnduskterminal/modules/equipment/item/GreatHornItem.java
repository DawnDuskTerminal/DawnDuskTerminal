package com.dawnduskterminal.modules.equipment.item;

import com.dawnduskterminal.common.WeaponDamage;
import com.dawnduskterminal.mixin.CrumbleHornItemAccess;
import com.dawnduskterminal.modules.equipment.network.GreatHornSmashPayload;
import com.dawnduskterminal.modules.experiment.upgrade.SilenceEffect;
import com.dawnduskterminal.registry.DamageTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;
import twilightforest.init.TFItems;
import twilightforest.item.CrumbleHornItem;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 大号角沿用暮色森林的方块粉碎逻辑，每次粉碎时对同一区域内的生物造成伤害。 */
public final class GreatHornItem extends CrumbleHornItem {
    public static final int CHARGE_TICKS = 10;
    public static final float DAMAGE = 3.0F;
    private static final int PULSE_INTERVAL = 5;
    private static final int RADIUS = 2;

    public GreatHornItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack ingredient) {
        return ingredient.is(TFItems.KNIGHTMETAL_INGOT.get());
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WeaponDamage.line(DAMAGE));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel server) || remaining <= 10) return;

        int elapsed = getUseDuration(stack, user) - remaining;
        if (elapsed < CHARGE_TICKS || (elapsed - CHARGE_TICKS) % PULSE_INTERVAL != 0) {
            return;
        }

        // 原型的 use 与 onUseTick 均播放谜题羊叫声，因此只调用粉碎方法。
        ((CrumbleHornItemAccess) (Object) this).ddt$doCrumble(server, user, stack);
        if (SilenceEffect.blocksLaunch(user)) return;

        // WorldUtil.getAllInBB 包含最大端点，实际遍历中心两侧各两格。
        BlockPos center = BlockPos.containing(
                user.getEyePosition().add(user.getLookAngle().scale(3.0D)));
        AABB area = new AABB(center).inflate(RADIUS);
        // 声波保留吹奏者和来向，允许正面盾牌格挡。非接触伤害不触发近战格挡的额外击退。
        DamageSource source = new DamageSource(
                level.registryAccess().holderOrThrow(DamageTypeRegistry.GREAT_HORN), null, user, user.position());
        Set<BlockPos> impacts = new HashSet<>();
        for (LivingEntity target : level.getEntitiesOfClass(
                LivingEntity.class, area, entity -> entity != user && entity.isAlive() && !entity.isSpectator())) {
            BlockPos ground = target.getOnPos();
            if (target.hurt(source, DAMAGE) && impacts.add(ground)) {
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
