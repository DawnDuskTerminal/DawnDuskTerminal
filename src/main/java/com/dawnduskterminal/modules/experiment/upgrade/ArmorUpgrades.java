package com.dawnduskterminal.modules.experiment.upgrade;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.block.entity.ArmorBarrierBlockEntity;
import com.dawnduskterminal.modules.experiment.content.Experiment047;
import com.dawnduskterminal.modules.experiment.entity.CarminiteShrapnelEntity;
import com.dawnduskterminal.modules.machine.block.E115RegeneratorBlock;
import com.dawnduskterminal.modules.machine.block.entity.E115RegeneratorBlockEntity;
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
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFStats;

/** 试验物品 047 至 050 的护甲强化由服务端统一结算。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class ArmorUpgrades {
    // 护甲的隐身时长独立于暮色森林的重现方块，保留最后 15 刻的重现预告。
    private static final int REAPPEAR_WARNING_TICKS = 15;
    private static final int INVISIBILITY_TICKS = 40;

    private ArmorUpgrades() {}

    /** 同类符文的触发概率相加，每次受伤只判定一次。 */
    private static boolean trigger(Player player, int percent) {
        return percent > 0 && player.getRandom().nextInt(100) < percent;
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
        }
    }

    private static void hide(ServerLevel level, Player player) {
        player.setData(Experiment047.HIDDEN_UNTIL, level.getGameTime() + INVISIBILITY_TICKS);
        // 重现独立控制隐身标志，不改变已有隐身药水的持续时间。
        player.setInvisible(true);
        UpgradeSlot.reappear(player, true);
        for (Mob mob : level.getEntitiesOfClass(
                Mob.class, player.getBoundingBox().inflate(64), mob -> mob.getTarget() == player)) {
            mob.setTarget(null);
            mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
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

    static void reveal(Player player) {
        if (player.level().isClientSide || !player.hasData(Experiment047.HIDDEN_UNTIL)) return;
        player.removeData(Experiment047.HIDDEN_UNTIL);
        player.setInvisible(player.isSpectator() || player.hasEffect(MobEffects.INVISIBILITY));
        UpgradeSlot.reappear(player, false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAttack(AttackEntityEvent event) {
        reveal(event.getEntity());
    }

    /** 只在发射时解除重现。旧射弹命中、区块重新加载或护甲自动反击均不属于主动攻击。 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLaunch(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide
                || event.loadedFromDisk()
                || !(event.getEntity() instanceof Projectile shot)
                || !(shot.getOwner() instanceof Player player)
                || !isHidden(player)) return;
        if (UpgradeCombat.isNewAttack(shot)) reveal(player);
    }

    /** 直接造成伤害的法术不经过近战或射弹事件。荆棘和护甲爆炸属于被动反击。 */
    @SubscribeEvent
    public static void onDirectAttack(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (source.getDirectEntity() instanceof Player player
                && player != event.getEntity()
                && !source.is(DamageTypes.THORNS)
                && !source.is(DamageTypeTags.IS_EXPLOSION)) {
            reveal(player);
        }
    }

    /** 与 065 的环境伤害判定一致。直接来源和间接来源均为空时，伤害正常结算。 */
    @SubscribeEvent
    public static void preventDamageWhileHidden(EntityInvulnerabilityCheckEvent event) {
        if (event.getEntity() instanceof Player player
                && isHidden(player)
                && (event.getSource().getDirectEntity() != null
                        || event.getSource().getEntity() != null)) {
            event.setInvulnerable(true);
        }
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
        int reappearing = 0;
        int silence = 0;
        int explosive = 0;
        ItemStack charge = ItemStack.EMPTY;
        ItemStack builder = ItemStack.EMPTY;
        for (ItemStack armor : player.getArmorSlots()) {
            switch (UpgradeSlot.get(armor)) {
                case REAPPEARING_BLOCK -> reappearing++;
                case EXPERIMENT_065 -> silence++;
                case EXPERIMENT_052 -> {
                    explosive++;
                    charge = armor;
                }
                case TOWERDEV_BUILDER_TYPE2 -> builder = armor;
                default -> {}
            }
        }
        boolean armorDamage = !source.is(DamageTypeTags.BYPASSES_ARMOR);
        // 隐身期间只有环境伤害能实际扣血。本次伤害解除重现，不再重新判定。
        if (isHidden(player)) {
            reveal(player);
        } else if (armorDamage && player.isAlive() && trigger(player, reappearing * 8)) {
            hide(level, player);
        }
        if (source.getEntity() instanceof LivingEntity attacker
                && attacker != player
                && trigger(player, silence * 10)) {
            UpgradeCombat.silence(attacker);
        }
        if (trigger(player, explosive * 10)) {
            UpgradeCombat.detonate(player, charge, player.getBoundingBox().getCenter());
        }
        if (armorDamage && !builder.isEmpty() && player.isAlive()) {
            surround(player, builder);
        }
    }

    private static void surround(Player player, ItemStack builder) {
        var state = Experiment047.BARRIER.get().defaultBlockState();
        BlockPos.betweenClosedStream(player.getBoundingBox().deflate(1.0E-5))
                .forEach(pos -> TemporaryBuilder.place(player, pos.immutable(), Direction.UP, builder, state));
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel)) {
            return;
        }
        Long end = player.getExistingDataOrNull(Experiment047.HIDDEN_UNTIL);
        if (end != null) {
            if (!isHidden(player)) {
                reveal(player);
            } else {
                // 原版在状态效果发生变化时会依据药水重新设置隐身标志。
                if (!player.isInvisible()) player.setInvisible(true);
                if (end - player.level().getGameTime() == REAPPEAR_WARNING_TICKS) {
                    UpgradeSlot.reappear(player, true);
                }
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

    /** 在空中潜行时直接垫脚。落地后按实际水平位移搭桥，倒退或侧移时也能延伸。 */
    private static void extendBridge(Player player, ItemStack boots) {
        if (player.getAbilities().flying || player.isFallFlying()) {
            return;
        }
        if (!player.onGround()) {
            if (player.isShiftKeyDown()) {
                TemporaryBuilder.place(player, player.blockPosition().below(), Direction.UP, boots);
            }
            return;
        }
        Vec3 movement = player.getKnownMovement();
        double speed = movement.horizontalDistance();
        if (player.isPassenger() || speed < 1.0E-5) {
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
