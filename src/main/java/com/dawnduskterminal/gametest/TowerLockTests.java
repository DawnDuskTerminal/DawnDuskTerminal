package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.machine.content.LockedTower;
import com.dawnduskterminal.modules.machine.crafting.TowerKeyShapedRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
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
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(isClosed(level.getBlockState(lock)), "binding must leave the lock closed");
            helper.assertTrue(
                    isClosed(level.getBlockState(near)) && isClosed(level.getBlockState(far)),
                    "binding must leave the connected blocks closed");
            level.getBlockState(lock)
                    .useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, lockHit);
            helper.assertTrue(
                    level.getBlockState(lock).getValue(VanishingBlock.ACTIVE), "the bound key must activate the lock");
            helper.assertTrue(
                    level.getBlockState(near).getValue(VanishingBlock.ACTIVE), "the bound key must start the TF cycle");
            helper.runAfterDelay(20, () -> {
                var lockState = level.getBlockState(lock);
                helper.assertTrue(lockState.getValue(VanishingBlock.VANISHED), "the lock must vanish");
                helper.assertTrue(lockState.getCollisionShape(level, lock).isEmpty(), "the open lock must be passable");
                helper.assertTrue(
                        level.getBlockState(far).getValue(VanishingBlock.VANISHED),
                        "activation must reach the second block");
                helper.succeedWhen(() -> {
                    helper.assertTrue(isClosed(level.getBlockState(far)), "the door must close by itself");
                    helper.assertTrue(
                            isClosed(level.getBlockState(lock))
                                    && !level.getBlockState(lock)
                                            .getCollisionShape(level, lock)
                                            .isEmpty(),
                            "the lock must close and restore its collision");
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TFItems.TOWER_KEY.get()));
                    level.getBlockState(lock)
                            .useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, lockHit);
                    helper.assertTrue(
                            isClosed(level.getBlockState(lock)) && isClosed(level.getBlockState(near)),
                            "an unbound key must be rejected");
                    player.setItemInHand(InteractionHand.MAIN_HAND, boundKey);
                    level.getBlockState(lock).useItemOn(boundKey, level, player, InteractionHand.MAIN_HAND, lockHit);
                    helper.assertTrue(
                            level.getBlockState(lock).getValue(VanishingBlock.ACTIVE)
                                    && level.getBlockState(near).getValue(VanishingBlock.ACTIVE),
                            "the bound key must work again");
                    helper.assertTrue(boundKey.getCount() == 1, "opening must preserve the key");
                });
            });
        });
    }

    @GameTest(template = "ddt_empty")
    public static void minedLockKeepsItsOriginalKey(GameTestHelper helper) {
        var level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(!player.canUseGameMasterBlocks(), "placement must not require administrator privileges");
        BlockPos lock = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockPos other = lock.east(2);
        BlockPos target = lock.south(2);
        level.setBlockAndUpdate(lock, LockedTower.BLOCK.get().defaultBlockState());
        level.setBlockAndUpdate(other, LockedTower.BLOCK.get().defaultBlockState());
        level.setBlockAndUpdate(target.below(), Blocks.STONE.defaultBlockState());
        ItemStack key = useKey(player, lock, new ItemStack(TFItems.TOWER_KEY.get()));
        ItemStack wrongKey = useKey(player, other, new ItemStack(TFItems.TOWER_KEY.get()));
        useKey(player, lock, key);
        var state = level.getBlockState(lock);
        helper.assertTrue(state.getValue(VanishingBlock.ACTIVE), "the original key must activate the new lock");
        var entity = level.getBlockEntity(lock);
        level.removeBlock(lock, false);
        state.getBlock().playerDestroy(level, player, lock, state, entity, new ItemStack(Items.DIAMOND_PICKAXE));
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(lock));
        helper.assertTrue(drops.size() == 1, "mining must drop one lock");
        ItemStack drop = drops.getFirst().getItem();
        drops.getFirst().discard();
        player.setItemInHand(InteractionHand.MAIN_HAND, drop);
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(target), Direction.UP, target.below(), false);
        helper.assertTrue(
                drop.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit))
                        .consumesAction(),
                "a survival player must be able to place the drop");
        helper.assertTrue(isClosed(level.getBlockState(target)), "the placed lock must be closed");
        useKey(player, target, wrongKey);
        helper.assertTrue(isClosed(level.getBlockState(target)), "another key must not open the lock");
        ItemStack blank = useKey(player, target, new ItemStack(TFItems.TOWER_KEY.get()));
        helper.assertTrue(
                ItemStack.isSameItemSameComponents(blank, new ItemStack(TFItems.TOWER_KEY.get())),
                "a blank key must not rebind the lock");
        useKey(player, target, key);
        helper.assertTrue(level.getBlockState(target).getValue(VanishingBlock.ACTIVE), "the original key must work");
        helper.succeed();
    }

    private static ItemStack useKey(Player player, BlockPos pos, ItemStack key) {
        player.setItemInHand(InteractionHand.MAIN_HAND, key);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        player.level().getBlockState(pos).useItemOn(key, player.level(), player, InteractionHand.MAIN_HAND, hit);
        return player.getMainHandItem();
    }

    private static boolean isClosed(BlockState state) {
        return !state.getValue(VanishingBlock.ACTIVE) && !state.getValue(VanishingBlock.VANISHED);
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
