package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.terrain.block.AbstractSunflowerBlock;
import com.dawnduskterminal.modules.terrain.block.entity.SunflowerBlockEntity;
import com.dawnduskterminal.modules.terrain.content.Sunflowers;
import com.dawnduskterminal.modules.terrain.entity.GhoflowerProjectile;
import com.dawnduskterminal.world.ChronoLineState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 鬼花射弹的伤害曲线与野生鬼花命中
 *
 * <p>钉住三件事：两种射弹在晨昏线上都是 10 点；昼版朝昼侧升到 30 点、朝夜侧降到 0 点；
 * 夜版与昼版按晨昏线镜像对称。另确认野生鬼花发射的射弹没有实体发射者，近距命中玩家会扣血。
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class GhoflowerProjectileTests {
    @GameTest(template = "ddt_empty", batch = "ghoflower_projectile")
    public static void dayDamageRisesTowardsTheDaySide(GameTestHelper helper) {
        assertDamage(helper, false, 0.0D, 10.0F);
        assertDamage(helper, false, 1.0D, 30.0F);
        assertDamage(helper, false, -1.0D, 0.0F);
        assertDamage(helper, false, 0.5D, 20.0F);
        assertDamage(helper, false, -0.5D, 5.0F);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "ghoflower_projectile")
    public static void nightDamageMirrorsTheDayCurve(GameTestHelper helper) {
        assertDamage(helper, true, 0.0D, 10.0F);
        assertDamage(helper, true, -1.0D, 30.0F);
        assertDamage(helper, true, 1.0D, 0.0F);
        assertDamage(helper, true, -0.5D, 20.0F);
        assertDamage(helper, true, 0.5D, 5.0F);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "ghoflower_projectile")
    public static void wildGhoflowerHurtsNearbyPlayer(GameTestHelper helper) throws ReflectiveOperationException {
        ServerLevel level = helper.getLevel();
        BlockPos flowerPos = helper.absolutePos(new BlockPos(2, 2, 4));
        helper.setBlock(new BlockPos(2, 1, 4), Blocks.DIRT);
        boolean night = ChronoLineState.serverLine().param(flowerPos.getX() + 0.5D, flowerPos.getZ() + 0.5D) < 0.0D;
        Block flower = (night ? Sunflowers.LUNAR_GHOFLOWER : Sunflowers.GHOFLOWER).get();
        helper.setBlock(
                new BlockPos(2, 2, 4),
                flower.defaultBlockState()
                        .setValue(AbstractSunflowerBlock.SEGMENT, 0)
                        .setValue(AbstractSunflowerBlock.HEAD, true));
        SunflowerBlockEntity entity = (SunflowerBlockEntity) level.getBlockEntity(flowerPos);

        Player target = helper.makeMockPlayer(GameType.SURVIVAL);
        target.setPos(flowerPos.getX() + 0.5D, flowerPos.getY(), flowerPos.getZ() + 1.5D);
        target.setOldPosAndRot();
        target.invulnerableTime = 0;
        helper.assertTrue(level.addFreshEntity(target), "受击玩家应能加入测试世界。");
        float healthBefore = target.getHealth();

        var beginHunt = SunflowerBlockEntity.class.getDeclaredMethod(
                "beginHunt", ServerLevel.class, BlockPos.class, Player.class);
        beginHunt.setAccessible(true);
        beginHunt.invoke(entity, level, flowerPos, target);
        var projectiles = level.getEntitiesOfClass(GhoflowerProjectile.class, new AABB(flowerPos).inflate(3.0D));
        helper.assertTrue(projectiles.size() == 1, "野生鬼花开火应生成一枚射弹，实际为 " + projectiles.size());
        GhoflowerProjectile projectile = projectiles.getFirst();
        boolean ownerless = projectile.getOwner() == null;
        for (int tick = 0; tick < 6 && !projectile.isRemoved(); tick++) {
            projectile.tick();
        }
        float damagedHealth = target.getHealth();
        projectile.discard();
        target.discard();
        helper.setBlock(new BlockPos(2, 2, 4), Blocks.AIR);
        helper.setBlock(new BlockPos(2, 1, 4), Blocks.AIR);
        helper.assertTrue(ownerless, "野生鬼花射弹不得把目标玩家登记为实体发射者。");
        helper.assertTrue(
                damagedHealth < healthBefore, "近处的野生鬼花射弹应命中玩家并扣血，开火前生命值为 " + healthBefore + "，当前生命值为 " + damagedHealth);
        helper.succeed();
    }

    private static void assertDamage(GameTestHelper helper, boolean night, double param, float expected) {
        float actual = GhoflowerProjectile.damageAt(night, param);
        helper.assertTrue(
                Math.abs(actual - expected) < 1.0E-6F,
                "the " + (night ? "night" : "day") + " projectile at param " + param + " must deal " + expected
                        + ", got " + actual);
    }

    private GhoflowerProjectileTests() {}
}
