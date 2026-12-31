package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.experiment.block.entity.ArmorBarrierBlockEntity;
import com.dawnduskterminal.modules.experiment.content.Experiment047;
import com.dawnduskterminal.modules.experiment.content.Experiment048;
import com.dawnduskterminal.modules.experiment.content.Experiment049;
import com.dawnduskterminal.modules.experiment.content.Experiment050;
import com.dawnduskterminal.modules.experiment.upgrade.ArmorUpgrades;
import com.dawnduskterminal.modules.experiment.upgrade.TemporaryBuilder;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeSlot;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.modules.terrain.content.TowerRunes;
import com.dawnduskterminal.registry.EffectRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.block.TranslucentBuiltBlock;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFSounds;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class ArmorUpgradeTests {
    private static final BlockPos CENTER = new BlockPos(7, 4, 7);

    private record BlockSound(SoundEvent sound, float volume, float pitch) {}

    private static Player wearer(GameTestHelper helper, TowerRune... runes) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(CENTER)));
        var armor = new ItemStack[] {
            new ItemStack(Experiment050.ITEM.get()),
            new ItemStack(Experiment049.ITEM.get()),
            new ItemStack(Experiment048.ITEM.get()),
            new ItemStack(Experiment047.ITEM.get())
        };
        var slots =
                new EquipmentSlot[] {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
        for (int i = 0; i < runes.length; i++) {
            helper.assertTrue(UpgradeSlot.install(armor[i], new ItemStack(TowerRunes.block(runes[i]))), "护甲应能安装指定符文。");
            player.setItemSlot(slots[i], armor[i]);
        }
        return player;
    }

    @GameTest(template = "ddt_empty")
    public static void bothAntibuilderTypesStackAdditively(GameTestHelper helper) {
        Player player = wearer(helper, TowerRune.ANTIBUILDER, TowerRune.ANTIBUILDER_TYPE2, TowerRune.ANTIBUILDER);
        player.hurt(player.damageSources().generic(), 10);
        helper.assertTrue(Math.abs(player.getHealth() - 12.4F) < 0.001F, "两枚一型与一枚二型应合计减伤 24%。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void reappearingRequiresArmorDamageAndConcealsEquipment(GameTestHelper helper) {
        TowerRune rune = TowerRune.REAPPEARING_BLOCK;
        var player = wearer(helper, rune, rune, rune, rune);
        var attacker = helper.spawn(EntityType.ZOMBIE, 9, 4, 7);
        attacker.setTarget(player);
        var direct = player.damageSources().mobAttack(attacker);
        player.getRandom().setSeed(18L);
        player.hurt(player.damageSources().fall(), 2);
        helper.assertFalse(ArmorUpgrades.isHidden(player), "跌落伤害不应触发重现。");
        // 两个种子分别令 nextInt(100) 返回 32 与 31，检验四件护甲的判定边界。
        player.invulnerableTime = 0;
        player.getRandom().setSeed(31L);
        player.hurt(direct, 2);
        helper.assertFalse(ArmorUpgrades.isHidden(player), "四件重现护甲的隐身概率不得超过 32%。");
        float health = player.getHealth();
        player.invulnerableTime = 0;
        player.getRandom().setSeed(117L);
        player.hurt(direct, 2);
        helper.assertTrue(player.getHealth() < health, "触发重现的攻击仍应造成伤害。");
        helper.assertTrue(ArmorUpgrades.isHidden(player) && player.isInvisible(), "受伤后应同时隐藏玩家与装备。");
        helper.assertTrue(
                attacker.getTarget() == null && player.getVisibilityPercent(attacker) == 0, "隐身后敌怪应失去目标，装备不应使目标暴露。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void reappearingKeepsDamageAndAntibuilderReduction(GameTestHelper helper) {
        var player = wearer(helper, TowerRune.REAPPEARING_BLOCK, TowerRune.ANTIBUILDER_TYPE2);
        var control = wearer(helper, TowerRune.E_115_REGENERATOR, TowerRune.ANTIBUILDER_TYPE2);
        var attack = player.damageSources().playerAttack(helper.makeMockPlayer(GameType.SURVIVAL));
        control.hurt(attack, 5);
        float loss = control.getMaxHealth() - control.getHealth();
        helper.assertTrue(loss > 0 && loss < 5, "反建二型应减免部分伤害。");
        player.getRandom().setSeed(41L);
        float health = player.getHealth();
        player.hurt(attack, 5);
        helper.assertTrue(ArmorUpgrades.isHidden(player), "重现应与反建二型同时生效。");
        helper.assertTrue(Math.abs(health - player.getHealth() - loss) < 0.001F, "触发重现的伤害应按原有减伤结算。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void reappearingPlaysDisappearanceWarningAndReturn(GameTestHelper helper) {
        var player = wearer(helper, TowerRune.REAPPEARING_BLOCK);
        var attack = player.damageSources().mobAttack(helper.spawn(EntityType.ZOMBIE, 9, 4, 7));
        var sounds = new ArrayList<BlockSound>();
        var times = new ArrayList<Long>();
        long start = helper.getLevel().getGameTime();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getLevel() != player.level()
                    || event.getSource() != SoundSource.BLOCKS
                    || event.getSound() == null
                    || !BlockPos.containing(event.getPosition()).equals(player.blockPosition())) return;
            var sound = event.getSound().value();
            if (sound != TFSounds.REAPPEAR_BLOCK.get() && sound != TFSounds.REAPPEAR_POOF.get()) return;
            sounds.add(new BlockSound(sound, event.getNewVolume(), event.getNewPitch()));
            times.add(player.level().getGameTime() - start);
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listener);
        player.getRandom().setSeed(41L);
        player.hurt(attack, 1);
        // 模拟玩家未加入世界，每刻主动执行护甲逻辑。
        helper.onEachTick(() -> ArmorUpgrades.tick(new PlayerTickEvent.Post(player)));
        helper.runAfterDelay(42, () -> {
            NeoForge.EVENT_BUS.unregister(listener);
            var poof = new BlockSound(TFSounds.REAPPEAR_POOF.get(), 0.3F, 0.5F);
            var back = new BlockSound(TFSounds.REAPPEAR_BLOCK.get(), 0.3F, 0.3F);
            helper.assertTrue(
                    sounds.equals(List.of(poof, poof, back)) && times.equals(List.of(0L, 25L, 40L)),
                    "重现护甲应在消失、预告及恢复时按原音调发声。" + times + sounds);
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty")
    public static void reappearingConcealsEquipmentForTwoSeconds(GameTestHelper helper) {
        var player = wearer(helper, TowerRune.REAPPEARING_BLOCK);
        var attacker = helper.spawn(EntityType.ZOMBIE, 9, 4, 7);
        var attack = player.damageSources().mobAttack(attacker);
        var arrow = player.damageSources().arrow(new Arrow(EntityType.ARROW, helper.getLevel()), attacker);
        long now = player.level().getGameTime();
        // 两个种子分别令 nextInt(100) 返回 8 与 7。
        player.getRandom().setSeed(2L);
        player.hurt(attack, 1);
        helper.assertFalse(ArmorUpgrades.isHidden(player), "单件重现护甲的隐身概率不得超过 8%。");
        player.invulnerableTime = 0;
        player.getRandom().setSeed(41L);
        player.hurt(attack, 1);
        helper.assertTrue(
                ArmorUpgrades.isHidden(player) && player.getData(Experiment047.HIDDEN_UNTIL) == now + 40,
                "重现触发后，隐身与装备隐藏均应持续 40 刻。");
        float health = player.getHealth();
        helper.runAfterDelay(38, () -> {
            helper.assertTrue(ArmorUpgrades.isHidden(player), "重现预告期间仍应隐藏装备。");
            player.invulnerableTime = 0;
            player.getRandom().setSeed(41L);
            helper.assertFalse(player.hurt(attack, 5), "隐身期间应免受后续的近战伤害。");
            helper.assertFalse(player.hurt(arrow, 5), "隐身期间应免受射弹伤害。");
            helper.assertTrue(
                    player.getHealth() == health && player.getData(Experiment047.HIDDEN_UNTIL) == now + 40,
                    "隐身期间的伤害不得扣除生命值或延长重现时限。");
        });
        helper.runAfterDelay(42, () -> {
            ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
            helper.assertFalse(player.hasData(Experiment047.HIDDEN_UNTIL), "隐身到期后应恢复装备显示。");
            player.getRandom().setSeed(2L);
            player.hurt(attack, 2);
            helper.assertTrue(player.getHealth() < health, "重现到期后应恢复承伤。");
            helper.succeed();
        });
    }

    private static void triggerReappearing(GameTestHelper helper, Player player, DamageSource attack) {
        player.invulnerableTime = 0;
        player.getRandom().setSeed(41L);
        player.hurt(attack, 1);
        helper.assertTrue(ArmorUpgrades.isHidden(player), "受击后应触发重现。");
        player.invulnerableTime = 0;
    }

    @GameTest(template = "ddt_empty")
    public static void environmentalDamageBreaksReappearing(GameTestHelper helper) {
        var player = wearer(helper, TowerRune.REAPPEARING_BLOCK);
        var attack = player.damageSources().mobAttack(helper.spawn(EntityType.ZOMBIE, 9, 4, 7));
        for (var source : new DamageSource[] {
            player.damageSources().fall(), player.damageSources().cactus()
        }) {
            triggerReappearing(helper, player, attack);
            float health = player.getHealth();
            player.getRandom().setSeed(41L);
            player.hurt(source, 2);
            helper.assertTrue(player.getHealth() < health, "环境伤害应正常扣除生命值。");
            helper.assertFalse(ArmorUpgrades.isHidden(player), "环境伤害应解除隐身，同一次伤害不得再次触发重现。");
            helper.assertFalse(player.isInvisible(), "受环境伤害后玩家应恢复可见。");
            helper.assertFalse(player.isInvulnerableTo(attack), "解除隐身后应立即恢复承伤。");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void attackingBreaksOnlyReappearing(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = wearer(helper, TowerRune.REAPPEARING_BLOCK);
        var zombie = helper.spawn(EntityType.ZOMBIE, 9, 4, 7);
        var attack = player.damageSources().mobAttack(zombie);
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 600));
        helper.assertFalse(player.isInvulnerableTo(attack), "普通隐身药水不得免除敌人的攻击。");
        triggerReappearing(helper, player, attack);
        var healing = new ThrownPotion(level, player);
        healing.setItem(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.HEALING));
        helper.assertTrue(level.addFreshEntity(healing), "治疗药水应成功投出。");
        helper.assertTrue(ArmorUpgrades.isHidden(player), "投掷治疗药水不属于主动攻击。");
        healing.discard();
        player.attack(zombie);
        helper.assertFalse(ArmorUpgrades.isHidden(player), "主动近战攻击应解除重现。");
        for (var shot : new AbstractArrow[] {
            new Arrow(level, player, new ItemStack(Items.ARROW), null),
            new ThrownTrident(level, player, new ItemStack(Items.TRIDENT))
        }) {
            triggerReappearing(helper, player, attack);
            shot.setDeltaMovement(0, 0, 2);
            helper.assertTrue(level.addFreshEntity(shot), "射弹应成功发射。");
            helper.assertFalse(ArmorUpgrades.isHidden(player), "箭矢与三叉戟应在发射时立即解除重现。");
            shot.discard();
        }
        var effect = player.getEffect(MobEffects.INVISIBILITY);
        helper.assertTrue(effect != null && effect.getDuration() == 600, "解除重现应保留原有隐身药水及其时长。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void staleInvisibilityDoesNotHideEquipment(GameTestHelper helper) {
        Player player = wearer(helper);
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 600));
        long now = player.level().getGameTime();
        for (long stale : new long[] {now, now + 600}) {
            player.setData(Experiment047.HIDDEN_UNTIL, stale);
            helper.assertFalse(ArmorUpgrades.isHidden(player), "已过期或超出有效时长的隐身标志不得隐藏装备。");
            ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
            helper.assertFalse(player.hasData(Experiment047.HIDDEN_UNTIL), "服务端应移除失效标志。");
            helper.assertTrue(player.hasEffect(MobEffects.INVISIBILITY), "移除标志不得缩短原有隐身药水的时长。");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void builderBootsCatchFallAndContinueBridge(GameTestHelper helper) {
        var player = wearer(helper, TowerRune.CARMINITE_BUILDER);
        var level = helper.getLevel();
        var support = player.blockPosition().below();
        player.setPos(player.position().add(0, 0.625, 0));
        player.setOnGround(false);
        player.setDeltaMovement(0, -1, 0);
        ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
        helper.assertTrue(level.isEmptyBlock(support), "在空中未按下潜行键时不应垫脚。");

        player.setShiftKeyDown(true);
        player.getAbilities().flying = true;
        ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
        helper.assertTrue(level.isEmptyBlock(support), "飞行时按潜行键下降不应触发建造。");
        player.getAbilities().flying = false;
        player.startFallFlying();
        ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
        helper.assertTrue(level.isEmptyBlock(support), "使用鞘翅滑翔时不应触发建造。");
        player.stopFallFlying();

        var placed = new ArrayList<BlockPos>();
        Consumer<BlockEvent.EntityPlaceEvent> observe = event -> {
            if (event.getEntity() == player) placed.add(event.getPos().immutable());
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, observe);
        try {
            ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
            ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
        } finally {
            NeoForge.EVENT_BUS.unregister(observe);
        }
        helper.assertTrue(placed.equals(List.of(support)), "持续按住潜行键时应在正下方建造一次。");
        helper.assertTrue(level.getBlockState(support).is(TFBlocks.BUILT_BLOCK.get()), "脚下应生成临时建造方块。");
        player.move(MoverType.SELF, player.getDeltaMovement());
        helper.assertTrue(player.onGround() && player.getOnPos().equals(support), "下落中的玩家应能站在新建的方块上。");
        ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
        helper.assertTrue(level.isEmptyBlock(support.above()), "落地后继续潜行不得向上堆叠方块。");
        player.setShiftKeyDown(false);
        player.setDeltaMovement(0.3, -0.08, 0);
        player.move(MoverType.SELF, player.getDeltaMovement());
        ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
        helper.assertTrue(level.getBlockState(support.east()).is(TFBlocks.BUILT_BLOCK.get()), "落地后行至边缘应继续搭桥。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 125)
    public static void builderBootsStartCrouchingThenContinueWalking(GameTestHelper helper) {
        Player player = wearer(helper, TowerRune.CARMINITE_BUILDER);
        BlockPos base = helper.absolutePos(CENTER).below();
        helper.getLevel().setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
        player.setPos(Vec3.atBottomCenterOf(base.above()).add(0.3, 0, 0));
        player.setOnGround(true);
        player.setDeltaMovement(0.1, 0, 0);
        ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
        helper.assertTrue(helper.getLevel().isEmptyBlock(base.east()), "在普通方块上行走时不应自动搭桥。");
        player.setShiftKeyDown(true);
        ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
        helper.assertTrue(
                helper.getLevel().getBlockState(base.east()).is(TFBlocks.BUILT_BLOCK.get()), "潜行至边缘应放置首个临时构建方块。");
        var level = helper.getLevel();
        helper.runAfterDelay(12, () -> {
            player.setPos(player.position().add(1, 0, 0));
            player.setOnGround(true);
            player.setShiftKeyDown(false);
            ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
            helper.assertTrue(level.getBlockState(base.east(2)).is(TFBlocks.BUILT_BLOCK.get()), "在构建方块上行走时无需潜行。");
        });
        helper.runAfterDelay(
                72,
                () -> helper.assertFalse(
                        level.getBlockState(base.east()).getValue(TranslucentBuiltBlock.ACTIVE), "连续施工应延后首格的回收。"));
        helper.runAfterDelay(
                78,
                () -> helper.assertTrue(
                        level.getBlockState(base.east()).getValue(TranslucentBuiltBlock.ACTIVE)
                                && !level.getBlockState(base.east(2)).getValue(TranslucentBuiltBlock.ACTIVE),
                        "停工超时后应从搭桥起点开始回收。"));
        helper.runAfterDelay(
                88,
                () -> helper.assertTrue(
                        level.isEmptyBlock(base.east())
                                && level.getBlockState(base.east(2)).getValue(TranslucentBuiltBlock.ACTIVE),
                        "首格消失后应向相邻构建方块传播回收信号。"));
        helper.runAfterDelay(99, () -> {
            helper.assertTrue(level.isEmptyBlock(base.east(2)), "桥面应逐格消失。");
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty")
    public static void continuousBridgePlaysOneBuilderCycle(GameTestHelper helper) {
        var player = wearer(helper, TowerRune.CARMINITE_BUILDER);
        var boots = player.getItemBySlot(EquipmentSlot.FEET);
        var level = helper.getLevel();
        var start = player.blockPosition().below();
        var sounds = new ArrayList<BlockSound>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getLevel() != level || event.getSound() == null || event.getSource() != SoundSource.BLOCKS)
                return;
            var pos = BlockPos.containing(event.getPosition());
            if (pos.equals(start) || pos.equals(start.east())) {
                sounds.add(new BlockSound(event.getSound().value(), event.getNewVolume(), event.getNewPitch()));
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listener);
        TemporaryBuilder.place(player, start, Direction.UP, boots);
        helper.runAfterDelay(5, () -> TemporaryBuilder.place(player, start.east(), Direction.UP, boots));
        helper.runAfterDelay(94, () -> {
            NeoForge.EVENT_BUS.unregister(listener);
            var on = new BlockSound(TFSounds.BUILDER_ON.get(), 0.3F, 0.6F);
            var create = new BlockSound(TFSounds.BUILDER_CREATE.get(), 0.75F, 1.2F);
            var off = new BlockSound(TFSounds.BUILDER_OFF.get(), 0.3F, 0.6F);
            var activate = new BlockSound(TFSounds.BUILDER_REPLACE.get(), 0.3F, 0.6F);
            var remove = new BlockSound(TFSounds.BUILDER_REPLACE.get(), 0.3F, 0.5F);
            helper.assertTrue(
                    sounds.equals(List.of(on, create, create, off, activate, remove, activate, remove)),
                    "连续建造期间只应启停一次，两格桥面均应依次播放建造、激活和消失音效。" + sounds);
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty")
    public static void interruptedBridgeReclaimsBothEnds(GameTestHelper helper) {
        var player = wearer(helper, TowerRune.CARMINITE_BUILDER);
        var level = helper.getLevel();
        var start = player.blockPosition().below();
        for (int i = 0; i < 3; i++) {
            helper.assertTrue(
                    TemporaryBuilder.place(
                            player, start.east(i), Direction.UP, player.getItemBySlot(EquipmentSlot.FEET)),
                    "建造靴应能放置相连的桥面。");
        }
        level.setBlockAndUpdate(start.east(), Blocks.STONE.defaultBlockState());
        helper.runAfterDelay(88, () -> {
            helper.assertTrue(level.isEmptyBlock(start) && level.isEmptyBlock(start.east(2)), "断桥后两段桥面均应回收。");
            helper.assertTrue(level.getBlockState(start.east()).is(Blocks.STONE), "回收不应改变后来放置的方块。");
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty")
    public static void temporaryBarrierOnlyAdmitsOwner(GameTestHelper helper) {
        var player = wearer(helper, TowerRune.TOWERDEV_BUILDER_TYPE2);
        var attacker = helper.spawn(EntityType.ZOMBIE, 9, 4, 7);
        var level = helper.getLevel();
        BlockPos feet = player.blockPosition();
        player.hurt(player.damageSources().fall(), 2);
        helper.assertTrue(level.isEmptyBlock(feet), "无视护甲的伤害不应触发屏障。");
        player.invulnerableTime = 0;
        var owned = new ArrayList<BlockPos>();
        Consumer<BlockEvent.EntityPlaceEvent> observe = event -> {
            if (event.getEntity() == player
                    && level.getBlockEntity(event.getPos()) instanceof ArmorBarrierBlockEntity barrier
                    && barrier.belongsTo(player)) {
                owned.add(event.getPos().immutable());
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, observe);
        try {
            player.hurt(player.damageSources().mobAttack(attacker), 2);
        } finally {
            NeoForge.EVENT_BUS.unregister(observe);
        }
        helper.assertTrue(owned.contains(feet) && owned.contains(feet.above()), "放置事件触发时屏障必须已经识别所有者。");
        var other = helper.makeMockPlayer(GameType.SURVIVAL);
        var arrow = new Arrow(EntityType.ARROW, level);
        arrow.setOwner(attacker);
        for (BlockPos pos : new BlockPos[] {feet, feet.above()}) {
            var state = level.getBlockState(pos);
            helper.assertTrue(state.is(Experiment047.BARRIER), "屏障应覆盖穿戴者占据的方格。");
            helper.assertTrue(
                    state.getCollisionShape(level, pos, CollisionContext.of(player))
                            .isEmpty(),
                    "所有者应能穿过屏障。");
            helper.assertFalse(
                    state.getCollisionShape(level, pos, CollisionContext.of(other))
                            .isEmpty(),
                    "屏障应阻挡其他玩家。");
            helper.assertFalse(
                    state.getCollisionShape(level, pos, CollisionContext.of(arrow))
                            .isEmpty(),
                    "屏障应阻挡敌怪的箭矢。");
            var copy = new ArmorBarrierBlockEntity(pos, state);
            copy.loadCustomOnly(level.getBlockEntity(pos).getUpdateTag(level.registryAccess()), level.registryAccess());
            helper.assertTrue(copy.belongsTo(player), "客户端更新应保留屏障的所有者。");
        }
        helper.runAfterDelay(
                62,
                () -> helper.assertFalse(
                        level.getBlockState(feet).getValue(TranslucentBuiltBlock.ACTIVE), "建造器超时后的四刻延迟内不应提前点亮屏障。"));
        helper.runAfterDelay(
                67,
                () -> helper.assertTrue(
                        level.getBlockState(feet).getValue(TranslucentBuiltBlock.ACTIVE), "屏障消失前应有十刻的激活阶段。"));
        helper.runAfterDelay(76, () -> {
            helper.assertTrue(level.isEmptyBlock(feet) && level.isEmptyBlock(feet.above()), "临时屏障应自行消失。");
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty")
    public static void regeneratorUsesTheMachineRateAndOneSlice(GameTestHelper helper) {
        var player = wearer(helper, TowerRune.E_115_REGENERATOR);
        player.getFoodData().setFoodLevel(10);
        player.getFoodData().setSaturation(0);
        // 两个种子分别令 nextInt(4096) 返回 3 与 2。
        player.getRandom().setSeed(5212L);
        ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
        helper.assertTrue(player.getFoodData().getFoodLevel() == 10, "产出概率不得超过每刻 3/4096。");
        player.getRandom().setSeed(5186L);
        var played = new ArrayList<PlayLevelSoundEvent.AtPosition>();
        Consumer<PlayLevelSoundEvent.AtPosition> listen = played::add;
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listen);
        try {
            ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
        } finally {
            NeoForge.EVENT_BUS.unregister(listen);
        }
        helper.assertTrue(played.size() == 1, "食用一片 115 应仅播放一次进食音效。");
        var eat = played.getFirst();
        helper.assertTrue(
                eat.getSound() != null
                        && eat.getSound().value() == SoundEvents.GENERIC_EAT
                        && eat.getSource() == SoundSource.PLAYERS
                        && eat.getNewVolume() == 0.5F
                        && eat.getNewPitch() >= 0.9F
                        && eat.getNewPitch() <= 1.0F,
                "再生符文的进食音效应与暮色森林的 115 方块一致。");
        helper.assertTrue(
                player.getFoodData().getFoodLevel() == 14
                        && player.getFoodData().getSaturationLevel() == 2.4F,
                "再生符文应立即补充一片 115 的饥饿值与饱和度。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void silenceUsesProjectileOwner(GameTestHelper helper) {
        var player = wearer(helper, TowerRune.EXPERIMENT_065);
        var shooter = helper.spawn(EntityType.SKELETON, 9, 4, 7);
        var arrow = new Arrow(EntityType.ARROW, helper.getLevel());
        arrow.setOwner(shooter);
        arrow.setPos(shooter.getEyePosition());
        helper.assertTrue(helper.getLevel().addFreshEntity(arrow), "护甲反击前应当可以发射。");
        var source = player.damageSources().arrow(arrow, shooter);
        player.getRandom().setSeed(45L);
        ArmorUpgrades.afterDamage(new LivingDamageEvent.Post(player, new DamageContainer(source, 1)));
        var effect = shooter.getEffect(EffectRegistry.SILENCE);
        helper.assertTrue(effect != null && effect.getDuration() == 180, "065 应使射弹的发射者沉默九秒。");
        helper.assertTrue(player.hurt(source, 1), "护甲反击不能消除已发射箭矢的伤害。");
        var next = new Arrow(EntityType.ARROW, helper.getLevel());
        next.setOwner(shooter);
        next.setPos(shooter.getEyePosition());
        helper.assertFalse(helper.getLevel().addFreshEntity(next), "被护甲沉默后不得再次发射。");
        helper.succeed();
    }

    @GameTest(template = "ddt_large")
    public static void instantBlastConsumesOnlyOneRune(GameTestHelper helper) {
        checkArmorBlast(helper, GameType.SURVIVAL, 1);
    }

    @GameTest(template = "ddt_large")
    public static void creativeArmorBlastKeepsRunes(GameTestHelper helper) {
        checkArmorBlast(helper, GameType.CREATIVE, 2);
    }

    private static void checkArmorBlast(GameTestHelper helper, GameType mode, int remaining) {
        var player = wearer(helper, TowerRune.EXPERIMENT_052, TowerRune.EXPERIMENT_052);
        mode.updatePlayerAbilities(player.getAbilities());
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(16, 16, 16))));
        var target = helper.spawn(EntityType.PIG, 17, 16, 16);
        player.getRandom().setSeed(54L);
        ArmorUpgrades.afterDamage(new LivingDamageEvent.Post(
                player, new DamageContainer(player.damageSources().generic(), 1)));
        var damage = target.getLastDamageSource();
        helper.assertTrue(
                damage != null && damage.is(DamageTypeTags.IS_EXPLOSION) && damage.getEntity() == player,
                "052 应立即引爆并保留穿戴者作为伤害来源。");
        int count = 0;
        for (ItemStack armor : player.getArmorSlots()) {
            if (UpgradeSlot.get(armor) == TowerRune.EXPERIMENT_052) {
                count++;
            }
        }
        helper.assertTrue(count == remaining, "护甲引爆后，创造模式应保留全部符文，生存模式应消耗一枚。");
        helper.succeed();
    }

    private ArmorUpgradeTests() {}
}
