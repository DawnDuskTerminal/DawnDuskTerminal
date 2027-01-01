package com.dawnduskterminal.gametest;

import com.dawnduskterminal.progression.BossKind;
import com.dawnduskterminal.progression.BossRematch;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.entity.EnforcedHomePoint;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** 三只暮色森林首领的战利品抽取与再挑战条件。 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class BossRematchTests {
    private BossRematchTests() {}

    @GameTest(template = "ddt_empty")
    public static void trophyInjectTablesRollRandomCounts(GameTestHelper helper) {
        for (BossKind kind : BossKind.values()) {
            String id = BuiltInRegistries.ITEM.getKey(kind.trophy()).getPath();
            String resource = "/data/dawnduskterminal/loot_table/inject/" + id + ".json";
            try (InputStream in = BossRematchTests.class.getResourceAsStream(resource)) {
                helper.assertTrue(in != null, "找不到 " + resource);
                JsonObject json = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8))
                        .getAsJsonObject();
                JsonElement pools = json.get("pools");
                helper.assertTrue(pools != null && pools.getAsJsonArray().size() == 1, resource + " 应只有一个抽取池");
                JsonObject pool = pools.getAsJsonArray().get(0).getAsJsonObject();
                JsonObject rolls = pool.getAsJsonObject("rolls");
                helper.assertTrue(
                        rolls != null
                                && "minecraft:uniform".equals(rolls.get("type").getAsString()),
                        resource + " 的抽取次数应为均匀随机");
                helper.assertTrue(
                        rolls.get("min").getAsDouble() == 1.0D
                                && rolls.get("max").getAsDouble() == 3.0D,
                        resource + " 的抽取次数应为 1 至 3，实际为 " + rolls);
                JsonObject entry = pool.getAsJsonArray("entries").get(0).getAsJsonObject();
                String expected = BuiltInRegistries.ITEM.getKey(kind.trophy()).toString();
                helper.assertTrue(
                        expected.equals(entry.get("name").getAsString()),
                        resource + " 应掉落 " + expected + "，实际为 "
                                + entry.get("name").getAsString());
            } catch (IOException error) {
                throw new AssertionError(resource + " 读不出来", error);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void rematchNeedsOneTrophyAndNearbyPlayer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos relative = new BlockPos(4, 2, 4);
        for (BossKind kind : BossKind.values()) {
            helper.setBlock(relative, kind.chestBlock());
            BlockPos chestPos = helper.absolutePos(relative);
            helper.assertTrue(level.getBlockEntity(chestPos) instanceof Container, kind + " 的死亡宝箱应带有容器");
            Container chest = (Container) level.getBlockEntity(chestPos);

            chest.setItem(0, new ItemStack(kind.trophy()));
            helper.assertFalse(BossRematch.tryRevive(level, kind, chestPos, false), kind + " 在没有附近玩家时不得复活");
            helper.assertTrue(chest.getItem(0).is(kind.trophy()), kind + " 在未复活时不得消耗战利品");

            chest.setItem(1, new ItemStack(kind.trophy()));
            helper.assertFalse(BossRematch.tryRevive(level, kind, chestPos, true), kind + " 在箱中有两个战利品时不得复活");
            chest.setItem(1, ItemStack.EMPTY);

            chest.setItem(1, new ItemStack(net.minecraft.world.item.Items.DIRT));
            helper.assertFalse(BossRematch.tryRevive(level, kind, chestPos, true), kind + " 的箱子里还有其他物品时不得复活");
            chest.setItem(1, ItemStack.EMPTY);

            helper.assertTrue(BossRematch.tryRevive(level, kind, chestPos, true), kind + " 在一个战利品与附近玩家齐备时应复活");
            helper.assertTrue(chest.isEmpty(), kind + " 复活后应消耗唯一的战利品");
            var revived = level.getEntitiesOfClass(
                    Mob.class, new AABB(chestPos.above()).inflate(2.0D), mob -> mob.getType() == kind.entityType());
            helper.assertTrue(revived.size() == 1, kind + " 应恰好复活一只，实际为 " + revived.size());
            helper.assertTrue(
                    revived.getFirst() instanceof EnforcedHomePoint home
                            && GlobalPos.of(level.dimension(), chestPos.above()).equals(home.getRestrictionPoint()),
                    kind + " 复活后应把归位点设在宝箱上方");
            revived.getFirst().discard();
            helper.setBlock(relative, Blocks.AIR);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void rematchWaitsForDelayAndNearbyPlayer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BossKind kind = BossKind.HYDRA;
        BlockPos relative = new BlockPos(4, 2, 4);
        helper.setBlock(relative, kind.chestBlock());
        BlockPos chestPos = helper.absolutePos(relative);
        Container chest = (Container) level.getBlockEntity(chestPos);
        chest.setItem(0, new ItemStack(kind.trophy()));

        helper.assertTrue(
                BossRematch.REVIVE_DELAY_TICKS == 1200, "首领再挑战的等待时间应为一分钟，实际为 " + BossRematch.REVIVE_DELAY_TICKS + " 刻");
        BossRematch.schedule(level, kind, chestPos, level.getGameTime() + BossRematch.REVIVE_DELAY_TICKS);
        BossRematch.tick(level.getServer());
        helper.assertTrue(
                level.getEntitiesOfClass(
                                Mob.class,
                                new AABB(chestPos.above()).inflate(2.0D),
                                mob -> mob.getType() == kind.entityType())
                        .isEmpty(),
                "计时未满一分钟时不得复活首领");
        helper.assertTrue(chest.getItem(0).is(kind.trophy()), "计时未满时战利品应保留");

        BossRematch.schedule(level, kind, chestPos, level.getGameTime() - 1);
        BossRematch.tick(level.getServer());
        helper.assertTrue(chest.getItem(0).is(kind.trophy()), "附近没有玩家时战利品应保留");
        helper.assertTrue(
                level.getEntitiesOfClass(
                                Mob.class,
                                new AABB(chestPos.above()).inflate(2.0D),
                                mob -> mob.getType() == kind.entityType())
                        .isEmpty(),
                "附近没有玩家时不得复活首领");

        helper.setBlock(relative, Blocks.AIR);
        BossRematch.tick(level.getServer());
        helper.succeed();
    }
}
