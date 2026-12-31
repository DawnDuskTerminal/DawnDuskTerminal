package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.equipment.item.EnchantableWeaponItem;
import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.content.Experiment037;
import com.dawnduskterminal.modules.experiment.content.Experiment041;
import com.dawnduskterminal.modules.experiment.content.Experiment043;
import com.dawnduskterminal.modules.experiment.item.FireJetProcess;
import com.dawnduskterminal.modules.experiment.item.GhastTrapProcess;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeCombat;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeSlot;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.modules.terrain.content.TowerRunes;
import com.dawnduskterminal.registry.EffectRegistry;
import com.dawnduskterminal.registry.SoundRegistry;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFParticleType;
import twilightforest.init.TFSounds;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** 高塔装备的普通近战命中与额外挥击均经过服务端实际伤害流程。 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class UpgradeCombatTests {
    private UpgradeCombatTests() {}

    private static final class Fighter extends FakePlayer {
        float blastDamage;

        Fighter(GameTestHelper helper, ItemStack gear, TowerRune rune) {
            super(helper.getLevel(), new GameProfile(UUID.randomUUID(), "ddt_fighter"));
            helper.assertTrue(UpgradeSlot.install(gear, new ItemStack(TowerRunes.block(rune))), "rune rejected");
            setItemInHand(InteractionHand.MAIN_HAND, gear);
            setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(8, 1, 2))));
            setYRot(0);
            // 模拟本刻的准星方向已经改变，而头部姿态尚未更新。
            setYHeadRot(90);
            setXRot(0);
            setOldPosAndRot();
            // FakePlayer 不执行装备属性更新和攻击蓄力计时。
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(7.0);
            attackStrengthTicker = 40;
        }

        @Override
        public boolean hurt(DamageSource source, float amount) {
            if (source.is(DamageTypeTags.IS_EXPLOSION)) blastDamage += amount;
            return super.hurt(source, amount);
        }
    }

    @GameTest(template = "ddt_large")
    public static void explosiveSwordConsumesRuneOnlyOnHit(GameTestHelper helper) {
        var sword = Experiment036.ITEM.toStack();
        var player = new Fighter(helper, sword, TowerRune.EXPERIMENT_052);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(16, 16, 14))));
        UpgradeCombat.swing(player);
        var target = helper.spawn(EntityType.PIG, 16, 16, 16);
        target.setInvulnerable(true);
        player.attack(target);
        helper.assertTrue(UpgradeSlot.get(sword) == TowerRune.EXPERIMENT_052, "挥空或命中无敌目标时不得消耗符文。");
        target.setInvulnerable(false);
        Vec3 center = target.getBoundingBox().getCenter();
        var blasts = new ArrayList<Explosion>();
        Consumer<ExplosionEvent.Detonate> observe = event -> {
            blasts.add(event.getExplosion());
            // 模拟玩家未加入世界，须将其纳入实际爆炸的伤害计算。
            event.getAffectedEntities().add(player);
        };
        NeoForge.EVENT_BUS.addListener(ExplosionEvent.Detonate.class, observe);
        try {
            player.attack(target);
        } finally {
            NeoForge.EVENT_BUS.unregister(observe);
        }
        helper.assertTrue(
                UpgradeSlot.ingredient(sword).isEmpty()
                        && blasts.size() == 1
                        && blasts.getFirst().center().distanceToSqr(center) < 1.0E-8,
                "近战命中后应消耗符文，仅在命中目标的中心引爆一次。");
        float fullDamage = new ExplosionDamageCalculator().getEntityDamageAmount(blasts.getFirst(), player);
        helper.assertTrue(Math.abs(player.blastDamage - fullDamage * 0.1F) < 0.001F, "持剑者仅应承受自身爆炸伤害的十分之一。");
        helper.succeed();
    }

    @GameTest(template = "ddt_large")
    public static void creativeAttacksAndMiningKeepExplosiveRune(GameTestHelper helper) {
        var axe = Experiment041.ITEM.toStack();
        var player = new Fighter(helper, axe, TowerRune.EXPERIMENT_052);
        player.setGameMode(GameType.CREATIVE);
        var pos = helper.absolutePos(new BlockPos(16, 16, 16));
        player.setPos(Vec3.atBottomCenterOf(pos.north(2)));
        var rune = UpgradeSlot.ingredient(axe);
        var nearby = helper.spawn(EntityType.PIG, 17, 16, 16);
        player.attack(helper.spawn(EntityType.PIG, 16, 16, 16));
        helper.assertTrue(
                nearby.getLastDamageSource() != null
                        && nearby.getLastDamageSource().is(DamageTypeTags.IS_EXPLOSION)
                        && ItemStack.matches(UpgradeSlot.ingredient(axe), rune),
                "创造模式近战引爆后应保留符文。");
        helper.setBlock(16, 16, 16, Blocks.OAK_LOG);
        var next = helper.spawn(EntityType.PIG, 15, 16, 16);
        player.gameMode.destroyBlock(pos);
        helper.assertTrue(
                next.getLastDamageSource() != null
                        && next.getLastDamageSource().is(DamageTypeTags.IS_EXPLOSION)
                        && ItemStack.matches(UpgradeSlot.ingredient(axe), rune),
                "创造模式挖掘时应能再次引爆并保留同一枚符文。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void trapUsesCurrentAimAndIgnoresRejectedHits(GameTestHelper helper) {
        var player = new Fighter(helper, new ItemStack(Experiment036.ITEM.get()), TowerRune.GHAST_TRAP);
        helper.setBlock(8, 2, 7, Blocks.STONE);
        var pig = helper.spawn(EntityType.PIG, 8, 2, 6);
        pig.setInvulnerable(true);
        player.setLastHurtMob(pig);
        UpgradeCombat.swing(player);
        helper.assertTrue(
                pig.getHealth() == 10 && pig.getDeltaMovement().lengthSqr() == 0,
                "a rejected attack must not pull even if the last target matches");
        pig.setInvulnerable(false);
        player = new Fighter(helper, new ItemStack(Experiment036.ITEM.get()), TowerRune.GHAST_TRAP);
        UpgradeCombat.swing(player);
        helper.assertTrue(
                pig.getHealth() == 3 && pig.getDeltaMovement().z < 0,
                "an enemy in front of a clickable block must still be pulled");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void trapPrefersDirectAimAndChecksVisibility(GameTestHelper helper) {
        var player = new Fighter(helper, Experiment036.ITEM.toStack(), TowerRune.GHAST_TRAP);
        var offCenter = helper.spawn(EntityType.PIG, 9, 2, 9);
        var center = helper.spawn(EntityType.PIG, 8, 2, 12);
        var wide = helper.spawn(EntityType.PIG, 6, 2, 7);
        UpgradeCombat.swing(player);
        helper.assertTrue(
                center.getHealth() == 3 && offCenter.getHealth() == 10 && wide.getHealth() == 10,
                "放宽瞄准范围后仍应优先命中准星直接指向的目标。");
        center.discard();
        helper.setBlock(9, 2, 7, Blocks.STONE);
        UpgradeCombat.swing(new Fighter(helper, Experiment036.ITEM.toStack(), TowerRune.GHAST_TRAP));
        helper.assertTrue(offCenter.getHealth() == 10 && wide.getHealth() == 10, "瞄准容差不能穿过遮挡物或命中横向偏离过远的目标。");
        helper.setBlock(9, 2, 7, Blocks.AIR);
        UpgradeCombat.swing(new Fighter(helper, Experiment036.ITEM.toStack(), TowerRune.GHAST_TRAP));
        helper.assertTrue(
                offCenter.getHealth() == 3 && offCenter.getDeltaMovement().z < 0 && wide.getHealth() == 10,
                "准星偏离一格时仍应造成正常伤害，并将目标拉向玩家。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void trapPullsWithoutDestroyingDrops(GameTestHelper helper) {
        var sword = new ItemStack(Experiment036.ITEM.get());
        var player = new Fighter(helper, sword, TowerRune.GHAST_TRAP);
        var enchantments = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        sword.enchant(enchantments.getHolderOrThrow(Enchantments.SHARPNESS), 3);
        var first = helper.spawn(EntityType.PIG, 8, 2, 9);
        var behind = helper.spawn(EntityType.PIG, 8, 2, 12);
        var drop = new ItemEntity(
                helper.getLevel(), first.getX(), first.getY(), first.getZ() - 1, new ItemStack(Items.DIAMOND));
        helper.getLevel().addFreshEntity(drop);
        UpgradeCombat.swing(player);
        helper.assertTrue(first.getHealth() == 1, "陷阱牵引应保留完整的七点近战伤害和两点锋利附魔伤害。");
        helper.assertTrue(first.getDeltaMovement().z < 0, "melee knockback must be reversed");
        helper.assertTrue(
                drop.isAlive()
                        && drop.getDeltaMovement().z < 0
                        && drop.getItem().is(Items.DIAMOND),
                "lost drop");
        helper.assertTrue(behind.getHealth() == 10, "the trap must only strike the first target");
        helper.assertTrue(
                player.getAttackStrengthScale(0) == 0 && sword.getDamageValue() == 1,
                "one swing must consume one charge");
        first.discard();
        UpgradeCombat.swing(player);
        helper.assertTrue(behind.getHealth() == 10, "a duplicate swing must not strike another target");
        helper.succeed();
    }

    @GameTest(template = "ddt_large", timeoutTicks = 100)
    public static void trapPullsItemOverTimeToMovingPlayer(GameTestHelper helper) {
        var player = new Fighter(helper, Experiment036.ITEM.toStack(), TowerRune.GHAST_TRAP);
        player.setPos(helper.absoluteVec(new Vec3(14.5, 8, 6.5)));
        for (int x = 13; x <= 18; x++) helper.setBlock(x, 7, 6, Blocks.STONE);
        Vec3 start = player.getEyePosition().add(0, 0, 14);
        var drop = new ItemEntity(helper.getLevel(), start.x, start.y, start.z, new ItemStack(Items.DIAMOND, 3));
        drop.setDefaultPickUpDelay();
        helper.getLevel().addFreshEntity(drop);
        var sounds = new ArrayList<PlayLevelSoundEvent.AtEntity>();
        Consumer<PlayLevelSoundEvent.AtEntity> listener = event -> {
            if (event.getEntity() == player
                    && event.getSound() != null
                    && event.getSound().value() == SoundRegistry.TRAP_ON_3.get()) sounds.add(event);
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtEntity.class, listener);
        try {
            verifyTrapParticles(
                    helper, player, start, UpgradePacketProbe.capture(player, () -> UpgradeCombat.swing(player)));
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        helper.assertTrue(sounds.size() == 1, "高塔剑捕获物品时应播放一次指定的陷阱声。");
        var last = new Vec3[] {start};
        helper.onEachTick(() -> {
            if (!drop.hasData(Experiment036.TRAP_PULL)) return;
            helper.assertTrue(drop.isAlive() && drop.getItem().getCount() == 3, "牵引不得销毁掉落物或改变数量。");
            helper.assertTrue(drop.position().distanceTo(last[0]) <= 0.241, "单刻牵引距离不得随射程增加。");
            last[0] = drop.position();
        });
        helper.runAfterDelay(20, () -> {
            double remaining = drop.distanceTo(player);
            helper.assertTrue(remaining > 8 && remaining < 11, "远处掉落物经过一秒应仍在向玩家移动。");
            player.setPos(player.position().add(2, 0, 0));
            player.setYRot(90);
        });
        helper.runAfterDelay(
                45,
                () -> helper.assertTrue(
                        drop.distanceTo(player) > 2 && drop.distanceTo(player) < 5, "玩家移动并转身后，掉落物仍须向玩家靠近。"));
        helper.runAfterDelay(83, () -> {
            helper.assertTrue(
                    drop.isAlive() && drop.distanceTo(player) < 1 && !drop.hasData(Experiment036.TRAP_PULL),
                    "一次挥剑应使掉落物到达玩家身边并停止牵引。");
            drop.playerTouch(player);
            helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 3, "到达后应由原版拾取全部物品。");
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_large", timeoutTicks = 90)
    public static void trapReelsInActualMiningDrops(GameTestHelper helper) {
        var player = new Fighter(helper, Experiment037.ITEM.toStack(), TowerRune.GHAST_TRAP);
        var pos = helper.absolutePos(new BlockPos(16, 9, 20));
        player.setPos(Vec3.atBottomCenterOf(pos.north(12).below()));
        helper.setBlock(16, 7, 8, Blocks.STONE);
        helper.setBlock(16, 9, 20, Blocks.STONE);
        var packets = UpgradePacketProbe.capture(player, () -> player.gameMode.destroyBlock(pos));
        verifyTrapParticles(helper, player, Vec3.atCenterOf(pos), packets);
        var drops = helper.getLevel()
                .getEntitiesOfClass(
                        ItemEntity.class,
                        new net.minecraft.world.phys.AABB(pos),
                        item -> item.getItem().is(Items.COBBLESTONE));
        helper.assertTrue(drops.size() == 1, "高塔镐挖掘石头应生成一份圆石。");
        var drop = drops.getFirst();
        helper.runAfterDelay(
                15,
                () -> helper.assertTrue(
                        drop.distanceTo(player) > 7 && drop.distanceTo(player) < 10, "挖掘掉落物应平缓地向玩家靠近。"));
        helper.runAfterDelay(75, () -> {
            helper.assertTrue(drop.isAlive() && drop.distanceTo(player) < 1, "挖掘结束后掉落物应继续移动至玩家身边。");
            helper.succeed();
        });
    }

    private static void verifyTrapParticles(
            GameTestHelper helper, Fighter player, Vec3 target, List<Packet<?>> packets) {
        int count = 0;
        for (var packet : packets) {
            if (!(packet instanceof ClientboundLevelParticlesPacket particle)
                    || particle.getParticle() != GhastTrapProcess.TRAP_PARTICLE) continue;
            count++;
            var end = new Vec3(particle.getX(), particle.getY(), particle.getZ());
            var start = end.add(particle.getXDist(), particle.getYDist(), particle.getZDist());
            double fraction = end.distanceTo(player.getEyePosition()) / start.distanceTo(player.getEyePosition());
            helper.assertTrue(
                    particle.getCount() == 0 && particle.getMaxSpeed() == 1 && start.distanceTo(target) < 0.8,
                    "暮色森林粒子的起点必须在目标附近。");
            helper.assertTrue(
                    fraction >= 0.249
                            && fraction <= 0.551
                            && end.distanceTo(start.lerp(player.getEyePosition(), 1 - fraction)) < 0.001,
                    "陷阱粒子必须向玩家收束并在途中消失。");
        }
        helper.assertTrue(count == 5, "每次陷阱反馈都应发送五颗粒子。");
    }

    @GameTest(template = "ddt_empty")
    public static void trapCannotStrikeThroughWallsOrReplaceMelee(GameTestHelper helper) {
        var player = new Fighter(helper, new ItemStack(Experiment036.ITEM.get()), TowerRune.GHAST_TRAP);
        var far = helper.spawn(EntityType.PIG, 8, 2, 8);
        helper.setBlock(8, 2, 5, Blocks.STONE);
        UpgradeCombat.swing(player);
        helper.assertTrue(far.getHealth() == 10, "the wall must stop a trap swing");
        player = new Fighter(helper, new ItemStack(Experiment036.ITEM.get()), TowerRune.GHAST_TRAP);
        var near = helper.spawn(EntityType.PIG, 8, 2, 4);
        player.attack(near);
        helper.assertTrue(
                near.getHealth() == 3 && near.getDeltaMovement().z > 0, "in-range melee must remain unchanged");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void reappearingHitsAllForwardTargetsWithinReach(GameTestHelper helper) {
        var sword = new ItemStack(Experiment036.ITEM.get());
        var player = new Fighter(helper, sword, TowerRune.REAPPEARING_BLOCK);
        helper.setBlock(8, 2, 3, Blocks.STONE);
        var first = helper.spawn(EntityType.PIG, 8, 2, 4);
        var second = helper.spawn(EntityType.PIG, 8, 2, 5);
        var beyond = helper.spawn(EntityType.PIG, 8, 2, 6);
        var aside = helper.spawn(EntityType.PIG, 9, 2, 4);
        var left = helper.spawn(EntityType.PIG, 6, 2, 3);
        var rear = helper.spawn(EntityType.PIG, 8, 2, 1);
        UpgradeCombat.swing(player);
        helper.assertTrue(
                first.getHealth() == 3 && second.getHealth() == 3, "both targets behind stone must take a full strike");
        helper.assertTrue(aside.getHealth() == 3 && left.getHealth() == 3, "前方左右两侧的生物都应受到完整伤害。");
        helper.assertTrue(beyond.getHealth() == 10 && rear.getHealth() == 10, "不得攻击背后或超出触及距离的生物。");
        helper.assertTrue(sword.getDamageValue() == 1, "piercing must not charge the weapon once per target");
        helper.assertBlockPresent(Blocks.STONE, 8, 2, 3);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void reappearingSweepsOnMissAndOnDirectHit(GameTestHelper helper) {
        var player = new Fighter(helper, Experiment036.ITEM.toStack(), TowerRune.REAPPEARING_BLOCK);
        var east = helper.spawn(EntityType.PIG, 10, 1, 4);
        var west = helper.spawn(EntityType.PIG, 6, 1, 4);
        UpgradeCombat.swing(player);
        helper.assertTrue(east.getHealth() == 3 && west.getHealth() == 3, "准星未对准实体或方块时应命中前方两侧的生物。");
        east.discard();
        west.discard();
        var primary = helper.spawn(EntityType.PIG, 8, 2, 4);
        var secondary = helper.spawn(EntityType.PIG, 10, 2, 3);
        var behind = helper.spawn(EntityType.PIG, 9, 2, 1);
        player = new Fighter(helper, Experiment036.ITEM.toStack(), TowerRune.REAPPEARING_BLOCK);
        player.attack(primary);
        helper.assertTrue(
                primary.getHealth() == 3 && secondary.getHealth() == 3 && behind.getHealth() == 10,
                "直接命中生物时也应覆盖前方，且主目标只结算一次。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void fireAndSmokeOnEmptySwing(GameTestHelper helper) {
        var fire = new Fighter(helper, Experiment041.ITEM.toStack(), TowerRune.ENCASED_FIRE_JET);
        var smoke = new Fighter(helper, Experiment036.ITEM.toStack(), TowerRune.ENCASED_SMOKER);
        var enemy = helper.spawn(EntityType.ZOMBIE, 6, 1, 2);
        enemy.getAttribute(Attributes.ARMOR).setBaseValue(0);
        var animal = helper.spawn(EntityType.PIG, 10, 2, 4);
        var beyond = helper.spawn(EntityType.PIG, 12, 2, 4);
        var sounds = new ArrayList<PlayLevelSoundEvent.AtPosition>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getSound() == null) return;
            var sound = event.getSound().value();
            if (sound == SoundEvents.GHAST_SHOOT || sound == TFSounds.SMOKER_START.get()) sounds.add(event);
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listener);
        try {
            var ring = UpgradePacketProbe.capture(fire, () -> UpgradeCombat.swing(fire));
            helper.assertTrue(
                    enemy.getHealth() == 13 && animal.getHealth() == 3 && enemy.isOnFire() && animal.isOnFire(),
                    "工具空挥应分别对周围的敌怪和动物造成近战伤害并点燃。");
            helper.assertTrue(
                    ring.stream()
                                    .filter(packet -> packet instanceof ClientboundLevelParticlesPacket particle
                                            && particle.getParticle() == ParticleTypes.FLAME)
                                    .count()
                            == 24,
                    "空挥应当出现完整火环。");
            var burst = UpgradePacketProbe.capture(smoke, () -> UpgradeCombat.swing(smoke));
            helper.assertTrue(
                    burst.stream()
                            .anyMatch(packet -> packet instanceof ClientboundLevelParticlesPacket particle
                                    && particle.getParticle() == TFParticleType.HUGE_SMOKE.get()),
                    "空挥应当出现大烟雾粒子。");
            helper.assertTrue(
                    animal.hasEffect(EffectRegistry.SMOKE)
                            && enemy.hasEffect(EffectRegistry.SMOKE)
                            && !smoke.hasEffect(EffectRegistry.SMOKE)
                            && !beyond.hasEffect(EffectRegistry.SMOKE),
                    "烟雾应同时覆盖附近的动物与敌怪，施放者和范围外的生物不受影响。");
            UpgradeCombat.swing(fire);
            UpgradeCombat.swing(smoke);
            helper.assertTrue(
                    sounds.size() == 2
                            && sounds.getFirst().getSound().value() == SoundEvents.GHAST_SHOOT
                            && sounds.getLast().getSound().value() == TFSounds.SMOKER_START.get(),
                    "每次空挥应播放对应音效，同一刻重复提交不得重放。");
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void fireJetAppliesMeleeAndIgnitionSeparately(GameTestHelper helper) {
        var axe = new ItemStack(Experiment041.ITEM.get());
        var enchantments = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        axe.enchant(enchantments.getHolderOrThrow(Enchantments.SMITE), 1);
        var player = new Fighter(helper, axe, TowerRune.ENCASED_FIRE_JET);
        var primary = helper.spawn(EntityType.PIG, 8, 2, 4);
        var bystander = helper.spawn(EntityType.PIG, 9, 2, 2);
        var enemy = helper.spawn(EntityType.ZOMBIE, 6, 1, 2);
        enemy.getAttribute(Attributes.ARMOR).setBaseValue(0);
        enemy.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200));
        var immune = helper.spawn(EntityType.BLAZE, 7, 2, 4);
        var recovering = helper.spawn(EntityType.COW, 8, 1, 1);
        recovering.hurt(recovering.damageSources().generic(), 8);
        var beyond = helper.spawn(EntityType.PIG, 8, 2, 7);
        player.attack(primary);
        helper.assertTrue(primary.getHealth() == 3 && bystander.getHealth() == 3, "主目标与附近动物应各承受一次完整近战伤害。");
        helper.assertTrue(
                primary.getRemainingFireTicks() == FireJetProcess.FIRE_TICKS
                        && bystander.getRemainingFireTicks() == FireJetProcess.FIRE_TICKS,
                "直接命中与范围内的生物均应被点燃。");
        helper.assertTrue(
                enemy.getHealth() == 10.5F
                        && enemy.getLastDamageSource() != null
                        && enemy.getLastDamageSource().is(DamageTypes.PLAYER_ATTACK)
                        && enemy.getLastDamageSource().getEntity() == player,
                "抗火的僵尸仍应承受计入亡灵杀手附魔的近战伤害。");
        helper.assertTrue(immune.getHealth() == 13 && !immune.isOnFire(), "烈焰人免疫点燃，仍应承受近战伤害。");
        helper.assertTrue(recovering.getHealth() == 2 && recovering.isOnFire(), "受击冷却阻止伤害时仍应独立判定点燃。");
        helper.assertTrue(!player.isOnFire() && !beyond.isOnFire() && beyond.getHealth() == 10, "施放者与触及范围外的生物均不受火环影响。");
        helper.assertTrue(axe.getDamageValue() == 2, "高塔斧一次近战应消耗两点耐久，火环不得重复扣除耐久。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void fireJetEmptySwingKeepsMeleeCriticalDamage(GameTestHelper helper) {
        var sword = Experiment036.ITEM.toStack();
        sword.enchant(
                helper.getLevel()
                        .registryAccess()
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.SHARPNESS),
                3);
        var player = new Fighter(helper, sword, TowerRune.ENCASED_FIRE_JET);
        player.fallDistance = 1;
        player.setOnGround(false);
        var target = helper.spawn(EntityType.ZOMBIE, 7, 1, 3);
        target.getAttribute(Attributes.ARMOR).setBaseValue(0);
        target.igniteForTicks(FireJetProcess.FIRE_TICKS + 40);
        UpgradeCombat.swing(player);
        helper.assertTrue(target.getHealth() == 7.5F, "空挥火环应对七点基础伤害应用暴击，再加两点锋利伤害。");
        helper.assertTrue(target.getRemainingFireTicks() == FireJetProcess.FIRE_TICKS + 40, "范围点燃不得缩短已有的燃烧时间。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void fireReactRingOccursOnlyOnTheThreeWarmupPulses(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(8, 1, 2))));
        var book = Experiment043.ITEM.toStack();
        var enchantments = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        book.enchant(enchantments.getHolderOrThrow(EnchantableWeaponItem.FIRE_REACT), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        var process = FireJetProcess.detached(helper.getLevel(), player);
        for (int tick = 20; tick <= 80; tick += 20) {
            var enemy = helper.spawn(EntityType.ZOMBIE, 6, 1, 2);
            enemy.getAttribute(Attributes.ARMOR).setBaseValue(0);
            for (int elapsed = 1; elapsed < 20; elapsed++) process.tick();
            helper.assertTrue(enemy.getHealth() == 20, "预热间隔内不得额外触发炽焰反制。");
            process.tick();
            helper.assertTrue(
                    process.age() == tick && !enemy.isOnFire() && enemy.getHealth() == (tick < 80 ? 16 : 20),
                    "炽焰反制二级只应在第 20、40、60 刻各造成 4 点火焰伤害。");
            enemy.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void smokeSweepsOnlyBurstOnce(GameTestHelper helper) {
        var player = new Fighter(helper, Experiment036.ITEM.toStack(), TowerRune.ENCASED_SMOKER);
        player.setOnGround(true);
        player.setSpeed(0.1F);
        var primary = helper.spawn(EntityType.PIG, 8, 2, 4);
        var secondary = helper.spawn(EntityType.PIG, 9, 2, 4);
        var packets = UpgradePacketProbe.capture(player, () -> player.attack(primary));
        helper.assertTrue(primary.getHealth() == 3 && secondary.getHealth() == 9, "烟雾符文应保留原版横扫伤害。");
        helper.assertTrue(
                primary.hasEffect(EffectRegistry.SMOKE) && secondary.hasEffect(EffectRegistry.SMOKE),
                "烟雾应覆盖横扫涉及的多个目标。");
        helper.assertTrue(
                packets.stream()
                                .filter(packet -> packet instanceof ClientboundLevelParticlesPacket particle
                                        && particle.getParticle() == TFParticleType.HUGE_SMOKE.get())
                                .count()
                        == 1,
                "一次横扫应只在主目标处产生一团烟雾。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void smokeWeakensAndScattersProjectiles(GameTestHelper helper) {
        var player = new Fighter(helper, new ItemStack(Experiment041.ITEM.get()), TowerRune.ENCASED_SMOKER);
        var hit = helper.spawn(EntityType.PIG, 8, 2, 4);
        var shooter = helper.spawn(EntityType.ZOMBIE, 9, 1, 4);
        shooter.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(9.0);
        player.attack(hit);
        var smoke = shooter.getEffect(EffectRegistry.SMOKE);
        helper.assertTrue(
                smoke != null && smoke.getDuration() == 100 && hit.hasEffect(EffectRegistry.SMOKE),
                "five-second cloud");
        helper.assertTrue(
                shooter.getAttributeValue(Attributes.ATTACK_DAMAGE) == 5 && !player.hasEffect(EffectRegistry.SMOKE),
                "weakness");
        shooter.setNoAi(false);
        shooter.getRandom().setSeed(27);
        double previousX = shooter.getX() + 20;
        shooter.getMoveControl().setWantedPosition(previousX, shooter.getY(), shooter.getZ(), 1);
        var effect = EffectRegistry.SMOKE.value();
        helper.assertTrue(
                effect.shouldApplyEffectTickThisTick(100, 0) && !effect.shouldApplyEffectTickThisTick(99, 0),
                "烟雾应每十刻干扰一次移动选点。");
        effect.applyEffectTick(shooter, 0);
        helper.assertTrue(
                shooter.getNavigation().getPath() != null
                        || shooter.getMoveControl().getWantedX() != previousX,
                "烟雾应为生物选取新的移动目标。");
        var arrow = new Arrow(helper.getLevel(), shooter, new ItemStack(Items.ARROW), null);
        arrow.setDeltaMovement(0, 0, 2);
        arrow.getRandom().setSeed(11);
        Vec3 previous = arrow.getMovementToShoot(0, 0, 2, 1, 48).normalize();
        arrow.getRandom().setSeed(11);
        helper.getLevel().addFreshEntity(arrow);
        Vec3 scattered = arrow.getDeltaMovement();
        helper.assertTrue(
                scattered.horizontalDistanceSqr() > 0
                        && scattered.normalize().z < previous.z
                        && Math.abs(scattered.length() - 2.0) < 0.001,
                "the direction must change without a speed penalty");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void silencePreservesAmmunitionAndInterruptsCharge(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "ddt_archer"));
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(5, 2, 5))));
        var hand = InteractionHand.MAIN_HAND;
        var trident = new ItemStack(Items.TRIDENT);
        player.setItemInHand(hand, trident);
        player.gameMode.useItem(player, level, trident, hand);
        helper.assertTrue(player.isUsingItem(), "三叉戟应能正常蓄力。");
        UpgradeCombat.silence(player);
        helper.assertFalse(player.isUsingItem(), "沉默应中止正在进行的蓄力。");
        player.releaseUsingItem();
        helper.assertTrue(player.getMainHandItem() == trident && trident.getDamageValue() == 0, "中止投掷后应保留三叉戟及其耐久。");

        var bow = new ItemStack(Items.BOW);
        var arrows = new ItemStack(Items.ARROW, 3);
        player.setItemInHand(InteractionHand.OFF_HAND, arrows);
        player.setItemInHand(hand, bow);
        bow.releaseUsing(level, player, bow.getUseDuration(player) - 20);
        helper.assertTrue(arrows.getCount() == 3 && bow.getDamageValue() == 0, "沉默时放箭不得消耗箭矢或耐久。");

        var crossbow = new ItemStack(Items.CROSSBOW);
        var charge = ChargedProjectiles.of(new ItemStack(Items.ARROW));
        crossbow.set(DataComponents.CHARGED_PROJECTILES, charge);
        var snowballs = new ItemStack(Items.SNOWBALL, 4);
        for (var weapon : List.of(bow, trident, crossbow, snowballs, Experiment043.ITEM.toStack())) {
            player.setItemInHand(hand, weapon);
            helper.assertTrue(
                    player.gameMode.useItem(player, level, weapon, hand) == InteractionResult.FAIL,
                    "沉默时不应允许右键发射或开始蓄力。");
        }
        helper.assertTrue(
                crossbow.get(DataComponents.CHARGED_PROJECTILES) == charge && snowballs.getCount() == 4,
                "沉默应保留已装填的弩箭和投掷物。");
        var food = new ItemStack(Items.GOLDEN_APPLE);
        player.setItemInHand(hand, food);
        player.gameMode.useItem(player, level, food, hand);
        helper.assertTrue(player.isUsingItem(), "沉默不应妨碍进食。");
        player.stopUsingItem();
        player.removeEffect(EffectRegistry.SILENCE);
        player.setItemInHand(hand, bow);
        bow.releaseUsing(level, player, bow.getUseDuration(player) - 20);
        helper.assertTrue(arrows.getCount() == 2 && bow.getDamageValue() == 1, "解除沉默后应能正常射箭。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void silenceAllowsRestoredFlyingArrow(GameTestHelper helper) {
        var level = helper.getLevel();
        var shooter = helper.spawn(EntityType.SKELETON, 5, 3, 3);
        var target = helper.spawn(EntityType.PIG, 5, 3, 10);
        var original = new Arrow(level, shooter, new ItemStack(Items.ARROW), null);
        original.setPos(target.getX(), target.getY(0.5), target.getZ() - 3.5);
        original.setDeltaMovement(0, 0, 2);
        helper.assertTrue(level.addFreshEntity(original), "箭矢应当正常发射。");
        original.tick();
        UpgradeCombat.silence(shooter);
        var restored = new Arrow(EntityType.ARROW, level);
        restored.restoreFrom(original);
        original.discard();
        helper.assertTrue(restored.tickCount == 0 && restored.getOwner() == shooter, "重建射弹应保留原发射者。");
        helper.assertTrue(level.addFreshEntity(restored), "重建已发射的箭矢不属于再次发射。");
        restored.tick();
        helper.assertTrue(target.getHealth() < target.getMaxHealth(), "重建后的箭矢仍应造成伤害。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void silenceStopsNewAttacksButPreservesFlyingArrows(GameTestHelper helper) {
        var player = new Fighter(helper, new ItemStack(Experiment036.ITEM.get()), TowerRune.EXPERIMENT_065);
        var attacker = helper.spawn(EntityType.ZOMBIE, 8, 1, 4);
        var victim = helper.spawn(EntityType.PIG, 6, 1, 8);
        var level = helper.getLevel();
        var arrow = new Arrow(level, attacker, new ItemStack(Items.ARROW), null);
        arrow.setPos(victim.getX(), victim.getY(0.5), victim.getZ() - 1.5);
        arrow.setDeltaMovement(0, 0, 2);
        helper.assertTrue(level.addFreshEntity(arrow), "沉默前应能发射箭矢。");
        player.attack(attacker);
        var silence = attacker.getEffect(EffectRegistry.SILENCE);
        helper.assertTrue(silence != null && silence.getDuration() == 180, "沉默应持续九秒。");
        helper.assertFalse(victim.hurt(attacker.damageSources().mobAttack(attacker), 2), "沉默期间不得造成近战伤害。");
        var next = new Arrow(level, attacker, new ItemStack(Items.ARROW), null);
        helper.assertFalse(level.addFreshEntity(next), "沉默期间不得发射新箭。");
        helper.assertTrue(level.getEntity(next.getUUID()) == null, "被阻止的箭矢不得出现在世界中。");
        arrow.tick();
        helper.assertTrue(
                victim.getHealth() < victim.getMaxHealth()
                        && victim.getLastDamageSource() != null
                        && victim.getLastDamageSource().getDirectEntity() == arrow,
                "沉默前发射的箭矢仍应命中并造成伤害。");
        attacker.removeEffect(EffectRegistry.SILENCE);
        helper.assertTrue(
                level.addFreshEntity(new Arrow(level, attacker, new ItemStack(Items.ARROW), null)), "沉默解除后应恢复射击。");
        victim.invulnerableTime = 0;
        helper.assertTrue(victim.hurt(attacker.damageSources().mobAttack(attacker), 2), "沉默解除后应恢复近战伤害。");
        helper.succeed();
    }
}
