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
import com.dawnduskterminal.registry.ModEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.block.TranslucentBuiltBlock;
import twilightforest.block.VanishingBlock;
import twilightforest.init.TFBlocks;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class ArmorUpgradeTests {
    private static final BlockPos CENTER = new BlockPos(7, 4, 7);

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
        var direct = new DamageContainer(player.damageSources().mobAttack(attacker), 2);
        var bypass = new LivingIncomingDamageEvent(
                player, new DamageContainer(player.damageSources().fall(), 2));
        player.getRandom().setSeed(0L);
        ArmorUpgrades.onIncomingDamage(bypass);
        helper.assertFalse(bypass.isCanceled(), "跌落伤害不应触发重现。");
        // 两个种子分别令 nextInt(10) 返回 4 与 3，检验四件护甲的判定边界。
        player.getRandom().setSeed(3L);
        var miss = new LivingIncomingDamageEvent(player, direct);
        ArmorUpgrades.onIncomingDamage(miss);
        helper.assertFalse(miss.isCanceled(), "四件重现护甲的闪避概率应为 40%。");
        player.getRandom().setSeed(10L);
        var hit = new LivingIncomingDamageEvent(player, direct);
        ArmorUpgrades.onIncomingDamage(hit);
        helper.assertTrue(hit.isCanceled(), "四件重现护甲应合并判定并取消本次伤害。");
        helper.assertTrue(
                player.hasData(Experiment047.HIDDEN_UNTIL) && player.hasEffect(MobEffects.INVISIBILITY),
                "闪避应同时隐藏玩家与装备。");
        helper.assertTrue(
                attacker.getTarget() == null && player.getVisibilityPercent(attacker) == 0, "隐身后敌怪应失去目标，装备不应使目标暴露。");
        player.removeEffect(MobEffects.INVISIBILITY);
        ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
        helper.assertFalse(player.hasData(Experiment047.HIDDEN_UNTIL), "隐身结束后应恢复装备显示。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void armorFollowsTheReappearingBlockCycle(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = wearer(helper, TowerRune.REAPPEARING_BLOCK);
        var pos = player.blockPosition().east(2);
        var block = TFBlocks.REAPPEARING_BLOCK.get().defaultBlockState().setValue(VanishingBlock.ACTIVE, true);
        level.setBlockAndUpdate(pos, block);
        block.tick(level, pos, level.getRandom());
        player.getRandom().setSeed(0);
        ArmorUpgrades.onIncomingDamage(new LivingIncomingDamageEvent(
                player, new DamageContainer(player.damageSources().cactus(), 1)));
        var effect = player.getEffect(MobEffects.INVISIBILITY);
        helper.assertTrue(effect != null && effect.getDuration() == 95, "重现隐身应持续 80 刻并包含随后 15 刻的重现预告。");
        helper.runAfterDelay(78, () -> {
            var state = level.getBlockState(pos);
            helper.assertTrue(
                    state.getValue(VanishingBlock.VANISHED)
                            && !state.getValue(VanishingBlock.ACTIVE)
                            && ArmorUpgrades.isHidden(player),
                    "预告开始前，重现方块与穿戴者应同时隐去。");
        });
        helper.runAfterDelay(83, () -> {
            var state = level.getBlockState(pos);
            helper.assertTrue(
                    state.getValue(VanishingBlock.VANISHED)
                            && state.getValue(VanishingBlock.ACTIVE)
                            && ArmorUpgrades.isHidden(player),
                    "重现方块发出预告时，穿戴者仍应隐身。");
        });
        helper.runAfterDelay(97, () -> {
            ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
            helper.assertFalse(
                    level.getBlockState(pos).getValue(VanishingBlock.VANISHED)
                            || player.hasData(Experiment047.HIDDEN_UNTIL),
                    "重现方块恢复时应解除装备隐藏。");
            helper.succeed();
        });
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
        player.hurt(player.damageSources().mobAttack(attacker), 2);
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
        ArmorUpgrades.tick(new PlayerTickEvent.Post(player));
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
        var source = player.damageSources().arrow(new Arrow(EntityType.ARROW, helper.getLevel()), shooter);
        player.getRandom().setSeed(0);
        ArmorUpgrades.afterDamage(new LivingDamageEvent.Post(player, new DamageContainer(source, 1)));
        var effect = shooter.getEffect(ModEffects.SILENCE);
        helper.assertTrue(effect != null && effect.getDuration() == 180, "065 应使射弹的发射者沉默九秒。");
        helper.assertFalse(player.hurt(source, 1), "处于沉默状态的射手不能造成伤害。");
        helper.succeed();
    }

    @GameTest(template = "ddt_large")
    public static void instantBlastConsumesOnlyOneRune(GameTestHelper helper) {
        var player = wearer(helper, TowerRune.EXPERIMENT_052, TowerRune.EXPERIMENT_052);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(16, 16, 16))));
        var target = helper.spawn(EntityType.PIG, 17, 16, 16);
        player.getRandom().setSeed(6L);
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
        helper.assertTrue(count == 1, "一次爆炸仅应消耗一枚 052 符文。");
        helper.succeed();
    }

    private ArmorUpgradeTests() {}
}
