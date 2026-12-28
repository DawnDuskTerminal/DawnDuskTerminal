package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.dawnduskterminal.modules.terrain.block.TowerWoodBlock;
import com.dawnduskterminal.modules.terrain.block.TowerWoodConnections;
import com.dawnduskterminal.modules.terrain.content.TowerRunes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class TowerRuneTests {
    private static final BlockPos TARGET = new BlockPos(5, 3, 5);

    @GameTest(template = "ddt_empty")
    public static void towerRunesPeelBeforeTheWood(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(TARGET);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(TowerRune.VALUES.size() == 17, "Unexpected number of decorative runes");
        for (var wood : TowerWoodConnections.FULL_BLOCKS) {
            var bare = wood.get().defaultBlockState();
            helper.setBlock(TARGET, bare);
            for (var rune : TowerRune.VALUES) {
                var block = TowerRunes.block(rune);
                var stack = new ItemStack(block, 2);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                helper.useBlock(TARGET, player);
                var state = level.getBlockState(pos);
                helper.assertTrue(state == bare.setValue(TowerWoodBlock.RUNE, rune), "Attachment failed for " + rune);
                helper.assertTrue(stack.getCount() == 1 && !state.hasBlockEntity(), "Invalid attachment " + state);
                helper.assertTrue(
                        TowerWoodConnections.neighboursOf(wood.get()).test(state), "Lost connection " + state);
                helper.useBlock(TARGET, player);
                helper.assertTrue(
                        stack.getCount() == 1 && level.isEmptyBlock(pos.north()), "Duplicate placement " + state);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                helper.assertTrue(state.getDestroyProgress(player, level, pos) >= 1, "Rune must break instantly");
                mine(helper, player, block.asItem().getDefaultInstance());
                helper.assertTrue(level.getBlockState(pos) == bare, "Lost tower wood after removing " + rune);
            }
            helper.assertTrue(bare.getDestroyProgress(player, level, pos) < 1, "Wood must retain hardness");
            mine(helper, player, new ItemStack(wood.get()));
            helper.assertTrue(level.isEmptyBlock(pos), "Second break must remove tower wood");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void towerRunesPlaceAndDropIndependently(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(TARGET);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.setBlock(TARGET.below(), Blocks.STONE);
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos.below(), false);
        for (var rune : TowerRune.VALUES) {
            var block = TowerRunes.block(rune);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block));
            helper.useBlock(TARGET.below(), player, hit);
            var state = level.getBlockState(pos);
            helper.assertTrue(state.is(block) && player.getMainHandItem().isEmpty(), "Failed to place " + rune);
            helper.assertTrue(
                    !state.hasBlockEntity() && state.getDestroyProgress(player, level, pos) >= 1,
                    "Invalid standalone rune " + rune);
            mine(helper, player, new ItemStack(block));
            helper.assertTrue(level.isEmptyBlock(pos), "Standalone rune left a backing block");
        }
        helper.succeed();
    }

    private static void mine(GameTestHelper helper, Player player, ItemStack expected) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(TARGET);
        var state = level.getBlockState(pos);
        helper.assertTrue(state.canHarvestBlock(level, pos, player), "Hand harvesting failed for " + state);
        helper.assertTrue(state.onDestroyedByPlayer(level, pos, player, true, state.getFluidState()), "Break failed");
        state.getBlock().playerDestroy(level, player, pos, state, null, ItemStack.EMPTY);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos));
        helper.assertTrue(
                drops.size() == 1
                        && ItemStack.matches(expected, drops.getFirst().getItem()),
                "Wrong drops for " + state);
        drops.getFirst().discard();
    }

    private TowerRuneTests() {}
}
