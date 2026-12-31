package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.livingarmor.LivingArmorEntity;
import com.dawnduskterminal.modules.creature.livingarmor.LivingArmorLoadout;
import com.dawnduskterminal.modules.creature.livingarmor.content.LivingArmor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.entity.projectile.ChainBlock;
import twilightforest.init.TFItems;

import java.util.EnumSet;
import java.util.Set;

/**
 * 「活盔甲」的两件事：生成时一定穿满、穿的是哪一套由群系决定
 *
 * <p>这两条在游戏里都不好验：装备抽错只表现为「这只看起来像铁木的，其实是钢叶的」，
 * 少一件护甲与「附魔没抽到」更是肉眼看不出来。所以这里把判定拆成两半测——
 * 群系到候选池的映射是纯函数（{@link LivingArmorLoadout#pick}），另一半直接跑一遍真实生成
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class LivingArmorTests {
    /** 声明的群系：炽铁或骑士 */
    private static final Set<LivingArmorLoadout.Kit> DARK_FOREST_KITS =
            EnumSet.of(LivingArmorLoadout.Kit.FIERY, LivingArmorLoadout.Kit.KNIGHT);

    /** 未声明的群系：铁木或钢叶 */
    private static final Set<LivingArmorLoadout.Kit> UNDECLARED_KITS =
            EnumSet.of(LivingArmorLoadout.Kit.IRONWOOD, LivingArmorLoadout.Kit.STEELEAF);

    /**
     * 群系决定候选池，池内的两套都要抽得到
     *
     * <p>各抽 200 次：既能验「只落在这两套里」，也能验「两套都出得来」——
     * 只取一次的话，写死成 {@code List.get(0)} 的实现照样能过
     */
    @GameTest(template = "ddt_empty")
    public static void kitsFollowTheBiome(GameTestHelper helper) {
        RandomSource random = RandomSource.create(20250816L);
        Set<LivingArmorLoadout.Kit> darkForest = EnumSet.noneOf(LivingArmorLoadout.Kit.class);
        Set<LivingArmorLoadout.Kit> undeclared = EnumSet.noneOf(LivingArmorLoadout.Kit.class);
        Set<LivingArmorLoadout.Kit> missingBiome = EnumSet.noneOf(LivingArmorLoadout.Kit.class);
        for (int i = 0; i < 200; i++) {
            darkForest.add(LivingArmorLoadout.pick(DawnDuskTerminal.id("dark_forest"), random));
            undeclared.add(LivingArmorLoadout.pick(DawnDuskTerminal.id("plains"), random));
            missingBiome.add(LivingArmorLoadout.pick(null, random));
        }
        helper.assertTrue(
                darkForest.equals(DARK_FOREST_KITS),
                "dawnduskterminal:dark_forest must pick from " + DARK_FOREST_KITS + ", got " + darkForest);
        helper.assertTrue(
                undeclared.equals(UNDECLARED_KITS),
                "an undeclared biome must pick from " + UNDECLARED_KITS + ", got " + undeclared);
        helper.assertTrue(
                missingBiome.equals(UNDECLARED_KITS),
                "a missing biome must fall back to " + UNDECLARED_KITS + ", got " + missingBiome);
        helper.succeed();
    }

    /**
     * 生成一次：四件护甲同属一套、主手一件也来自那一套，每件都带附魔，生命 30
     *
     * <p>走的是真实的 {@code finalizeSpawn}，也就是刷怪蛋与 {@code /summon} 走的那一条，
     * 所以这条用例挂了，说明用刷怪蛋放出来的会是一只空盔甲
     */
    @GameTest(template = "ddt_empty")
    public static void spawnsFullyEquipped(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        LivingArmorEntity armor = LivingArmor.LIVING_ARMOR.get().create(helper.getLevel());
        if (armor == null) {
            helper.fail("living_armor could not be created");
            return;
        }
        BlockPos absolute = helper.absolutePos(pos);
        armor.moveTo(absolute.getX() + 0.5D, absolute.getY(), absolute.getZ() + 0.5D, 0.0F, 0.0F);
        armor.finalizeSpawn(
                helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(absolute), MobSpawnType.SPAWN_EGG, null);

        helper.assertTrue(
                armor.getAttributeValue(Attributes.MAX_HEALTH) == 30.0D,
                "living_armor must have 30 health, got " + armor.getAttributeValue(Attributes.MAX_HEALTH));
        // 出生就是一只没有名字的敌怪：原版只在实体有自定义名字时才画头顶那一行
        helper.assertFalse(
                armor.hasCustomName(), "living_armor must spawn without a custom name, got " + armor.getCustomName());
        helper.assertFalse(armor.isCustomNameVisible(), "living_armor must not show a nameplate");
        for (EquipmentSlot slot :
                new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = armor.getItemBySlot(slot);
            helper.assertTrue(!stack.isEmpty(), slot + " must be filled in");
            helper.assertTrue(stack.isEnchanted(), slot + " must carry a random enchantment, got " + stack);
        }
        ItemStack weapon = armor.getMainHandItem();
        helper.assertTrue(!weapon.isEmpty(), "main hand must hold a weapon or a tool");
        helper.assertTrue(weapon.isEnchanted(), "the main hand item must carry an enchantment, got " + weapon);

        // 四件护甲必须是同一套材料：把头盔 id 的 "_helmet" 去掉就是这一套的名字，
        // 其余三件与主手都得是同一个前缀（骑士那一档的链锤例外，它的 id 是 block_and_chain）
        String material = path(armor.getItemBySlot(EquipmentSlot.HEAD));
        helper.assertTrue(material.endsWith("_helmet"), "the helmet id must end with _helmet, got " + material);
        material = material.substring(0, material.length() - "_helmet".length());
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            String id = path(armor.getItemBySlot(slot));
            helper.assertTrue(id.startsWith(material), slot + " must belong to the " + material + " set, got " + id);
        }
        String weaponId = path(weapon);
        helper.assertTrue(
                weaponId.startsWith(material) || weaponId.equals("block_and_chain"),
                "the main hand item must come from the " + material + " set, got " + weaponId);
        armor.discard();
        helper.succeed();
    }

    /** 初次受到可攻击敌人的正面攻击时，应当立即举盾格挡。 */
    @GameTest(template = "ddt_empty")
    public static void shieldBlocksRightAway(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        LivingArmorEntity blocker = shieldBearer(level, helper.absolutePos(new BlockPos(3, 4, 3)));
        Zombie brawler = brawlerInFront(level, helper.absolutePos(new BlockPos(3, 4, 5)));
        helper.assertFalse(blocker.isBlocking(), "carrying a shield alone must not block damage");

        float before = blocker.getHealth();
        int wearBefore = blocker.getOffhandItem().getDamageValue();
        blocker.hurt(level.damageSources().mobAttack(brawler), 6.0F);
        helper.assertTrue(blocker.isBlocking(), "the first frontal strike must raise the shield");
        helper.assertTrue(
                blocker.getHealth() == before,
                "a hit from the front must be blocked, health went " + before + " -> " + blocker.getHealth());
        int wear = blocker.getOffhandItem().getDamageValue() - wearBefore;
        helper.assertTrue(wear == 7, "a blocked 6-damage hit must wear the shield by 1 + 6 = 7, got " + wear);
        helper.assertFalse(blocker.isShieldDisabled(), "a sword must not disable the shield");
        blocker.discard();
        brawler.discard();
        helper.succeed();
    }

    /**
     * 背后打过来挡不住：原版挡盾要挡在正面（{@code isDamageSourceBlocked} 里那条与视线方向的点积）
     *
     * <p>同一只举着盾的活盔甲，攻击者绕到它背后（北边，−Z）。脸朝南时视线是 +Z，
     * 背后来的伤害方向与前半球相反，于是这一下照常生效
     */
    @GameTest(template = "ddt_empty")
    public static void shieldDoesNotCoverTheBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        LivingArmorEntity blocker = shieldBearer(level, helper.absolutePos(new BlockPos(3, 4, 3)));
        Zombie front = brawlerInFront(level, helper.absolutePos(new BlockPos(3, 4, 5)));
        Zombie back = brawlerInFront(level, helper.absolutePos(new BlockPos(3, 4, 1)));
        blocker.setTarget(front);
        raiseShield(blocker);
        helper.assertTrue(blocker.isBlocking(), "the blocker must be holding the shield up");

        float health = blocker.getHealth();
        blocker.hurt(level.damageSources().mobAttack(back), 6.0F);
        helper.assertTrue(
                blocker.getHealth() < health,
                "a hit from behind must go through the shield, health went " + health + " -> " + blocker.getHealth());
        blocker.discard();
        front.discard();
        back.discard();
        helper.succeed();
    }

    /**
     * 盾牌挡不住的东西照旧生效：斧头会破盾，{@code #minecraft:bypasses_shield} 里的伤害穿盾
     *
     * <p>破盾那一条照原版 {@code Player#blockUsingShield}：挡下之后问 {@code attacker.canDisableShield()}，
     * 主手是斧类就把盾封 {@value LivingArmorEntity#SHIELD_DISABLED_TICKS} tick，并且把盾收掉。
     * 穿盾那一条用铁砧砸下来的伤害（{@code minecraft:falling_anvil} 就在那张标签里），
     * 它同样带着来向，所以挡住它的不可能是「方向不对」
     */
    @GameTest(template = "ddt_empty")
    public static void axesDisableAndBypassingDamageGetsThrough(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        LivingArmorEntity blocker = shieldBearer(level, helper.absolutePos(new BlockPos(3, 4, 3)));
        Zombie axeman = brawlerInFront(level, helper.absolutePos(new BlockPos(3, 4, 5)));
        axeman.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_AXE));
        blocker.setTarget(axeman);
        raiseShield(blocker);
        helper.assertTrue(blocker.isBlocking(), "the blocker must be holding the shield up");

        float health = blocker.getHealth();
        blocker.hurt(level.damageSources().mobAttack(axeman), 6.0F);
        helper.assertTrue(blocker.getHealth() == health, "the axe hit itself must be blocked first");
        helper.assertTrue(
                blocker.isShieldDisabled(),
                "an axe must disable the shield for " + LivingArmorEntity.SHIELD_DISABLED_TICKS + " ticks");
        helper.assertFalse(blocker.isBlocking(), "a disabled shield must be lowered");

        // 穿盾：铁砧砸下来，方向对、盾也举着也不行（上一只的盾已经被斧头封了，换一只干净的）
        blocker.discard();
        LivingArmorEntity second = shieldBearer(level, helper.absolutePos(new BlockPos(5, 4, 3)));
        second.setTarget(axeman);
        raiseShield(second);
        helper.assertTrue(second.isBlocking(), "the second blocker must be holding the shield up");
        float health2 = second.getHealth();
        second.hurt(level.damageSources().anvil(axeman), 6.0F);
        helper.assertTrue(
                second.getHealth() < health2,
                "falling_anvil bypasses shields, health went " + health2 + " -> " + second.getHealth());
        second.discard();
        axeman.discard();
        helper.succeed();
    }

    /** 模拟近身对手开始挥击。 */
    private static void raiseShield(LivingArmorEntity blocker) {
        blocker.getTarget().swing(InteractionHand.MAIN_HAND);
        blocker.tick();
    }

    /** 连续受击不得续期。冷却结束后，静止目标也不得触发新一轮举盾。 */
    @GameTest(template = "ddt_empty")
    public static void shieldGuardExpiresAndRequiresAnAttack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        BlockPos from = helper.absolutePos(new BlockPos(3, 4, 3));
        LivingArmorEntity blocker = shieldBearer(level, from);
        Zombie enemy = brawlerInFront(level, from.offset(0, 0, 2));
        blocker.setTarget(enemy);
        blocker.tick();
        helper.assertFalse(blocker.isUsingItem(), "a nearby target alone must not raise the shield");
        raiseShield(blocker);
        for (int i = 0; i < LivingArmorEntity.SHIELD_HOLD_TICKS; i++) {
            helper.assertTrue(blocker.isBlocking(), "the active guard ended early at tick " + i);
            blocker.hurt(level.damageSources().mobAttack(enemy), 1.0F);
            blocker.tick();
        }
        helper.assertFalse(blocker.isUsingItem(), "repeated attacks must not extend a guard");
        float health = blocker.getHealth();
        blocker.hurt(level.damageSources().mobAttack(enemy), 2.0F);
        helper.assertTrue(blocker.getHealth() < health, "the shield must not block during recovery");
        blocker.setDeltaMovement(Vec3.ZERO);
        for (int i = 1; i < LivingArmorEntity.SHIELD_COOLDOWN_TICKS; i++) {
            blocker.tick();
            helper.assertFalse(blocker.isBlocking(), "a swing must not interrupt shield recovery");
        }
        enemy.swinging = false;
        blocker.tick();
        helper.assertFalse(blocker.isUsingItem(), "the end of recovery alone must not raise the shield");
        raiseShield(blocker);
        helper.assertTrue(blocker.isBlocking(), "a new threat must be able to trigger a new guard");
        blocker.setTarget(null);
        blocker.tick();
        helper.assertFalse(blocker.isUsingItem(), "losing the target must lower the shield immediately");
        blocker.discard();
        enemy.discard();
        helper.succeed();
    }

    /** 无来源的伤害及创造模式玩家的攻击均不应触发防御或报复。 */
    @GameTest(template = "ddt_empty")
    public static void shieldIgnoresUnknownAndCreativeDamage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        LivingArmorEntity blocker = shieldBearer(level, helper.absolutePos(new BlockPos(3, 4, 3)));
        blocker.setNoAi(false);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.moveTo(blocker.getX(), blocker.getY(), blocker.getZ() + 1.5D, 180.0F, 0.0F);
        player.swing(InteractionHand.MAIN_HAND);
        for (int i = 0; i < 30; i++) {
            if (i % 5 == 0) {
                blocker.hurt(
                        i % 10 == 0
                                ? level.damageSources().playerAttack(player)
                                : level.damageSources().generic(),
                        1.0F);
            }
            blocker.tick();
            helper.assertFalse(blocker.isUsingItem() || blocker.isBlocking(), "invalid attacks must not start a guard");
            helper.assertTrue(blocker.getTarget() == null, "an invalid attacker must not become a target");
        }
        helper.assertTrue(blocker.getHealth() < blocker.getMaxHealth(), "the test must inflict actual damage");
        player.discard();
        blocker.discard();
        helper.succeed();
    }

    /**
     * 空手一拳也要挡住：玩家那一拳的伤害源是 {@code playerAttack}、伤害只有 1 点
     *
     * <p>之前只测过 {@code mobAttack} 的 6 点伤害，「玩家」与「小伤害」这两条漏在外面：
     * 伤害源换成 {@code playerAttack}、数值换成空手的 1 点，挡盾这条路不该有任何区别
     */
    @GameTest(template = "ddt_empty")
    public static void shieldStopsABareHandedPunch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        LivingArmorEntity blocker = shieldBearer(level, helper.absolutePos(new BlockPos(3, 4, 3)));
        Zombie bystander = brawlerInFront(level, helper.absolutePos(new BlockPos(3, 4, 5)));
        blocker.setTarget(bystander);
        raiseShield(blocker);
        helper.assertTrue(blocker.isBlocking(), "the blocker must be holding the shield up");

        Player puncher = helper.makeMockPlayer(GameType.SURVIVAL);
        puncher.moveTo(blocker.getX(), blocker.getY(), blocker.getZ() + 1.5D, 180.0F, 0.0F);
        float health = blocker.getHealth();
        // 原版空手：Player#attack 走的是 damageSources().playerAttack(this)，伤害 1 点
        blocker.hurt(level.damageSources().playerAttack(puncher), 1.0F);
        helper.assertTrue(
                blocker.getHealth() == health,
                "a blocking suit must stop a bare-handed punch, health went " + health + " -> " + blocker.getHealth());
        blocker.discard();
        bystander.discard();
        puncher.discard();
        helper.succeed();
    }

    /**
     * AI 开着的时候也要挡住：照着游戏里那一遍来
     *
     * <p>前面几条用例都把 AI 关了、手动把盾举到位，验的是「举着的情况下挡不挡得住」。
     * 这一条把 AI 打开，让目标、寻路、朝向、举盾全部自己跑 20 tick，然后<b>按它自己的视线方向</b>
     * 站到正面打一拳 —— 失败信息里把 {@code isUsingItem} 与已举 tick 数一起打出来，
     * 下次再坏能直接看出是「没举盾」还是「正面判错了」
     */
    @GameTest(template = "ddt_empty")
    public static void shieldBlocksWithAiRunning(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        LivingArmorEntity blocker = spawnImmobile(level, helper.absolutePos(new BlockPos(3, 4, 3)));
        blocker.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(TFItems.KNIGHTMETAL_SHIELD.get()));
        // 远处的诱饵未发起攻击，此时应继续追击。
        LivingArmorEntity bait = spawnImmobile(level, helper.absolutePos(new BlockPos(3, 4, 11)));
        blocker.setTarget(bait);
        for (int i = 0; i < 20; i++) {
            blocker.tick();
        }

        Vec3 look = blocker.calculateViewVector(0.0F, blocker.getYHeadRot());
        Player puncher = helper.makeMockPlayer(GameType.SURVIVAL);
        puncher.moveTo(blocker.getX() + look.x * 1.5D, blocker.getY(), blocker.getZ() + look.z * 1.5D, 0.0F, 0.0F);
        helper.assertFalse(blocker.isBlocking(), "the passive target must not trigger a guard");
        float health = blocker.getHealth();
        blocker.hurt(level.damageSources().playerAttack(puncher), 1.0F);
        helper.assertTrue(blocker.isBlocking() && blocker.isUsingItem(), "the shield must be raised on impact");
        helper.assertTrue(
                blocker.getHealth() == health,
                "a punch from the direction the suit faces must be blocked, health went " + health + " -> "
                        + blocker.getHealth());
        blocker.discard();
        bait.discard();
        puncher.discard();
        helper.succeed();
    }

    /**
     * 出手那一下不能同时举着盾
     *
     * <p>挥击之前盾会收起来 {@value LivingArmorEntity#SHIELD_SWING_LOWER_TICKS} tick：
     * 这一段里既不算挡着，姿势也放下来；过完这段才重新举
     */
    @GameTest(template = "ddt_empty")
    public static void shieldIsLoweredWhileAttacking(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        LivingArmorEntity blocker = shieldBearer(level, helper.absolutePos(new BlockPos(3, 4, 3)));
        Zombie bait = brawlerInFront(level, helper.absolutePos(new BlockPos(3, 4, 4)));
        blocker.setTarget(bait);
        raiseShield(blocker);
        helper.assertTrue(blocker.isBlocking(), "sanity: the shield must be up before it swings");

        blocker.attackTarget(bait);
        helper.assertFalse(blocker.isBlocking(), "a suit that just swung must not be blocking at the same time");

        // 这一段里打进来就是实打实的伤
        float health = blocker.getHealth();
        blocker.hurt(level.damageSources().mobAttack(bait), 6.0F);
        helper.assertTrue(
                blocker.getHealth() < health,
                "a hit taken during the swing must go through, health went " + health + " -> " + blocker.getHealth());

        blocker.setDeltaMovement(Vec3.ZERO);
        // 攻击不得重置此前举盾产生的冷却。
        for (int i = 1; i < LivingArmorEntity.SHIELD_COOLDOWN_TICKS; i++) {
            blocker.tick();
            helper.assertFalse(blocker.isBlocking(), "attacking must not reset the shield recovery");
        }
        blocker.tick();
        helper.assertTrue(blocker.isBlocking(), "the shield must be usable after recovery");
        blocker.discard();
        bait.discard();
        helper.succeed();
    }

    /**
     * 移动与疾跑：疾跑比例、举盾时的输入缩放
     *
     * <p>生物的移动速度属性（0.3）与玩家的（0.1）不是同一把尺子，不能直接比数字；
     * 能比的是<b>比例</b>：疾跑 +30%（`minecraft:sprinting`，与玩家同一条修饰符），
     * 举盾时输入按 {@link LivingArmorEntity#GUARD_SPEED_FACTOR} 缩。绝对值那一段由
     * {@link #guardSpeedIsAboutTwentyPercentOfWalk} 实测位移来钉
     */
    @GameTest(template = "ddt_empty")
    public static void speedMatchesThePlayer(GameTestHelper helper) {
        clearLeftovers(helper);
        LivingArmorEntity armor = spawnImmobile(helper.getLevel(), helper.absolutePos(new BlockPos(3, 4, 3)));
        float walk = (float) armor.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(Math.abs(walk - 0.3F) < 1.0E-6F, "base movement speed must stay 0.3, got " + walk);

        armor.setSprintCharging(true);
        float sprinting = (float) armor.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(
                Math.abs(sprinting - walk * 1.3F) < 1.0E-6F,
                "sprinting must add exactly 30% like minecraft:sprinting, got " + sprinting);

        armor.setSpeed(walk);
        armor.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(TFItems.KNIGHTMETAL_SHIELD.get()));
        helper.assertFalse(armor.isBlocking(), "carrying a lowered shield must not count as blocking");
        helper.assertTrue(armor.isSprintCharging(), "carrying a lowered shield must not cancel sprinting");
        helper.assertTrue(
                Math.abs(armor.getSpeed() - walk) < 1.0E-6F,
                "carrying a lowered shield must not slow movement, got " + armor.getSpeed() + " from " + walk);

        LivingArmorEntity bait = spawnImmobile(helper.getLevel(), helper.absolutePos(new BlockPos(3, 4, 5)));
        armor.setTarget(bait);
        armor.setYRot(0.0F);
        armor.setYHeadRot(0.0F);
        armor.setNoAi(true);
        raiseShield(armor);
        armor.setSpeed(walk);
        armor.setSprintCharging(true);
        helper.assertFalse(armor.isSprintCharging(), "a guarding suit must not be sprint-charging");
        helper.assertTrue(
                Math.abs(armor.getSpeed() - walk * LivingArmorEntity.GUARD_SPEED_FACTOR) < 1.0E-6F,
                "guarding must scale the movement input by " + LivingArmorEntity.GUARD_SPEED_FACTOR + ", got "
                        + armor.getSpeed() + " from " + walk);
        helper.assertTrue(
                Math.abs(armor.getAttributeValue(Attributes.MOVEMENT_SPEED) - walk) < 1.0E-6F,
                "the guard slowdown must not touch the attribute, got "
                        + armor.getAttributeValue(Attributes.MOVEMENT_SPEED));

        armor.attackTarget(bait);
        helper.assertFalse(armor.isBlocking(), "a suit that just swung must not be blocking");
        helper.assertTrue(
                Math.abs(armor.getSpeed() - walk) < 1.0E-6F,
                "the guard slowdown must be gone while swinging, got " + armor.getSpeed());

        bait.discard();
        armor.discard();
        helper.succeed();
    }

    /**
     * 实测「寻路驱动」下的走速与举盾速度
     *
     * <p>在同一段举盾持续时间内分别测量两次寻路位移。
     */
    @GameTest(template = "ddt_empty")
    public static void guardSpeedIsAboutTwentyPercentOfWalk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        BlockPos from = helper.absolutePos(new BlockPos(2, 2, 3));
        double walk = measureChaseSpeed(level, from, false);
        double guard = measureChaseSpeed(level, from, true);
        double ratio = walk == 0.0D ? Double.NaN : guard / walk;
        helper.assertTrue(walk > 0.5D, "sanity: the chase measurement must see real movement, got " + walk);
        // 玩家举盾时移动输入乘 0.2（LocalPlayer 695-699），实战里看到的就是两成速度
        helper.assertTrue(
                ratio > 0.15D && ratio < 0.25D,
                "guard speed must be about 20% of the walk speed, measured walk=" + walk + " m/s, guard=" + guard
                        + " m/s, ratio=" + ratio);
        helper.succeed();
    }

    /** 沿走廊追击目标，返回水平速度（格/秒）。 */
    private static double measureChaseSpeed(ServerLevel level, BlockPos from, boolean shield) {
        for (int dx = -2; dx <= 22; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlockAndUpdate(from.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(from.offset(dx, 0, dz), Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(from.offset(dx, 1, dz), Blocks.AIR.defaultBlockState());
            }
        }
        LivingArmorEntity mob = LivingArmor.LIVING_ARMOR.get().create(level);
        if (mob == null) {
            throw new IllegalStateException("living_armor could not be created");
        }
        mob.moveTo(from.getX() + 0.5D, from.getY(), from.getZ() + 0.5D, -90.0F, 0.0F);
        mob.setPersistenceRequired();
        if (shield) {
            mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(TFItems.KNIGHTMETAL_SHIELD.get()));
        }
        level.addFreshEntity(mob);

        Zombie bait = EntityType.ZOMBIE.create(level);
        if (bait == null) {
            throw new IllegalStateException("zombie could not be created");
        }
        bait.moveTo(from.getX() + 18.5D, from.getY(), from.getZ() + 0.5D, 0.0F, 0.0F);
        bait.setNoAi(true);
        level.addFreshEntity(bait);
        mob.setTarget(bait);
        if (shield) {
            // 首击须从正面格挡，否则击退产生的反向位移会计入追击速度。
            mob.setYHeadRot(mob.getYRot());
            mob.hurt(level.damageSources().mobAttack(bait), 1.0F);
        }

        double start = mob.getX();
        for (int i = 0; i < LivingArmorEntity.SHIELD_HOLD_TICKS; i++) {
            mob.tick();
        }
        double measured = (mob.getX() - start) / LivingArmorEntity.SHIELD_HOLD_TICKS * 20.0D;
        mob.discard();
        bait.discard();
        return measured;
    }

    /** 举着盾的活盔甲：副手骑士盾牌，脸朝南（+Z），并且站在场上 */
    private static LivingArmorEntity shieldBearer(ServerLevel level, BlockPos pos) {
        LivingArmorEntity blocker = spawnImmobile(level, pos);
        blocker.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(TFItems.KNIGHTMETAL_SHIELD.get()));
        // 关掉 AI：位置与朝向要钉死，盾牌那套判定是按脸的方向算的
        blocker.setNoAi(true);
        blocker.setYRot(0.0F);
        blocker.setYHeadRot(0.0F);
        return blocker;
    }

    /** 站在指定位置的一个假人：只当「攻击者」，用的是它的位置与手里那件武器 */
    private static Zombie brawlerInFront(ServerLevel level, BlockPos pos) {
        Zombie brawler = EntityType.ZOMBIE.create(level);
        if (brawler == null) {
            throw new IllegalStateException("zombie could not be created");
        }
        brawler.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
        brawler.setNoGravity(true);
        brawler.setNoAi(true);
        brawler.setPersistenceRequired();
        level.addFreshEntity(brawler);
        return brawler;
    }

    /**
     * 链锤真的能甩出去、真的打到人
     *
     * <p>锤子本体是暮色森林的 {@code ChainBlock}，它的主人一直是玩家；换成一只自定义生物之后还能不能飞、
     * 能不能结算伤害，编译期一条都验不出来。这里摆两只活盔甲：一只持链锤当投手，另一只在 8 格外当靶子，
     * 扔出去等一秒（20 tick）再看靶子掉没掉血
     *
     * <p>两只都关掉重力：模板是空场地，不关会一起掉出去
     */
    @GameTest(template = "ddt_empty")
    public static void flailReachesTheTarget(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        BlockPos origin = helper.absolutePos(new BlockPos(3, 4, 3));
        LivingArmorEntity thrower = spawnImmobile(level, origin);
        LivingArmorEntity target = spawnImmobile(level, origin.offset(0, 0, 8));
        thrower.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(TFItems.BLOCK_AND_CHAIN.get()));
        helper.assertTrue(thrower.hasFlail(), "the thrower must be holding twilightforest:block_and_chain");
        helper.assertFalse(target.hasShield(), "the target must not be carrying a shield");

        float before = target.getHealth();
        thrower.throwFlail(target);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(
                    target.getHealth() < before,
                    "the chain flail must damage a target 8 blocks away, health went " + before + " -> "
                            + target.getHealth());
            thrower.discard();
            target.discard();
            helper.succeed();
        });
    }

    /**
     * 远距离挨打也要钉住攻击者
     *
     * <p>10 格外的攻击者：远在近战距离（3 格）之外，也没有视线。以前只挂了原版
     * {@code HurtByTargetGoal}，这次补成在 {@code hurt} 里直接 {@code setTarget}
     *
     * <p>距离压在模板的 16 格之内：模板之间紧挨着摆，摆到隔壁场地里会搅别人的用例
     */
    @GameTest(template = "ddt_empty")
    public static void distantHitAggrosTheAttacker(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        BlockPos origin = helper.absolutePos(new BlockPos(3, 4, 3));
        LivingArmorEntity armor = spawnImmobile(level, origin);
        LivingArmorEntity attacker = spawnImmobile(level, origin.offset(0, 0, 10));
        helper.assertTrue(armor.getTarget() == null, "nothing to hunt before the hit, got " + armor.getTarget());
        helper.assertTrue(armor.hurt(attacker.damageSources().mobAttack(attacker), 2.0F), "the 2-damage hit must land");
        helper.assertTrue(
                armor.getTarget() == attacker,
                "a hit from 10 blocks away must make the attacker the target, got " + armor.getTarget());
        armor.discard();
        attacker.discard();
        helper.succeed();
    }

    /**
     * 半血以下：找半血以上的地面敌怪当靠山，靠山掉血就丢掉
     *
     * <p>这几条是「逃 + 跟着打」的判据，都是纯查询，所以能直接验：血量比例、敌怪身份、
     * 会不会把掉到半血以下的靠山继续跟着
     */
    @GameTest(template = "ddt_empty")
    public static void woundedFollowsAHealthyAlly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        BlockPos origin = helper.absolutePos(new BlockPos(3, 4, 3));
        LivingArmorEntity armor = spawnImmobile(level, origin);
        Zombie zombie = EntityType.ZOMBIE.create(level);
        if (zombie == null) {
            helper.fail("a zombie could not be created");
            return;
        }
        BlockPos zombiePos = origin.offset(1, 0, 0);
        zombie.moveTo(zombiePos.getX() + 0.5D, zombiePos.getY(), zombiePos.getZ() + 0.5D, 0.0F, 0.0F);
        zombie.setNoGravity(true);
        zombie.setPersistenceRequired();
        level.addFreshEntity(zombie);

        helper.assertFalse(armor.isWounded(), "full health must not count as wounded");
        armor.setHealth(14.0F);
        helper.assertTrue(armor.isWounded(), "14 of 30 health must count as wounded");
        helper.assertTrue(armor.isUsableAlly(zombie), "a full-health zombie must qualify as an ally");
        helper.assertTrue(
                armor.scanForAlly() == zombie,
                "the wounded armor must pick the zombie next to it, got " + armor.scanForAlly());
        armor.rescanAlly();
        helper.assertTrue(armor.followedAlly() == zombie, "the armor must follow the zombie it just scanned");

        // 靠山自己掉到半血以下：立刻不再算靠山，跟随也就断了
        zombie.setHealth(1.0F);
        helper.assertFalse(armor.isUsableAlly(zombie), "a zombie at 1 health must not qualify as an ally");
        helper.assertTrue(armor.followedAlly() == null, "a wounded ally must be dropped right away");
        armor.discard();
        zombie.discard();
        helper.succeed();
    }

    /** 正后方被墙封闭时，仍须沿侧向通路与攻击者拉开距离。 */
    @GameTest(template = "ddt_large")
    public static void woundedFleesAroundAWall(GameTestHelper helper) {
        clearLeftovers(helper);
        BlockPos from = new BlockPos(16, 4, 16);
        for (int z = -13; z <= 13; z++) {
            for (int x = -4; x <= 2; x++) {
                helper.setBlock(from.offset(x, -1, z), Blocks.STONE);
            }
            for (int y = 0; y < 3; y++) {
                helper.setBlock(from.offset(1, y, z), Blocks.STONE);
            }
        }
        LivingArmorEntity armor = spawnImmobile(helper.getLevel(), helper.absolutePos(from));
        armor.setNoGravity(false);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(armor.getX() - 3.0D, armor.getY(), armor.getZ(), -90.0F, 0.0F);
        armor.hurt(armor.damageSources().playerAttack(player), 17.0F);
        armor.setDeltaMovement(Vec3.ZERO);
        Vec3 start = armor.position();
        double distance = armor.distanceTo(player);
        for (int i = 0; i < 24; i++) {
            armor.tick();
        }
        helper.assertTrue(armor.isWounded(), "the attack must lower the suit below half health");
        helper.assertTrue(armor.getTarget() == null, "a retreating suit must disengage");
        helper.assertTrue(Math.abs(armor.getZ() - start.z) > 2.0D, "the suit must actually move along the wall");
        helper.assertTrue(armor.distanceTo(player) > distance + 1.0D, "the suit must gain distance from the attacker");
        player.discard();
        clearLeftovers(helper);
        helper.succeed();
    }

    /** 受到非玩家攻击后应先撤离，途中发现健康同伴后应与之会合并攻击共同目标。 */
    @GameTest(template = "ddt_large")
    public static void woundedFleesFindsAllyAndResumesCombat(GameTestHelper helper) {
        clearLeftovers(helper);
        BlockPos from = new BlockPos(10, 4, 16);
        for (int x = -4; x <= 20; x++) {
            for (int z = -3; z <= 3; z++) {
                helper.setBlock(from.offset(x, -1, z), Blocks.STONE);
            }
        }
        LivingArmorEntity armor = spawnImmobile(helper.getLevel(), helper.absolutePos(from));
        armor.setNoGravity(false);
        armor.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        Mob golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, from.offset(-3, 0, 0));
        armor.setTarget(golem);
        armor.hurt(armor.damageSources().mobAttack(golem), 17.0F);
        armor.setDeltaMovement(Vec3.ZERO);
        Vec3 start = armor.position();
        Zombie wounded = brawlerInFront(helper.getLevel(), helper.absolutePos(from.offset(3, 0, 2)));
        wounded.setHealth(wounded.getMaxHealth() * 0.5F);
        for (int i = 0; i < 12; i++) {
            armor.tick();
        }
        helper.assertTrue(armor.followedAlly() == null, "a half-health mob must not be selected as an ally");
        helper.assertTrue(armor.getTarget() == null && armor.isSprintCharging(), "the suit must disengage and sprint");
        helper.assertTrue(armor.getX() > start.x + 1.0D, "the suit must run away from a non-player attacker");
        Zombie ally = brawlerInFront(helper.getLevel(), helper.absolutePos(from.offset(16, 0, 2)));
        Mob victim = helper.spawnWithNoFreeWill(EntityType.COW, from.offset(19, 0, 0));
        ally.setTarget(victim);
        double distance = armor.distanceTo(ally);
        float health = victim.getHealth();
        for (int i = 0; i < 110 && victim.getHealth() == health; i++) {
            armor.tick();
        }
        helper.assertTrue(armor.followedAlly() == ally, "a retreating suit must keep looking for healthy allies");
        helper.assertTrue(armor.distanceTo(ally) < distance - 3.0D, "the suit must close the distance to its new ally");
        helper.assertTrue(armor.getTarget() == victim, "the suit must join its ally's fight");
        helper.assertTrue(victim.getHealth() < health, "the suit must damage the shared target");
        clearLeftovers(helper);
        helper.succeed();
    }

    /** 没有已知攻击者时也应移动搜索，不得停在不可到达的同伴附近。 */
    @GameTest(template = "ddt_large")
    public static void woundedSearchesPastAnUnreachableAlly(GameTestHelper helper) {
        clearLeftovers(helper);
        BlockPos from = new BlockPos(16, 4, 16);
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                helper.setBlock(from.offset(x, -1, z), Blocks.STONE);
            }
        }
        LivingArmorEntity armor = spawnImmobile(helper.getLevel(), helper.absolutePos(from));
        armor.setNoGravity(false);
        armor.setOnGround(true);
        armor.setHealth(14.0F);
        BlockPos cell = from.offset(3, 0, 0);
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            for (int dy = 0; dy < 3; dy++) {
                helper.setBlock(cell.relative(direction).above(dy), Blocks.STONE);
            }
        }
        brawlerInFront(helper.getLevel(), helper.absolutePos(cell));
        Vec3 start = armor.position();
        double distance = 0.0D;
        for (int i = 0; i < 26; i++) {
            armor.tick();
            distance = Math.max(distance, armor.position().distanceTo(start));
        }
        helper.assertTrue(armor.followedAlly() == null, "an unreachable ally must not prevent a retreat");
        helper.assertTrue(distance > 1.0D, "the suit must move while looking for a reachable ally");
        clearLeftovers(helper);
        helper.succeed();
    }

    /** 与同伴相距不足六格但目标在近战范围以外时，须主动接近目标并造成伤害。 */
    @GameTest(template = "ddt_large")
    public static void woundedApproachesAndHitsAlliesTarget(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        BlockPos start = new BlockPos(12, 4, 16);
        for (int dx = -2; dx <= 10; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                helper.setBlock(start.offset(dx, -1, dz), Blocks.STONE);
            }
        }
        LivingArmorEntity armor = spawnImmobile(level, helper.absolutePos(start));
        armor.setNoGravity(false);
        armor.setHealth(14.0F);
        armor.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        Zombie ally = brawlerInFront(level, helper.absolutePos(start.offset(4, 0, 1)));
        Mob victim = helper.spawnWithNoFreeWill(EntityType.COW, start.offset(7, 0, 0));
        ally.setTarget(victim);
        float health = victim.getHealth();
        double distance = armor.distanceTo(victim);
        for (int i = 0; i < 70 && victim.getHealth() == health; i++) {
            armor.tick();
        }
        helper.assertTrue(armor.followedAlly() == ally, "the wounded suit must stay with its ally");
        helper.assertTrue(armor.getTarget() == victim, "the wounded suit must share its ally's target");
        helper.assertTrue(armor.distanceTo(victim) < distance, "the suit must approach the target");
        helper.assertTrue(victim.getHealth() < health, "the wounded suit must damage its ally's target");
        ally.setHealth(1.0F);
        armor.tick();
        helper.assertTrue(armor.followedAlly() == null, "a wounded ally must no longer be followed");
        helper.assertTrue(armor.getTarget() == null, "without a healthy ally the suit must disengage");
        armor.discard();
        ally.discard();
        victim.discard();
        helper.succeed();
    }

    /** 前往同伴所在位置的途中，即使同伴未选定目标，也应攻击沿途的敌人。 */
    @GameTest(template = "ddt_large")
    public static void woundedAttacksDuringRally(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        BlockPos start = new BlockPos(12, 4, 16);
        LivingArmorEntity armor = spawnImmobile(level, helper.absolutePos(start));
        armor.setHealth(14.0F);
        armor.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        Zombie ally = brawlerInFront(level, helper.absolutePos(start.offset(8, 0, 0)));
        Mob golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, start.offset(2, 0, 0));
        float health = golem.getHealth();
        for (int i = 0; i < 8 && golem.getHealth() == health; i++) {
            armor.tick();
        }
        helper.assertTrue(armor.followedAlly() == ally, "the suit must follow its healthy ally");
        helper.assertTrue(armor.getTarget() == golem, "the suit must recognise the nearby golem as a threat");
        helper.assertTrue(golem.getHealth() < health, "the suit must damage the golem while approaching the ally");
        armor.discard();
        ally.discard();
        golem.discard();
        helper.succeed();
    }

    /** 同伴的目标虽在近战距离以内，但隔墙时应继续寻路。 */
    @GameTest(template = "ddt_large")
    public static void woundedNavigatesAroundCover(GameTestHelper helper) {
        BlockPos from = new BlockPos(16, 4, 16);
        clearLeftovers(helper);
        for (int dy = 0; dy < 3; dy++) {
            helper.setBlock(from.offset(1, dy, 0), Blocks.STONE);
        }
        Mob target = helper.spawnWithNoFreeWill(EntityType.COW, from.offset(2, 0, 0));
        LivingArmorEntity armor = supportFighter(helper, from, target, TFItems.KNIGHTMETAL_SWORD.get());
        helper.assertFalse(armor.hasLineOfSight(target), "the wall must initially hide the target");
        float health = target.getHealth();
        for (int i = 0; i < 80 && target.getHealth() == health; i++) {
            armor.tick();
        }
        helper.assertTrue(armor.hasLineOfSight(target), "the suit must find a path around the wall");
        helper.assertTrue(target.getHealth() < health, "the suit must strike after clearing the wall");
        clearLeftovers(helper);
        helper.succeed();
    }

    /** 持斧者平时应跳劈，失明导致无法暴击时仍应能近战。 */
    @GameTest(template = "ddt_large")
    public static void woundedAxeStillStrikesWhenUnableToCrit(GameTestHelper helper) {
        float critical = supportAxeDamage(helper, false);
        float ordinary = supportAxeDamage(helper, true);
        helper.assertTrue(ordinary > 0.0F, "the blinded suit must still land a normal axe strike");
        helper.assertTrue(critical > ordinary, "the unobstructed jump must retain the critical damage bonus");
        helper.succeed();
    }

    private static float supportAxeDamage(GameTestHelper helper, boolean blind) {
        BlockPos from = new BlockPos(16, 4, 16);
        clearLeftovers(helper);
        Mob target = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, from.offset(2, 0, 0));
        LivingArmorEntity armor = supportFighter(helper, from, target, TFItems.KNIGHTMETAL_AXE.get());
        if (blind) {
            armor.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100));
        }
        float health = target.getHealth();
        for (int i = 0; i < 40 && target.getHealth() == health; i++) {
            armor.tick();
        }
        float damage = health - target.getHealth();
        clearLeftovers(helper);
        return damage;
    }

    /** 有后退空间时，持链锤者应先退出四格再投掷。 */
    @GameTest(template = "ddt_large")
    public static void woundedFlailKeepsThrowingDistance(GameTestHelper helper) {
        BlockPos from = new BlockPos(16, 4, 16);
        clearLeftovers(helper);
        Mob target = helper.spawnWithNoFreeWill(EntityType.COW, from.offset(2, 0, 0));
        LivingArmorEntity armor = supportFighter(helper, from, target, TFItems.BLOCK_AND_CHAIN.get());
        float health = target.getHealth();
        for (int i = 0; i < 40; i++) {
            armor.tick();
            for (ChainBlock shot : helper.getLevel().getEntitiesOfClass(ChainBlock.class, helper.getBounds())) {
                if (shot.getOwner() == armor) {
                    helper.assertTrue(armor.distanceTo(target) >= 4.0F, "the flail must not be thrown at close range");
                    helper.assertTrue(target.getHealth() == health, "the suit must first retreat if there is room");
                    shot.discard();
                    clearLeftovers(helper);
                    helper.succeed();
                    return;
                }
            }
        }
        helper.fail("the wounded suit must retreat and throw its flail");
    }

    /** 狭窄空间内无法后退时，持链锤者应以普通近战攻击目标。 */
    @GameTest(template = "ddt_large")
    public static void woundedFlailCanFightWhenCornered(GameTestHelper helper) {
        BlockPos from = new BlockPos(16, 4, 16);
        clearLeftovers(helper);
        for (int dy = 0; dy < 3; dy++) {
            for (int dx = -1; dx <= 3; dx++) {
                helper.setBlock(from.offset(dx, dy, -1), Blocks.STONE);
                helper.setBlock(from.offset(dx, dy, 1), Blocks.STONE);
            }
            helper.setBlock(from.offset(-1, dy, 0), Blocks.STONE);
            helper.setBlock(from.offset(3, dy, 0), Blocks.STONE);
        }
        Mob target = helper.spawnWithNoFreeWill(EntityType.COW, from.offset(2, 0, 0));
        LivingArmorEntity armor =
                supportFighter(helper, from, target, TFItems.BLOCK_AND_CHAIN.get(), from.offset(1, 0, 0));
        float health = target.getHealth();
        for (int i = 0; i < 50 && target.getHealth() == health; i++) {
            armor.tick();
        }
        helper.assertTrue(target.getHealth() < health, "a cornered suit must use a melee strike");
        helper.assertTrue(
                helper.getLevel()
                        .getEntitiesOfClass(ChainBlock.class, helper.getBounds())
                        .isEmpty(),
                "a cornered suit must not throw a flail below the minimum distance");
        clearLeftovers(helper);
        helper.succeed();
    }

    private static LivingArmorEntity supportFighter(GameTestHelper helper, BlockPos from, Mob target, Item weapon) {
        return supportFighter(helper, from, target, weapon, from.offset(0, 0, 3));
    }

    private static LivingArmorEntity supportFighter(
            GameTestHelper helper, BlockPos from, Mob target, Item weapon, BlockPos allyPos) {
        for (int dx = -6; dx <= 4; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                helper.setBlock(from.offset(dx, -1, dz), Blocks.STONE);
            }
        }
        LivingArmorEntity armor = spawnImmobile(helper.getLevel(), helper.absolutePos(from));
        armor.setNoGravity(false);
        armor.setHealth(14.0F);
        armor.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weapon));
        Zombie ally = brawlerInFront(helper.getLevel(), helper.absolutePos(allyPos));
        ally.setTarget(target);
        return armor;
    }

    /**
     * 斧头在下落那一下打出暴击：伤害 ×1.5，平地打不出
     *
     * <p>「起跳 → 下落 → 劈」这条链在用例里只验结算那一半：把一只摆在空中、给它一个非零的
     * {@code fallDistance}，再对比它和平地那只打同一只靶子的伤害
     */
    @GameTest(template = "ddt_empty")
    public static void axeCritMultipliesDamage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        BlockPos origin = helper.absolutePos(new BlockPos(3, 4, 3));
        LivingArmorEntity grounded = spawnImmobile(level, origin);
        LivingArmorEntity falling = spawnImmobile(level, origin.offset(0, 3, 0));
        LivingArmorEntity plainVictim = spawnImmobile(level, origin.offset(0, 0, 2));
        LivingArmorEntity critVictim = spawnImmobile(level, origin.offset(0, 3, 2));
        grounded.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_AXE));
        falling.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_AXE));
        helper.runAfterDelay(2, () -> {
            grounded.fallDistance = 0.0F;
            falling.fallDistance = 1.0F;
            helper.assertFalse(grounded.isCritAttack(), "a grounded hit must not crit");
            helper.assertTrue(falling.isCritAttack(), "a hit while falling must crit");
            float plainBefore = plainVictim.getHealth();
            float critBefore = critVictim.getHealth();
            grounded.attackTarget(plainVictim);
            falling.attackTarget(critVictim);
            float plain = plainBefore - plainVictim.getHealth();
            float crit = critBefore - critVictim.getHealth();
            helper.assertTrue(plain > 0.0F, "a plain axe hit must do damage, got " + plain);
            helper.assertTrue(
                    Math.abs(crit - plain * 1.5F) < 0.01F,
                    "a crit must do 1.5x the plain damage: plain " + plain + ", crit " + crit);
            grounded.discard();
            falling.discard();
            plainVictim.discard();
            critVictim.discard();
            helper.succeed();
        });
    }

    /**
     * 挥击间隔与主手武器挂钩，而且不会把服务端崩掉
     *
     * <p>这条是崩溃的回归用例：{@code ATTACK_SPEED} 不在 {@code LivingEntity} 的基础属性表里
     * （原版生物不需要攻击冷却），漏掉它时 {@code getAttributeValue} 直接抛
     * {@code Can't find attribute minecraft:generic.attack_speed}，第一次挥击就把存档崩了
     *
     * <p>装备的属性修饰符要等实体的下一次 tick 才结算，所以先让它在世界里跑两拍再看
     */
    @GameTest(template = "ddt_empty")
    public static void weaponDrivesTheSwingInterval(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearLeftovers(helper);
        BlockPos origin = helper.absolutePos(new BlockPos(3, 4, 3));
        LivingArmorEntity attacker = spawnImmobile(level, origin);
        LivingArmorEntity victim = spawnImmobile(level, origin.offset(0, 0, 2));
        attacker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        helper.runAfterDelay(2, () -> {
            double speed = attacker.getAttributeValue(Attributes.ATTACK_SPEED);
            helper.assertTrue(
                    Math.abs(speed - 1.6D) < 1.0E-4D,
                    "a diamond sword must take the attack speed from 4.0 down to 1.6, got " + speed);
            helper.assertTrue(
                    attacker.attackInterval() == 13,
                    "a 1.6 attack speed weapon swings every 13 ticks, got " + attacker.attackInterval());
            float before = victim.getHealth();
            attacker.doHurtTarget(victim);
            helper.assertTrue(
                    victim.getHealth() < before,
                    "a melee swing must damage the target, health went " + before + " -> " + victim.getHealth());
            attacker.discard();
            victim.discard();
            helper.succeed();
        });
    }

    /**
     * 先把自己这片场地里的生物清干净
     *
     * <p>gametest 的世界是<b>跨轮次持久化</b>的：上一轮留下的实体这一轮还在原地，可能多挡下一发链锤、
     * 也可能被当成「身边的靠山」扫进结果里。只清模板范围内（自己这一格），碰不到隔壁用例
     */
    private static void clearLeftovers(GameTestHelper helper) {
        for (Mob leftover : helper.getLevel().getEntitiesOfClass(Mob.class, helper.getBounds())) {
            leftover.discard();
        }
    }

    /** 一只不进世界的活盔甲：只摆位置，不给重力，也不让它自己走 */
    private static LivingArmorEntity spawnImmobile(ServerLevel level, BlockPos pos) {
        LivingArmorEntity armor = LivingArmor.LIVING_ARMOR.get().create(level);
        if (armor == null) {
            throw new IllegalStateException("living_armor could not be created");
        }
        armor.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
        armor.setNoGravity(true);
        armor.setPersistenceRequired();
        level.addFreshEntity(armor);
        return armor;
    }

    private static String path(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }

    private LivingArmorTests() {}
}
