package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.creature.surface.StringEntity;
import com.dawnduskterminal.modules.creature.surface.content.Strings;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import com.dawnduskterminal.modules.material.content.CanopyBoat;
import com.dawnduskterminal.modules.material.entity.CanopyBoatEntity;
import com.dawnduskterminal.registry.DamageTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * 「弦」的数值 液面判定与移动
 *
 * <p>姿态与渲染是客户端的事，这里只钉住服务端看得见的部分：变种属性、四类免疫、
 * 液面识别、近战不产生击退，以及贴着液面滑行时「每 tick 都推」与「推进量跟速度属性走」
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class StringEntityTests {
    @GameTest(template = "ddt_empty")
    public static void variantStatsScaleWithGeometry(GameTestHelper helper) {
        StringEntity small = new StringEntity(Strings.STRING.get(), helper.getLevel());
        small.setVariant(false, 1.0F);
        helper.assertTrue(
                close(small.getMaxHealth(), 60.0F), "small string must have 60 health, got " + small.getMaxHealth());
        helper.assertTrue(
                close((float) small.getAttributeValue(Attributes.ATTACK_DAMAGE), 10.0F),
                "small string must have 10 attack");

        StringEntity large = new StringEntity(Strings.STRING.get(), helper.getLevel());
        large.setVariant(true, 1.0F);
        helper.assertTrue(
                close(large.getMaxHealth(), 150.0F),
                "large string must scale health by 2.5, got " + large.getMaxHealth());
        helper.assertTrue(
                close((float) large.getAttributeValue(Attributes.ATTACK_DAMAGE), 25.0F),
                "large string must scale attack by 2.5");
        helper.assertTrue(large.getBbWidth() > small.getBbWidth(), "large string must have a larger hitbox");

        StringEntity offset = new StringEntity(Strings.STRING.get(), helper.getLevel());
        offset.setVariant(false, 1.1F);
        helper.assertTrue(
                close(offset.getMaxHealth(), 66.0F),
                "random size offset must scale health, got " + offset.getMaxHealth());
        helper.succeed();
    }

    /**
     * 体型越大移速越快：大型基准是小型的 1.35 倍，同一档里随机体型也一起乘
     */
    @GameTest(template = "ddt_empty")
    public static void speedGrowsWithSize(GameTestHelper helper) {
        StringEntity small = variant(helper, false, 1.0F);
        StringEntity large = variant(helper, true, 1.0F);
        StringEntity bigger = variant(helper, false, 1.15F);

        double smallSpeed = small.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double largeSpeed = large.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double biggerSpeed = bigger.getAttributeValue(Attributes.MOVEMENT_SPEED);

        helper.assertTrue(smallSpeed > 0.34D, "base speed must be above the old 0.34, got " + smallSpeed);
        helper.assertTrue(
                largeSpeed > smallSpeed,
                "a large string must be faster than a small one, got " + largeSpeed + " vs " + smallSpeed);
        helper.assertTrue(
                biggerSpeed > smallSpeed,
                "a bigger individual must be faster, got " + biggerSpeed + " vs " + smallSpeed);
        helper.assertTrue(
                Math.abs(small.getAttributeValue(Attributes.FLYING_SPEED) - smallSpeed) < 1.0E-9D
                        && Math.abs(large.getAttributeValue(Attributes.FLYING_SPEED) - largeSpeed) < 1.0E-9D,
                "FLYING_SPEED must carry the same value as MOVEMENT_SPEED");
        helper.succeed();
    }

    /**
     * 滑行型只索敌脚边一格就有液体的玩家
     *
     * <p>两格以外的岸边玩家打不到，索敌了也只会被遛，所以直接放弃
     */
    @GameTest(template = "ddt_empty")
    public static void preyMustTouchTheFluid(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 1, 2), UnstableLiquid.BLOCK.get());
        StringEntity glider = variant(helper, false, 1.0F);
        glider.setKind(StringEntity.Kind.SURFACE);

        helper.assertTrue(
                glider.isValidPrey(playerAt(helper, new BlockPos(3, 1, 2))),
                "a player with portal fluid one block from its feet must be valid prey");
        helper.assertTrue(
                glider.isValidPrey(playerAt(helper, new BlockPos(2, 1, 2))),
                "a player standing in the fluid must be valid prey");
        helper.assertFalse(
                glider.isValidPrey(playerAt(helper, new BlockPos(4, 1, 2))),
                "a player two blocks inland must not be targeted");
        helper.succeed();
    }

    /**
     * 两种新变种的索敌范围：飞行型不看流体，游动型只打水里；另外谁都不打非玩家
     */
    @GameTest(template = "ddt_empty")
    public static void variantPreyRanges(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 1, 2), UnstableLiquid.BLOCK.get());
        StringEntity flyer = variant(helper, false, 1.0F);
        flyer.setKind(StringEntity.Kind.FLYER);
        StringEntity swimmer = variant(helper, false, 1.0F);
        swimmer.setKind(StringEntity.Kind.SWIMMER);

        Player inFluid = playerAt(helper, new BlockPos(2, 1, 2));
        Player onShore = playerAt(helper, new BlockPos(8, 1, 8));
        Player inAir = playerAt(helper, new BlockPos(5, 8, 5));

        helper.assertTrue(
                flyer.isValidPrey(onShore), "the flyer must target shore players, the fluid rule does not apply to it");
        helper.assertTrue(flyer.isValidPrey(inFluid), "the flyer must target players in the fluid");
        helper.assertTrue(flyer.isValidPrey(inAir), "the flyer must target airborne players");
        helper.assertTrue(swimmer.isValidPrey(inFluid), "the swimmer must target players in the fluid");
        helper.assertFalse(swimmer.isValidPrey(onShore), "the swimmer must ignore players standing on dry land");

        Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(zombie != null, "zombie entity type must create");
        helper.assertFalse(
                flyer.isValidPrey(zombie) || swimmer.isValidPrey(zombie),
                "no string variant may target anything but a player");
        helper.succeed();
    }

    /**
     * 苍穹船及其乘员不受「弦」主动敌视，船体也不会被「弦」打伤。
     *
     * <p>飞行型本来不看流体条件，所以先在船外确认它是合法目标，再让同一目标上船，
     * 断言索敌、攻击许可与实际伤害三处都改为拒绝，并确认目标栏被清空。
     * 乘员主动攻击后，只对该乘员解除保护。
     */
    @GameTest(template = "ddt_empty")
    public static void canopyBoatAndRidersAreNotPrey(GameTestHelper helper) {
        StringEntity flyer = variant(helper, false, 1.0F);
        flyer.setKind(StringEntity.Kind.FLYER);
        BlockPos absolute = helper.absolutePos(new BlockPos(4, 2, 4));
        flyer.moveTo(absolute.getX() + 0.5D, absolute.getY(), absolute.getZ() + 0.5D, 0.0F, 0.0F);
        helper.getLevel().addFreshEntity(flyer);

        Player rider = playerAt(helper, new BlockPos(8, 1, 8));
        helper.assertTrue(flyer.isValidPrey(rider), "a player outside the boat must be valid prey");

        CanopyBoatEntity boat = helper.spawn(CanopyBoat.CANOPY_BOAT_ENTITY.get(), 4, 2, 4);
        helper.assertTrue(rider.startRiding(boat), "the player must board the canopy boat");
        helper.assertTrue(rider.getRootVehicle() == boat, "the player must sit on the canopy boat");

        helper.assertFalse(flyer.isValidPrey(rider), "a rider on the canopy boat must not be prey");
        helper.assertFalse(flyer.canAttack(rider), "the string must not be allowed to attack a canopy boat rider");
        float riderHealth = rider.getHealth();
        helper.assertFalse(flyer.doHurtTarget(rider), "the string must not hurt a canopy boat rider");
        helper.assertTrue(rider.getHealth() == riderHealth, "the rider must keep its health");

        helper.assertFalse(flyer.doHurtTarget(boat), "the string must not hurt the canopy boat itself");
        helper.assertTrue(boat.getDamage() == 0.0F, "the canopy boat must stay undamaged, got " + boat.getDamage());

        flyer.setTarget(rider);
        flyer.tick();
        helper.assertFalse(flyer.getTarget() == rider, "the string must drop a target protected by the canopy boat");

        helper.assertTrue(
                flyer.hurt(helper.getLevel().damageSources().playerAttack(rider), 1.0F),
                "the rider's attack must damage the string");
        helper.assertTrue(flyer.isValidPrey(rider), "the string may retaliate against the rider that attacked it");
        helper.assertTrue(flyer.canAttack(rider), "the string may attack the rider that attacked it");
        flyer.setTarget(rider);
        flyer.tick();
        helper.assertTrue(flyer.getTarget() == rider, "the string must keep the rider that attacked it");
        float beforeRetaliation = rider.getHealth();
        helper.assertTrue(flyer.doHurtTarget(rider), "the string must be able to hurt the rider that attacked it");
        helper.assertTrue(rider.getHealth() < beforeRetaliation, "the retaliatory hit must hurt the rider");

        flyer.discard();
        rider.discard();
        boat.discard();
        helper.succeed();
    }

    /**
     * 滑行型挨重击会裂成一对：一低空飞行型 + 一游动型，自己消失
     *
     * <p>概率是 10%，所以把血量顶到一万再连打三百下：一次都不裂的概率约 2e-14，
     * 用它当确定性判据足够。每下之前把 {@code invulnerableTime} 清零——原版受击后有 20 tick 无敌帧，
     * 不清零的话同一 tick 里第二下起全被吃掉，等于只打了一下
     */
    @GameTest(template = "ddt_empty")
    public static void heavyDamageSplitsIntoPair(GameTestHelper helper) {
        StringEntity original = variant(helper, false, 1.0F);
        original.setKind(StringEntity.Kind.SURFACE);
        original.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000.0D);
        original.setHealth(10000.0F);
        BlockPos at = helper.absolutePos(new BlockPos(4, 1, 4));
        original.moveTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, 0.0F, 0.0F);
        helper.getLevel().addFreshEntity(original);

        DamageSource heavy = helper.getLevel().damageSources().generic();
        for (int i = 0; i < 300 && !original.isRemoved(); i++) {
            original.invulnerableTime = 0;
            original.hurt(heavy, 3.0F);
        }
        helper.assertTrue(original.isRemoved(), "a heavy hit must eventually split the surface string in two");

        List<StringEntity> found =
                new ArrayList<>(helper.getLevel().getEntitiesOfClass(StringEntity.class, new AABB(at).inflate(6.0D)));
        boolean hasFlyer = found.stream().anyMatch(entity -> entity.getKind() == StringEntity.Kind.FLYER);
        boolean hasSwimmer = found.stream().anyMatch(entity -> entity.getKind() == StringEntity.Kind.SWIMMER);
        helper.assertTrue(
                hasFlyer && hasSwimmer,
                "the split must leave one flyer and one swimmer, got " + found.size() + " string(s)");
        helper.succeed();
    }

    /** 2 点及以下的伤害不触发分裂：连着打十下，形态不变 */
    @GameTest(template = "ddt_empty")
    public static void lightDamageNeverSplits(GameTestHelper helper) {
        StringEntity string = variant(helper, false, 1.0F);
        string.setKind(StringEntity.Kind.SURFACE);
        string.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000.0D);
        string.setHealth(10000.0F);
        BlockPos at = helper.absolutePos(new BlockPos(4, 1, 4));
        string.moveTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, 0.0F, 0.0F);
        helper.getLevel().addFreshEntity(string);

        DamageSource light = helper.getLevel().damageSources().generic();
        for (int i = 0; i < 10; i++) {
            string.invulnerableTime = 0;
            string.hurt(light, 2.0F);
        }
        helper.assertTrue(
                !string.isRemoved() && string.getKind() == StringEntity.Kind.SURFACE,
                "damage of 2 or less must never split the string");
        helper.succeed();
    }

    /**
     * 变种装的确实是原版那两套运动系统
     *
     * <p>飞行型必须拿到 {@code FlyingMoveControl} 与 {@code FlyingPathNavigation}（蜜蜂用的同一对），
     * 游动型不能是飞行那套；三个变种的控制器互不相同，说明 {@code applyKind} 真的按变种换过
     */
    @GameTest(template = "ddt_empty")
    public static void variantsUseVanillaMovement(GameTestHelper helper) {
        StringEntity glider = variant(helper, false, 1.0F);
        glider.setKind(StringEntity.Kind.SURFACE);
        StringEntity flyer = variant(helper, false, 1.0F);
        flyer.setKind(StringEntity.Kind.FLYER);
        StringEntity swimmer = variant(helper, false, 1.0F);
        swimmer.setKind(StringEntity.Kind.SWIMMER);

        helper.assertTrue(
                flyer.getMoveControl() instanceof FlyingMoveControl,
                "the flyer must fly on vanilla FlyingMoveControl, got "
                        + flyer.getMoveControl().getClass().getSimpleName());
        helper.assertTrue(
                flyer.getNavigation() instanceof FlyingPathNavigation, "the flyer must path with FlyingPathNavigation");
        helper.assertTrue(
                !(swimmer.getMoveControl() instanceof FlyingMoveControl),
                "the swimmer must not use the flying control");
        helper.assertTrue(
                glider.getMoveControl() != flyer.getMoveControl()
                        && glider.getMoveControl() != swimmer.getMoveControl()
                        && swimmer.getMoveControl() != flyer.getMoveControl(),
                "each variant must get its own control");
        helper.succeed();
    }

    /**
     * 刷怪蛋只认不稳定液体
     *
     * <p>蛋的三条发放路径（点方块、点流体、发射器）最后都走 {@link StringEntity#canSpawnAt}，
     * 这里钉判定本身：落点是流体、或落点下方是流体才算数，干地上直接拒
     */
    @GameTest(template = "ddt_empty")
    public static void spawnEggOnlyOnUnstableLiquid(GameTestHelper helper) {
        BlockPos fluid = helper.absolutePos(new BlockPos(3, 1, 3));
        helper.setBlock(new BlockPos(3, 1, 3), UnstableLiquid.BLOCK.get());
        BlockPos shore = helper.absolutePos(new BlockPos(9, 1, 9));

        helper.assertTrue(
                StringEntity.canSpawnAt(helper.getLevel(), fluid),
                "a spawn egg must be accepted inside the portal fluid");
        helper.assertTrue(
                StringEntity.canSpawnAt(helper.getLevel(), fluid.above()),
                "a spawn egg must be accepted in the air right above the portal fluid");
        helper.assertFalse(
                StringEntity.canSpawnAt(helper.getLevel(), shore), "a spawn egg must be refused on dry land");
        helper.succeed();
    }

    private static StringEntity variant(GameTestHelper helper, boolean large, float scale) {
        StringEntity entity = new StringEntity(Strings.STRING.get(), helper.getLevel());
        entity.setVariant(large, scale);
        return entity;
    }

    /** 站（或悬）在相对坐标 {@code relative} 上的模拟玩家，生存模式 */
    private static Player playerAt(GameTestHelper helper, BlockPos relative) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos absolute = helper.absolutePos(relative);
        player.moveTo(absolute.getX() + 0.5D, absolute.getY(), absolute.getZ() + 0.5D);
        return player;
    }

    /**
     * 飞行型不吃重力也不吃摔伤（照 {@code FlyingMob}）
     *
     * <p>先把 {@code noGravity} 故意关掉——模拟重力标记被读档/NBT/别的代码改掉的情况：
     * 照 {@code FlyingMob#travel} 的写法，没有输入时它一格都不该动；然后每 tick 硬压着它往下砸，
     * 落到石头上时 {@code fallDistance} 必须是 0、血量必须不变（{@code checkFallDamage} 空实现）
     */
    @GameTest(template = "ddt_empty")
    public static void flyerIgnoresGravityAndFallDamage(GameTestHelper helper) {
        helper.setBlock(new BlockPos(4, 2, 4), Blocks.STONE);
        StringEntity flyer = variant(helper, false, 1.0F);
        flyer.setKind(StringEntity.Kind.FLYER);
        flyer.setNoGravity(false);
        BlockPos at = helper.absolutePos(new BlockPos(4, 3, 4));
        flyer.moveTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, 0.0F, 0.0F);
        helper.getLevel().addFreshEntity(flyer);

        double startY = flyer.getY();
        for (int i = 0; i < 20; i++) {
            flyer.travel(Vec3.ZERO);
        }
        helper.assertTrue(
                Math.abs(flyer.getY() - startY) < 1.0E-6D,
                "the flyer must not sink with no input, moved " + (flyer.getY() - startY));

        float health = flyer.getHealth();
        flyer.setSpeed(0.8F);
        for (int i = 0; i < 40 && !flyer.onGround(); i++) {
            flyer.travel(new Vec3(0.0D, -1.0D, 0.0D));
        }
        helper.assertTrue(flyer.onGround(), "the flyer must have landed on the stone floor");
        helper.assertTrue(
                flyer.fallDistance <= 0.0F, "the flyer must not accumulate fall distance, got " + flyer.fallDistance);
        helper.assertTrue(
                flyer.getHealth() == health,
                "the flyer must take no fall damage, health went from " + health + " to " + flyer.getHealth());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void immunities(GameTestHelper helper) {
        StringEntity string = new StringEntity(Strings.STRING.get(), helper.getLevel());
        string.setVariant(false, 1.0F);
        helper.assertTrue(string.fireImmune(), "string must be fire immune");
        helper.assertTrue(
                !string.canBeAffected(new MobEffectInstance(MobEffects.POISON)), "string must ignore potion effects");
        helper.assertTrue(
                string.isInvulnerableTo(helper.getLevel().damageSources().source(DamageTypeRegistry.STABILITY)),
                "portal fluid damage must not hurt string");
        helper.assertTrue(
                !string.isPushable() && !string.isPushedByFluid(),
                "string must ignore entity pushing and fluid currents");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void surfaceIsTheOpenFaceOfUnstableLiquid(GameTestHelper helper) {
        BlockPos fluid = new BlockPos(2, 1, 2);
        helper.setBlock(fluid, UnstableLiquid.BLOCK.get());
        // 结构坐标是相对的 静态工具方法吃的是世界坐标
        BlockPos absolute = helper.absolutePos(fluid);
        // 1.21 的源流体高度是 8/9 格，不是整块
        double expected = absolute.getY()
                + helper.getLevel().getFluidState(absolute).getHeight(helper.getLevel(), absolute)
                + StringEntity.SURFACE_OFFSET;
        int nearY = absolute.getY() + 1;
        double surface = StringEntity.findFluidSurface(helper.getLevel(), absolute.getX(), absolute.getZ(), nearY);
        helper.assertTrue(
                !Double.isNaN(surface) && Math.abs(surface - expected) < 1.0E-4D,
                "open portal fluid must expose a surface just above the fluid, got " + surface);

        helper.setBlock(fluid.above(), Blocks.STONE);
        double covered = StringEntity.findFluidSurface(helper.getLevel(), absolute.getX(), absolute.getZ(), nearY);
        helper.assertTrue(Double.isNaN(covered), "a sealed aquifer must not count as a surface, got " + covered);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void meleeDoesNotKnockBack(GameTestHelper helper) {
        StringEntity attacker = new StringEntity(Strings.STRING.get(), helper.getLevel());
        attacker.setVariant(false, 1.0F);
        StringEntity victim = new StringEntity(Strings.STRING.get(), helper.getLevel());
        victim.setVariant(false, 1.0F);
        victim.setDeltaMovement(0.5D, 0.0D, 0.5D);

        float before = victim.getHealth();
        helper.assertTrue(attacker.doHurtTarget(victim), "attack must land");
        helper.assertTrue(victim.getHealth() < before, "attack must deal damage");
        helper.assertTrue(
                Math.abs(victim.getDeltaMovement().x) < 1.0E-6D && Math.abs(victim.getDeltaMovement().z) < 1.0E-6D,
                "attack must not add horizontal knockback");
        helper.succeed();
    }

    /**
     * 移动：目标点在够远的地方时，控制器每 tick 都推一次
     *
     * <p>钉的是「一直推」。原版 {@code MoveControl} 一进 {@code MOVE_TO} 就把自己改回 {@code WAIT}
     * —— 它假设行为层每 tick 都重给一次目标点（{@code PathNavigation} 正是这么做的），而这里的行为
     * 每 8 到 17 tick 才给一次。照抄原版就变成「推一 tick、滑一程」：30 tick 只走 0.2 格上下，
     * 肉眼是原地打转
     *
     * <p>这里不走实体自己的 {@code tick()}：行为层会随机换目标点，行程就不可复现。手动跑
     * 「控制器写速度 → 走一遍原版 air 分支」两个动作，等价于 {@code Mob#serverAiStep} 里那两步
     */
    @GameTest(template = "ddt_empty")
    public static void thrustsEveryTickUntilArrival(GameTestHelper helper) {
        StringEntity string = hoveringString(helper, new BlockPos(3, 1, 3));
        double startX = string.getX();
        double startZ = string.getZ();
        BlockPos target = helper.absolutePos(new BlockPos(13, 1, 13));
        string.getMoveControl().setWantedPosition(target.getX(), string.getY(), target.getZ(), 1.15D);

        for (int i = 0; i < 30; i++) {
            glideOneTick(string);
        }

        double dx = string.getX() - startX;
        double dz = string.getZ() - startZ;
        double travelled = Math.sqrt(dx * dx + dz * dz);
        helper.assertTrue(
                travelled >= 2.5D,
                "the move control must thrust every tick until arrival, 30 ticks gave only " + travelled + " blocks");
        helper.succeed();
    }

    /** 到达巡航目标后，当刻继续推进。 */
    @GameTest(template = "ddt_empty")
    public static void keepsMovingAfterArrival(GameTestHelper helper) {
        BlockPos center = new BlockPos(8, 1, 8);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-5, 0, -5), center.offset(5, 0, 5))) {
            helper.setBlock(pos, UnstableLiquid.BLOCK.get());
        }
        StringEntity string = hoveringString(helper, center);
        string.getMoveControl().setWantedPosition(string.getX() + 0.2D, string.getY(), string.getZ(), 1.15D);
        for (int i = 0; i < 20; i++) {
            Vec3 previous = string.position();
            glideOneTick(string);
            helper.assertTrue(
                    string.position().distanceToSqr(previous) > 1.0E-6D,
                    "the glider must continue moving on tick " + i);
        }
        helper.succeed();
    }

    /**
     * 空中推进量取自速度属性，不是原版那个常量
     *
     * <p>{@code LivingEntity#getFlyingSpeed} 对非玩家操控的生物返回恒定的 0.02，
     * 速度属性完全不参与，于是大小变种的差异与「追击比巡航快」那一档全部失效。
     * 这条用移动速度翻倍做对照：推进量应当跟着翻倍；实现写死常量时两个值是 1:1
     */
    @GameTest(template = "ddt_empty")
    public static void airThrustFollowsMovementSpeed(GameTestHelper helper) {
        double normal = firstTickGlide(helper, new BlockPos(3, 1, 3), 1.0D);
        double doubled = firstTickGlide(helper, new BlockPos(12, 1, 12), 2.0D);
        helper.assertTrue(normal > 0.0D, "the string must move at all, got " + normal);
        double ratio = doubled / normal;
        helper.assertTrue(
                Math.abs(ratio - 2.0D) < 0.05D,
                "air thrust must scale with MOVEMENT_SPEED, moving twice as fast gave ratio " + ratio);
        helper.succeed();
    }

    /**
     * 弦不占 {@code CREATURE} 的刷怪名额
     *
     * <p>原版按类别统计加载中的生物，{@code CREATURE} 的上限是 {@code 10 × 可刷怪区块数 / 289}，
     * 单玩家约十只，动物与弦共用这一份。弦自己已经有 {@code StringSpawner} 的 5 只上限，
     * 若再占名额，动物就会被挤掉。这里钉住三条：类别仍是 {@code CREATURE}、
     * 递给刷怪计数时按 {@code MISC} 剔除、其余情形仍按类别走
     */
    @GameTest(template = "ddt_empty")
    public static void stringsStayOutOfTheCreatureSpawnBudget(GameTestHelper helper) {
        StringEntity string = new StringEntity(Strings.STRING.get(), helper.getLevel());
        helper.assertTrue(
                Strings.STRING.get().getCategory() == MobCategory.CREATURE,
                "the string stays a creature, its despawn distance and friendly flag come from that category");
        helper.assertTrue(
                string.getClassification(true) == MobCategory.MISC,
                "the string must not be counted under the creature cap, or it starves animals");
        helper.assertTrue(
                string.getClassification(false) == MobCategory.CREATURE,
                "outside the spawn-count question the string is still classified as a creature");
        helper.succeed();
    }

    /** 造一只站在 {@code relative} 处、不上行为层、没有初速的「弦」 */
    private static StringEntity hoveringString(GameTestHelper helper, BlockPos relative) {
        StringEntity string = new StringEntity(Strings.STRING.get(), helper.getLevel());
        string.setVariant(false, 1.0F);
        BlockPos absolute = helper.absolutePos(relative);
        string.moveTo(absolute.getX() + 0.5D, absolute.getY(), absolute.getZ() + 0.5D, 0.0F, 0.0F);
        string.setNoGravity(true);
        string.setDeltaMovement(Vec3.ZERO);
        return string;
    }

    /**
     * 一个 tick 的推进，顺序与原版一致
     *
     * <p>先是 {@code Mob#serverAiStep} 末尾的 {@code moveControl.tick()}（写 speed 与 zza），
     * 再是 {@code LivingEntity#aiStep} 末尾的 {@code travel}；那之前原版把 zza 乘了 0.98
     */
    private static void glideOneTick(StringEntity string) {
        string.getMoveControl().tick();
        string.travel(new Vec3(0.0D, 0.0D, string.zza * 0.98F));
    }

    /** 只跑第一个 tick 的位移，用来比较不同速度属性下的推进量 */
    private static double firstTickGlide(GameTestHelper helper, BlockPos relative, double speedScale) {
        StringEntity string = hoveringString(helper, relative);
        string.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.34D * speedScale);
        double startX = string.getX();
        double startZ = string.getZ();
        string.getMoveControl().setWantedPosition(startX + 6.0D, string.getY(), startZ, 1.15D);
        glideOneTick(string);
        double dx = string.getX() - startX;
        double dz = string.getZ() - startZ;
        return Math.sqrt(dx * dx + dz * dz);
    }

    @GameTest(template = "ddt_empty")
    public static void swimmerAndFlyerStartCruisingImmediately(GameTestHelper helper) {
        BlockPos center = new BlockPos(8, 4, 8);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-5, -2, -5), center.offset(5, 0, 5))) {
            helper.setBlock(pos, UnstableLiquid.BLOCK.get());
        }
        for (StringEntity.Kind kind : List.of(StringEntity.Kind.SWIMMER, StringEntity.Kind.FLYER)) {
            BlockPos start = kind == StringEntity.Kind.SWIMMER ? center.below() : center.above(3);
            StringEntity string = hoveringString(helper, start);
            string.setKind(kind);
            for (int step = 0; step < 12; step++) {
                Vec3 before = string.position();
                glideOneTick(string);
                helper.assertTrue(
                        string.position().distanceToSqr(before) > 1.0E-6D,
                        kind + " must continue moving on tick " + step);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void allVariantsIgnorePreviousVelocity(GameTestHelper helper) {
        for (StringEntity.Kind kind : StringEntity.Kind.values()) {
            StringEntity string = hoveringString(helper, new BlockPos(8, 5, 8));
            string.setKind(kind);
            string.setYRot(0.0F);
            string.setSpeed(0.8F);
            string.setDeltaMovement(1.5D, 1.5D, -1.5D);
            Vec3 start = string.position();
            string.travel(new Vec3(0.0D, 0.0D, 1.0D));
            Vec3 displacement = string.position().subtract(start);
            helper.assertTrue(
                    Math.abs(displacement.x) < 1.0E-6D && Math.abs(displacement.y) < 1.0E-6D && displacement.z > 0.0D,
                    kind + " must move only in its newly requested direction");
        }
        helper.succeed();
    }

    private static boolean close(float value, float expected) {
        return Math.abs(value - expected) < 1.0E-3F;
    }

    /**
     * 雨停之后，雨天刷出来的飞行型自行消散
     *
     * <p>测试维度不是晨昏线，{@code ChronoRain#isRainy} 在这里恒为假，等价于「此刻是晴天」，
     * 正好用来钉住收场规则：宽限期内不动，够时间就消散。脚下一格液体都没有，
     * 所以它归不了位，只能走消散那一条
     */
    @GameTest(template = "ddt_empty")
    public static void rainSpawnedFlyerVanishesWhenWeatherClears(GameTestHelper helper) {
        StringEntity flyer = hoveringString(helper, new BlockPos(8, 6, 8));
        flyer.setKind(StringEntity.Kind.FLYER);
        flyer.setRainSpawned(true);
        helper.getLevel().addFreshEntity(flyer);

        for (int tick = 0; tick < StringEntity.RAIN_CLEAR_GRACE_TICKS - 1; tick++) {
            flyer.tick();
        }
        helper.assertFalse(flyer.isRemoved(), "宽限期没走完之前不得消散");

        flyer.tick();
        helper.assertTrue(flyer.isRemoved(), "宽限期一过，头顶没有液体的雨天飞行型必须自行消散");
        helper.succeed();
    }

    /** 不是雨天刷出来的飞行型不受影响：晴天照旧悬在液面上空 */
    @GameTest(template = "ddt_empty")
    public static void ordinaryFlyerSurvivesClearWeather(GameTestHelper helper) {
        StringEntity flyer = hoveringString(helper, new BlockPos(8, 6, 8));
        flyer.setKind(StringEntity.Kind.FLYER);
        helper.getLevel().addFreshEntity(flyer);

        for (int tick = 0; tick < StringEntity.RAIN_CLEAR_GRACE_TICKS * 2; tick++) {
            flyer.tick();
        }
        helper.assertFalse(flyer.isRemoved(), "没有雨天出生标记的飞行型不得凭空消失");
        helper.assertFalse(flyer.isRainSpawned(), "普通飞行型不该带上雨天标记");
        helper.succeed();
    }

    /**
     * 归位成功就转成普通飞行型
     *
     * <p>脚下铺一格不稳定液体，身体按高度图算出的液面高度精确摆在盘旋高度上：
     * 第一个 tick 就应当摘掉雨天标记，之后再走多少 tick 都不消散。
     *
     * <p>必须声明 {@code skyAccess = true}：不声明时框架会在结构顶上盖一层屏障，
     * {@code WORLD_SURFACE} 量到的是那层屏障，高度图就找不到液面了
     */
    @GameTest(template = "ddt_empty", skyAccess = true)
    public static void rainFlyerTurnsOrdinaryOnceHome(GameTestHelper helper) {
        helper.setBlock(new BlockPos(8, 1, 8), UnstableLiquid.BLOCK.get());
        ServerLevel level = helper.getLevel();
        BlockPos fluid = helper.absolutePos(new BlockPos(8, 1, 8));
        double surface = StringEntity.findSurfaceByHeightmap(level, fluid.getX(), fluid.getZ());
        helper.assertFalse(
                Double.isNaN(surface),
                "不稳定液体的液面必须能被高度图找到：fluid=" + fluid
                        + " state=" + level.getBlockState(fluid)
                        + " fluidState=" + level.getFluidState(fluid)
                        + " WORLD_SURFACE="
                        + level.getHeight(Heightmap.Types.WORLD_SURFACE, fluid.getX(), fluid.getZ()));

        StringEntity flyer = new StringEntity(Strings.STRING.get(), level);
        flyer.setVariant(false, 1.0F);
        flyer.setKind(StringEntity.Kind.FLYER);
        // 盘旋高度是液面之上两格，见 StringEntity 的 LOW_FLIGHT_HEIGHT
        flyer.moveTo(fluid.getX() + 0.5D, surface + 2.0D, fluid.getZ() + 0.5D, 0.0F, 0.0F);
        flyer.setRainSpawned(true);
        level.addFreshEntity(flyer);
        helper.assertTrue(flyer.isHoveringOverFluid(), "起点必须算作停在液面上空");

        flyer.tick();
        helper.assertFalse(flyer.isRainSpawned(), "回到液面上空后必须转成普通飞行型");

        for (int tick = 0; tick < StringEntity.RAIN_CLEAR_GRACE_TICKS * 2; tick++) {
            flyer.tick();
        }
        helper.assertFalse(flyer.isRemoved(), "转正之后晴天里不得再消散");
        helper.succeed();
    }

    /** 雨天出生标记随存档保留：读档之后照样会收场 */
    @GameTest(template = "ddt_empty")
    public static void rainSpawnedFlagSurvivesReload(GameTestHelper helper) {
        StringEntity flyer = hoveringString(helper, new BlockPos(8, 6, 8));
        flyer.setKind(StringEntity.Kind.FLYER);
        flyer.setRainSpawned(true);
        CompoundTag saved = flyer.saveWithoutId(new CompoundTag());

        StringEntity restored = new StringEntity(Strings.STRING.get(), helper.getLevel());
        restored.load(saved);
        helper.assertTrue(restored.isRainSpawned(), "雨天出生标记必须写进存档并读回来");
        helper.assertTrue(restored.getKind() == StringEntity.Kind.FLYER, "变种也必须跟着读回来");
        helper.succeed();
    }

    /** 验证雨天生成与普通飞行型在各种降水条件下的归位判定。 */
    @GameTest(template = "ddt_empty")
    public static void weatherHoldsOnlyWhereRainFalls(GameTestHelper helper) {
        helper.assertTrue(StringEntity.weatherHolds(true, true, true, false), "雨天刷出的那一批：下雨且这一列落雨就是撑着");
        helper.assertFalse(StringEntity.weatherHolds(true, true, false, false), "雨天刷出的那一批：干群系不给依托");
        helper.assertFalse(StringEntity.weatherHolds(true, true, false, true), "雨天刷出的那一批：寒带不给依托");
        helper.assertFalse(StringEntity.weatherHolds(true, false, true, false), "雨天刷出的那一批：雨停了就不撑");
        helper.assertTrue(StringEntity.weatherHolds(false, false, false, false), "其余飞行型：晴天里干群系照旧");
        helper.assertTrue(StringEntity.weatherHolds(false, true, true, false), "其余飞行型：落雨不算异常");
        helper.assertFalse(StringEntity.weatherHolds(false, true, false, true), "其余飞行型：落雪同样不许悬空");
        helper.succeed();
    }
}
