package com.dawnduskterminal.modules.experiment.upgrade;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.mixin.LivingEntityDamageAccess;
import com.dawnduskterminal.modules.experiment.block.Experiment052Block;
import com.dawnduskterminal.modules.experiment.block.entity.ArmorBarrierBlockEntity;
import com.dawnduskterminal.modules.experiment.content.Experiment047;
import com.dawnduskterminal.modules.experiment.entity.CarminiteShrapnelEntity;
import com.dawnduskterminal.modules.machine.block.E115RegeneratorBlock;
import com.dawnduskterminal.modules.machine.block.entity.E115RegeneratorBlockEntity;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFStats;

/** 试验物品 047 至 050 的护甲强化由服务端统一结算。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class ArmorUpgrades {
    // 暮色森林 VanishingBlock.tick 在消失 80 刻后发出预告，再过 15 刻才恢复碰撞。
    private static final int REAPPEAR_WARNING_TICKS = 15;
    private static final int INVISIBILITY_TICKS = 80 + REAPPEAR_WARNING_TICKS;

    private ArmorUpgrades() {}

    /** 每件增加十个百分点，同类符文合并后只判定一次。 */
    private static boolean trigger(Player player, int pieces) {
        return pieces > 0 && player.getRandom().nextInt(10) < pieces;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || !(player.level() instanceof ServerLevel level)
                || event.getAmount() <= 0
                || event.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) {
            return;
        }
        DamageSource source = event.getSource();
        // 射弹与屏障直接碰撞。部分敌怪的近战判定只检查距离，还需阻止隔墙命中。
        if (source.getDirectEntity() instanceof Enemy
                && !source.is(DamageTypeTags.IS_EXPLOSION)
                && level.getBlockEntity(player.blockPosition()) instanceof ArmorBarrierBlockEntity barrier
                && barrier.belongsTo(player)) {
            event.setCanceled(true);
            return;
        }
        int pieces = 0;
        for (ItemStack armor : player.getArmorSlots()) {
            if (UpgradeSlot.get(armor) == TowerRune.REAPPEARING_BLOCK) {
                pieces++;
            }
        }
        // 原版稍后才检查盾牌与受击冷却，已经免除的攻击不应触发闪避。
        if (pieces == 0 || player.isDamageSourceBlocked(source)) {
            return;
        }
        if (player.invulnerableTime > 10
                && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)
                && event.getAmount() <= ((LivingEntityDamageAccess) player).ddt$lastHurt()) {
            return;
        }
        if (trigger(player, pieces)) {
            event.setCanceled(true);
            player.setData(Experiment047.HIDDEN_UNTIL, level.getGameTime() + INVISIBILITY_TICKS);
            player.addEffect(
                    new MobEffectInstance(MobEffects.INVISIBILITY, INVISIBILITY_TICKS, 0, false, false, false));
            UpgradeSlot.reappear(player, true);
            for (Mob mob : level.getEntitiesOfClass(
                    Mob.class, player.getBoundingBox().inflate(64), mob -> mob.getTarget() == player)) {
                mob.setTarget(null);
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            }
        }
    }

    /** 追踪开始或重新登录时可能收到旧数据。两端均检查截止时间，客户端为世界时钟同步预留一秒。 */
    public static boolean isHidden(Player player) {
        Long end = player.getExistingDataOrNull(Experiment047.HIDDEN_UNTIL);
        if (end == null) {
            return false;
        }
        long remaining = end - player.level().getGameTime();
        return remaining > 0 && remaining <= INVISIBILITY_TICKS + (player.level().isClientSide ? 20 : 0);
    }

    @SubscribeEvent
    public static void onVisibility(LivingEvent.LivingVisibilityEvent event) {
        if (event.getEntity() instanceof Player player && isHidden(player)) {
            event.modifyVisibility(0);
        }
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof Player player && isHidden(player)) {
            event.setCanceled(true);
        }
    }

    /** 在原版护甲、抗性与附魔生效后，按加法合并反建器的免伤比例。 */
    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof Player player)
                || player.level().isClientSide
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        int reduction = 0;
        for (ItemStack armor : player.getArmorSlots()) {
            reduction += switch (UpgradeSlot.get(armor)) {
                case ANTIBUILDER -> 7;
                case ANTIBUILDER_TYPE2 -> 10;
                default -> 0;
            };
        }
        if (reduction > 0) {
            event.setNewDamage(event.getNewDamage() * ((100 - reduction) / 100.0F));
        }
    }

    @SubscribeEvent
    public static void afterDamage(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof Player player)
                || !(player.level() instanceof ServerLevel level)
                || event.getNewDamage() <= 0) {
            return;
        }
        DamageSource source = event.getSource();
        // 自身引发的爆炸及其碎片均保留来源，不能再次触发反击。
        if (source.getEntity() == player
                && source.is(DamageTypeTags.IS_EXPLOSION)
                && (source.getDirectEntity() == player
                        || source.getDirectEntity() instanceof CarminiteShrapnelEntity)) {
            return;
        }
        int silence = 0;
        int explosive = 0;
        ItemStack charge = ItemStack.EMPTY;
        ItemStack builder = ItemStack.EMPTY;
        for (ItemStack armor : player.getArmorSlots()) {
            switch (UpgradeSlot.get(armor)) {
                case EXPERIMENT_065 -> silence++;
                case EXPERIMENT_052 -> {
                    explosive++;
                    charge = armor;
                }
                case TOWERDEV_BUILDER_TYPE2 -> builder = armor;
                default -> {}
            }
        }
        if (source.getEntity() instanceof LivingEntity attacker && attacker != player && trigger(player, silence)) {
            UpgradeCombat.silence(attacker);
        }
        if (trigger(player, explosive) && !UpgradeSlot.remove(charge).isEmpty()) {
            Experiment052Block.detonateAt(level, player.getX(), player.getY(0.5), player.getZ(), player);
        }
        if (!builder.isEmpty() && !source.is(DamageTypeTags.BYPASSES_ARMOR) && player.isAlive()) {
            surround(player, builder);
        }
    }

    private static void surround(Player player, ItemStack builder) {
        var state = Experiment047.BARRIER.get().defaultBlockState();
        BlockPos.betweenClosedStream(player.getBoundingBox().deflate(1.0E-5)).forEach(pos -> {
            if (TemporaryBuilder.place(player, pos.immutable(), Direction.UP, builder, state)
                    && player.level().getBlockEntity(pos) instanceof ArmorBarrierBlockEntity barrier) {
                barrier.setOwner(player);
            }
        });
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel)) {
            return;
        }
        Long end = player.getExistingDataOrNull(Experiment047.HIDDEN_UNTIL);
        if (end != null) {
            if (!isHidden(player) || !player.hasEffect(MobEffects.INVISIBILITY)) {
                player.removeData(Experiment047.HIDDEN_UNTIL);
                UpgradeSlot.reappear(player, false);
            } else if (end - player.level().getGameTime() == REAPPEAR_WARNING_TICKS) {
                UpgradeSlot.reappear(player, true);
            }
        }
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        for (ItemStack armor : player.getArmorSlots()) {
            switch (UpgradeSlot.get(armor)) {
                case E_115_REGENERATOR -> tryFeed(player);
                case CARMINITE_BUILDER -> {
                    if (armor == player.getItemBySlot(EquipmentSlot.FEET)) {
                        extendBridge(player, armor);
                    }
                }
                default -> {}
            }
        }
    }

    /** 使用实际水平位移，倒退或侧移时仍向脚下即将跨入的方格延伸。 */
    private static void extendBridge(Player player, ItemStack boots) {
        if (!player.onGround() || player.isPassenger() || player.getAbilities().flying) {
            return;
        }
        Vec3 movement = player.getKnownMovement();
        double speed = movement.horizontalDistance();
        if (speed < 1.0E-5) {
            return;
        }
        BlockPos support = player.getOnPos();
        if (!player.isShiftKeyDown() && !player.level().getBlockState(support).is(TFBlocks.BUILT_BLOCK.get())) {
            return;
        }
        double lead = player.getBbWidth() * 0.5 / speed;
        BlockPos target = BlockPos.containing(
                player.getX() + movement.x * lead, support.getY(), player.getZ() + movement.z * lead);
        if (!target.equals(support)) {
            TemporaryBuilder.place(player, target, Direction.UP, boots);
        }
    }

    /** 每件按再生机的产出概率独立判定，营养、统计与音效沿用暮色森林的方块食用规则。 */
    private static void tryFeed(Player player) {
        if (!player.canEat(false)
                || player.getRandom().nextInt(E115RegeneratorBlockEntity.RANDOM_TICK_VOLUME)
                        >= E115RegeneratorBlockEntity.RANDOM_TICK_STEPS) {
            return;
        }
        player.getFoodData().eat(4, 0.3F);
        player.awardStat(TFStats.E115_SLICES_EATEN.get());
        player.level()
                .playSound(
                        null,
                        player.blockPosition(),
                        SoundEvents.GENERIC_EAT,
                        SoundSource.PLAYERS,
                        0.5F,
                        0.9F + player.getRandom().nextFloat() * 0.1F);
        if (player instanceof ServerPlayer serverPlayer) {
            ItemStack slice = E115RegeneratorBlock.newSourceStack();
            CriteriaTriggers.CONSUME_ITEM.trigger(serverPlayer, slice);
            player.awardStat(Stats.ITEM_USED.get(slice.getItem()));
        }
    }
}
