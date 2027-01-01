package com.dawnduskterminal.modules.equipment.item;

import com.dawnduskterminal.common.WeaponDamage;
import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.equipment.entity.FeatherFanProjectile;
import com.dawnduskterminal.modules.experiment.upgrade.SilenceEffect;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import twilightforest.dispenser.FeatherFanDispenseBehavior;
import twilightforest.init.TFDataAttachments;
import twilightforest.init.TFItems;
import twilightforest.item.PeacockFanItem;

import java.util.List;

/** 死人羽扇保留孔雀羽扇的全部扇风效果，并在每次使用时发射一批射弹。 */
public final class DeadMansFeatherFanItem extends PeacockFanItem {
    private static final int MIN_VOLLEY_SIZE = 4;
    private static final int MAX_VOLLEY_SIZE = 16;
    private static final float HORIZONTAL_ARC = 60.0F;
    private static final float VERTICAL_HALF_ANGLE = 12.0F;
    private static final float SPEED = 1.3F;

    public DeadMansFeatherFanItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack ingredient) {
        return ingredient.is(TFItems.EXANIMATE_ESSENCE.get());
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WeaponDamage.line(8.0D));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        // 按一次完整扇动的时长计算冷却，提前松手或换手均不能缩短间隔。
        player.getCooldowns().addCooldown(this, getUseDuration(stack, player));
        if (!(level instanceof ServerLevel server) || SilenceEffect.blocksLaunch(player)) {
            return super.use(level, player, hand);
        }

        // 原型会在腾空时设置标记。只在本次扇动触发腾空时改变射向，空中再次扇动仍沿视线发射。
        boolean alreadyBoosted = player.getData(TFDataAttachments.FEATHER_FAN);
        int count = Mth.randomBetweenInclusive(player.getRandom(), MIN_VOLLEY_SIZE, MAX_VOLLEY_SIZE);
        InteractionResultHolder<ItemStack> result = super.use(level, player, hand);
        fireVolley(server, player, !alreadyBoosted && player.getData(TFDataAttachments.FEATHER_FAN), count);
        return result;
    }

    private static void fireVolley(ServerLevel level, Player player, boolean lifting, int count) {
        Vec3 origin = lifting ? player.position() : player.getEyePosition().add(0, -0.1, 0);
        Vec3 forward = lifting ? new Vec3(0, -1, 0) : player.getLookAngle();
        Vec3 right = Vec3.directionFromRotation(0, player.getYRot() + 90.0F);
        Vec3 up = right.cross(forward);
        // 两端的射弹距扇面边缘最多五度，数量较少时仍可覆盖两侧。
        float step = HORIZONTAL_ARC / (count - 1);
        float jitter = Math.min(5.0F, step / 2);
        for (int i = 0; i < count; i++) {
            float yaw = i * step
                    - HORIZONTAL_ARC / 2
                    + Mth.randomBetween(level.random, i == 0 ? 0 : -jitter, i == count - 1 ? 0 : jitter);
            float pitch = Mth.randomBetween(level.random, -VERTICAL_HALF_ANGLE, VERTICAL_HALF_ANGLE);
            Vec3 direction = forward.add(right.scale(Math.tan(yaw * Mth.DEG_TO_RAD)))
                    .add(up.scale(Math.tan(pitch * Mth.DEG_TO_RAD)));
            FeatherFanProjectile shot = new FeatherFanProjectile(Weapons.FEATHER_FAN_PROJECTILE.get(), level);
            shot.setOwner(player);
            shot.setPos(origin);
            shot.shoot(direction.x, direction.y, direction.z, SPEED, 0.0F);
            level.addFreshEntity(shot);
        }
    }

    public static final class DispenserBehavior extends FeatherFanDispenseBehavior {
        @Override
        protected void playAnimation(BlockSource source, Direction direction) {
            // 发射器保留原有气流和声音，省略孔雀羽扇的云团。
        }
    }
}
