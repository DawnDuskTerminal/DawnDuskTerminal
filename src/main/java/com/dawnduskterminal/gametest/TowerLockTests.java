package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.machine.content.LockedTower;
import com.dawnduskterminal.modules.machine.crafting.TowerKeyShapedRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.block.VanishingBlock;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFItems;

import java.util.List;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class TowerLockTests {
    @GameTest(template = "ddt_empty", timeoutTicks = 240)
    public static void onlyTheBoundKeyStartsTheReappearingCycle(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos lock = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockPos near = lock.east();
        BlockPos far = near.east();
        var reappearing = TFBlocks.REAPPEARING_BLOCK.get().defaultBlockState();
        level.setBlockAndUpdate(lock, LockedTower.BLOCK.get().defaultBlockState());
        level.setBlockAndUpdate(near, reappearing);
        level.setBlockAndUpdate(far, reappearing);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        var farHit = new BlockHitResult(Vec3.atCenterOf(far), Direction.UP, far, false);
        var lockHit = new BlockHitResult(Vec3.atCenterOf(lock), Direction.UP, lock, false);
        reappearing.useWithoutItem(level, player, farHit);
        helper.assertTrue(
                !level.getBlockState(far).getValue(VanishingBlock.ACTIVE), "the lock must block manual activation");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TFItems.TOWER_KEY.get()));
        level.getBlockState(lock)
                .useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, lockHit);
        ItemStack boundKey = player.getMainHandItem().copy();
        helper.assertTrue(boundKey.is(TFItems.TOWER_KEY.get()), "binding must preserve the key");
        helper.assertTrue(level.getBlockState(near).getValue(VanishingBlock.ACTIVE), "the key must start the TF cycle");
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(
                    level.getBlockState(far).getValue(VanishingBlock.VANISHED),
                    "activation must reach the second block");
            helper.succeedWhen(() -> {
                var farState = level.getBlockState(far);
                helper.assertTrue(
                        !farState.getValue(VanishingBlock.VANISHED) && !farState.getValue(VanishingBlock.ACTIVE),
                        "the door must close by itself");
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TFItems.TOWER_KEY.get()));
                level.getBlockState(lock)
                        .useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, lockHit);
                helper.assertTrue(
                        !level.getBlockState(near).getValue(VanishingBlock.ACTIVE), "an unbound key must be rejected");
                player.setItemInHand(InteractionHand.MAIN_HAND, boundKey);
                level.getBlockState(lock).useItemOn(boundKey, level, player, InteractionHand.MAIN_HAND, lockHit);
                helper.assertTrue(
                        level.getBlockState(near).getValue(VanishingBlock.ACTIVE), "the bound key must work again");
                helper.assertTrue(boundKey.getCount() == 1, "opening must preserve the key");
            });
        });
    }

    @GameTest(template = "ddt_empty")
    public static void bothLockRecipesReturnOneKey(GameTestHelper helper) {
        var manager = helper.getLevel().getRecipeManager();
        ItemStack keys = new ItemStack(TFItems.TOWER_KEY.get(), 3);
        var input = CraftingInput.of(1, 1, List.of(keys));
        for (String path : List.of("locked_vanishing_block", LockedTower.ID)) {
            var recipe = manager.byKey(DawnDuskTerminal.id(path)).orElseThrow().value();
            if (!(recipe instanceof TowerKeyShapedRecipe lockRecipe)) {
                helper.fail("expected a key-returning recipe for " + path);
                return;
            }
            var remainder = lockRecipe.getRemainingItems(input).getFirst();
            helper.assertTrue(
                    remainder.getCount() == 1 && ItemStack.isSameItemSameComponents(remainder, keys),
                    "the returned key must preserve its item data");
        }
        helper.succeed();
    }

    private TowerLockTests() {}
}
