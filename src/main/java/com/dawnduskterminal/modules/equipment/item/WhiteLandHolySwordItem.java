package com.dawnduskterminal.modules.equipment.item;

import com.dawnduskterminal.modules.equipment.network.WhiteLandHolySwordPayload;
import com.dawnduskterminal.registry.DamageTypeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

import javax.annotation.Nullable;
import java.util.List;

public final class WhiteLandHolySwordItem extends MeleeWeaponItem {
    public static final float TICKS_PER_BLADE = 1.25F;
    public static final float BLADE_LIFETIME = 2.5F;
    private static final double ORIGIN_RADIUS = 0.6;
    private static final double HIT_RADIUS = 0.6;
    private static final float DAMAGE = 7.0F;
    private static final double GOLDEN_ANGLE = Math.PI * (3 - Math.sqrt(5));

    public WhiteLandHolySwordItem(Properties properties) {
        super(
                properties
                        .component(DataComponents.TOOL, SwordItem.createToolProperties())
                        .attributes(SwordItem.createAttributes(Tiers.DIAMOND, 3, -2.4F)),
                10);
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return !player.isCreative();
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return ItemAbilities.DEFAULT_SWORD_ACTIONS.contains(ability) || super.canPerformAction(stack, ability);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }

    public static double thrustAngle(int index) {
        return index * GOLDEN_ANGLE;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel server) || !(user instanceof Player player)) return;
        // 原版在回调后扣除当前使用刻。每五刻发出四把剑，第二把在第三刻首次造成伤害。
        int elapsed = getUseDuration(stack, user) - remaining + 1;
        int number = (int) (elapsed / TICKS_PER_BLADE);
        if (number == (int) ((elapsed - 1) / TICKS_PER_BLADE)) return;

        Vec3 eye = player.getEyePosition();
        Vec3 forward = player.getLookAngle();
        Vec3 up = Vec3.directionFromRotation(player.getXRot() - 90, player.getYRot());
        boolean right =
                (player.getMainArm() == HumanoidArm.RIGHT) == (player.getUsedItemHand() == InteractionHand.MAIN_HAND);
        double reach = Math.max(0, player.entityInteractionRange() - 0.25);
        double radius = Math.min(ORIGIN_RADIUS, reach * 0.25);
        double angle = thrustAngle(number - 1);
        Vec3 offset = forward.cross(up)
                .scale((right ? 1 : -1) * radius * Math.cos(angle))
                .add(up.scale(radius * (0.58 * Math.sin(angle) - 0.15)));
        Vec3 from = eye.add(offset);
        server.playSound(
                null,
                from.x,
                from.y,
                from.z,
                SoundEvents.PLAYER_ATTACK_SWEEP,
                player.getSoundSource(),
                0.4F,
                1.1F + 0.25F * player.getRandom().nextFloat());
        if (reach == 0) return;
        BlockHitResult obstruction = clip(player, eye, from);
        if (obstruction.getType() == HitResult.Type.BLOCK) {
            Vec3 contact = obstruction.getLocation();
            WhiteLandHolySwordPayload.send(player, contact, contact, number, impact(player, eye, from, obstruction, 0));
            return;
        }

        // 终点保留本把剑的大部分侧向偏移，各剑沿独立的线段前进。
        Vec3 tipOffset = offset.scale(0.85);
        double depth = Math.sqrt(reach * reach - tipOffset.lengthSqr());
        Vec3 end = eye.add(tipOffset).add(forward.scale(depth));
        BlockHitResult flight = clip(player, from, end);
        float fraction = flight.getType() == HitResult.Type.BLOCK
                ? (float) Math.min(1, from.distanceTo(flight.getLocation()) / from.distanceTo(end))
                : 1;
        WhiteLandHolySwordPayload.send(
                player, from, flight.getLocation(), number, impact(player, from, end, flight, fraction));
        if (number % 2 == 0 && fraction > 0) strike(server, player, stack, from, flight, reach);
    }

    @Nullable
    private static WhiteLandHolySwordPayload.Impact impact(
            Player player, Vec3 from, Vec3 to, BlockHitResult hit, float fraction) {
        if (hit.getType() == HitResult.Type.MISS) return null;
        var level = player.level();
        var pos = hit.getBlockPos();
        var state = level.getBlockState(pos);
        var fluid = level.getFluidState(pos);
        if (!fluid.isEmpty() && !state.is(fluid.createLegacyBlock().getBlock())) {
            // 同一方格内分别检查宿主与流体。两者在同一表面时采用宿主材质。
            var liquidHit = fluid.getShape(level, pos).clip(from, to, pos);
            if (liquidHit != null) {
                var context = CollisionContext.of(player);
                var host = Shapes.or(state.getShape(level, pos, context), state.getCollisionShape(level, pos, context));
                var hostHit = host.clip(from, to, pos);
                if (hostHit == null
                        || from.distanceToSqr(liquidHit.getLocation()) + 1.0E-10
                                < from.distanceToSqr(hostHit.getLocation())) {
                    state = fluid.createLegacyBlock();
                }
            }
        }
        return new WhiteLandHolySwordPayload.Impact(pos, hit.getDirection(), state, fraction);
    }

    private static void strike(
            ServerLevel server, Player player, ItemStack stack, Vec3 from, BlockHitResult flight, double reach) {
        Vec3 eye = player.getEyePosition();
        Vec3 forward = player.getLookAngle();
        Vec3 tip = flight.getLocation();
        var source =
                new DamageSource(
                        server.registryAccess().holderOrThrow(DamageTypeRegistry.WHITE_LAND_HOLY_SWORD),
                        player,
                        player,
                        from) {
                    @Override
                    public ItemStack getWeaponItem() {
                        return stack;
                    }
                };
        boolean hit = false;
        for (LivingEntity target :
                server.getEntitiesOfClass(LivingEntity.class, new AABB(from, tip).inflate(HIT_RADIUS))) {
            if (target == player
                    || !target.isAlive()
                    || target.isSpectator()
                    || !target.isAttackable()
                    || (target instanceof Player other && !player.canHarmPlayer(other))
                    || target.getBoundingBox().distanceToSqr(eye) > reach * reach
                    || target.getBoundingBox().getCenter().subtract(eye).dot(forward) <= 0
                    || !intersects(player, from, flight, target.getBoundingBox())
                    || NeoForge.EVENT_BUS
                            .post(new AttackEntityEvent(player, target))
                            .isCanceled()) continue;

            float damage = EnchantmentHelper.modifyDamage(server, stack, target, source, DAMAGE);
            if (!target.hurt(source, damage)) continue;
            hit = true;
            player.setLastHurtMob(target);
            float knockback = EnchantmentHelper.modifyKnockback(server, stack, target, source, 0);
            if (knockback > 0) {
                target.knockback(knockback * 0.5, from.x - target.getX(), from.z - target.getZ());
            }
            EnchantmentHelper.doPostAttackEffectsWithItemSource(server, target, source, stack);
        }
        if (hit) stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
    }

    private static boolean intersects(Player player, Vec3 from, BlockHitResult flight, AABB box) {
        Vec3 tip = flight.getLocation();
        AABB expanded = box.inflate(HIT_RADIUS);
        Vec3 entry = expanded.contains(from) ? from : expanded.clip(from, tip).orElse(null);
        if (entry == null) return false;
        // 宽判定可能擦过墙角，须检查到实体实际碰撞箱的路径。
        Vec3 contact = new Vec3(
                Mth.clamp(entry.x, box.minX, box.maxX),
                Mth.clamp(entry.y, box.minY, box.maxY),
                Mth.clamp(entry.z, box.minZ, box.maxZ));
        if (flight.getType() == HitResult.Type.BLOCK) {
            Vec3 pastTip = contact.subtract(tip);
            Vec3 normal = Vec3.atLowerCornerOf(flight.getDirection().getNormal());
            // 斜刺墙角时，宽判定的末端不得绕过实际撞击面。
            if (pastTip.dot(normal) < -1.0E-7 || pastTip.dot(tip.subtract(from)) > 1.0E-7) return false;
        }
        return clip(player, from, contact).getType() == HitResult.Type.MISS;
    }

    private static BlockHitResult clip(Player player, Vec3 from, Vec3 to) {
        var level = player.level();
        BlockHitResult hit =
                level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
        if (hit.isInside()) return new BlockHitResult(from, hit.getDirection(), hit.getBlockPos(), true);
        // 选取框涵盖花和火把。沿途再检查物理碰撞形状，包括越过所在方格的栅栏顶部。
        Vec3 end = hit.getLocation();
        int parts = Math.max(1, Mth.ceil(from.distanceTo(end) / 4));
        for (int i = 1; i <= parts; i++) {
            Vec3 start = i == 1 ? from : from.lerp(end, (double) (i - 1) / parts);
            Vec3 stop = i == parts ? end : from.lerp(end, (double) i / parts);
            var shapes =
                    new BlockCollisions<>(level, player, new AABB(start, stop).inflate(1.0E-6), false, (pos, shape) -> {
                        // BlockCollisions 提供已平移至世界坐标的形状。
                        var contact = shape.clip(start, stop, BlockPos.ZERO);
                        return contact == null ? null : contact.withPosition(pos.immutable());
                    });
            BlockHitResult nearest = null;
            while (shapes.hasNext()) {
                var contact = shapes.next();
                if (contact != null
                        && (nearest == null
                                || start.distanceToSqr(contact.getLocation())
                                        < start.distanceToSqr(nearest.getLocation()))) {
                    nearest = contact;
                }
            }
            if (nearest != null) {
                return nearest.isInside()
                        ? new BlockHitResult(start, nearest.getDirection(), nearest.getBlockPos(), true)
                        : nearest;
            }
        }
        return hit;
    }
}
