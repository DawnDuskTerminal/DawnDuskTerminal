package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.experiment.content.Experiment046;
import com.dawnduskterminal.modules.experiment.e011.Experiment011PlateEntity;
import com.dawnduskterminal.modules.experiment.e011.content.Experiment011;
import com.dawnduskterminal.modules.experiment.e028.content.Experiment028;
import com.dawnduskterminal.modules.experiment.entity.CarminiteBallEntity;
import com.dawnduskterminal.modules.fluid.content.Canocan;
import com.dawnduskterminal.modules.material.content.Materials;
import com.dawnduskterminal.modules.material.entity.TransformationPowderEntity;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.block.TranslucentBuiltBlock;
import twilightforest.init.TFBlocks;

import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class ItemUseSettlementTests {
    private static final BlockPos TARGET = new BlockPos(3, 3, 3);

    @GameTest(template = "ddt_empty")
    public static void creativePickupKeepsCansAndCountsEachUseOnce(GameTestHelper helper) {
        var player = new TestPlayer(helper, true);
        var inventory = player.getInventory();
        BlockPos pos = helper.absolutePos(TARGET);
        for (int use = 1; use <= 3; use++) {
            int count = use == 1 ? 1 : 4;
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Canocan.ITEM.get(), count));
            if (use == 3) {
                for (int slot = 1; slot < inventory.items.size(); slot++) {
                    inventory.setItem(slot, new ItemStack(Items.STONE, 64));
                }
            }
            var level = helper.getLevel();
            level.setBlockAndUpdate(
                    pos, TFBlocks.BUILT_BLOCK.get().defaultBlockState().setValue(TranslucentBuiltBlock.ACTIVE, true));
            var result = player.getMainHandItem().onItemUseFirst(context(player, pos));
            helper.assertTrue(result.consumesAction() && helper.getLevel().isEmptyBlock(pos), "pickup failed");
            helper.assertTrue(inventory.countItem(Canocan.ITEM.get()) == count, "creative pickup consumed cans");
            helper.assertTrue(player.uses == use, "pickup must count exactly once");
            if (use == 3) {
                helper.assertItemEntityCountIs(Experiment028.ITEM.get(), TARGET, 4, 1);
            } else {
                helper.assertTrue(inventory.countItem(Experiment028.ITEM.get()) == use, "missing pickup reward");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void fullCreativeInventoryRequiresSuccessfulDrop(GameTestHelper helper) {
        var player = new TestPlayer(helper, true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Canocan.ITEM.get()));
        for (int slot = 1; slot < player.getInventory().items.size(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        }
        BlockPos pos = helper.absolutePos(TARGET);
        var state = TFBlocks.BUILT_BLOCK.get().defaultBlockState().setValue(TranslucentBuiltBlock.ACTIVE, true);
        helper.getLevel().setBlockAndUpdate(pos, state);
        var drops = new ArrayList<ItemEntity>();
        Consumer<ItemTossEvent> toss = event -> {
            if (event.getPlayer() == player && event.getEntity().getItem().is(Experiment028.ITEM.get())) {
                drops.add(event.getEntity());
                if (drops.size() == 1) {
                    event.setCanceled(true);
                }
            }
        };
        Consumer<EntityJoinLevelEvent> join = event -> {
            if (drops.size() == 2 && event.getEntity() == drops.get(1)) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(ItemTossEvent.class, toss);
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, join);
        try {
            for (int attempt = 1; attempt <= 3; attempt++) {
                var result = player.getMainHandItem().onItemUseFirst(context(player, pos));
                helper.assertTrue(drops.size() == attempt, "expected one toss per attempt");
                helper.assertTrue(player.getInventory().countItem(Canocan.ITEM.get()) == 1, "lost creative can");
                if (attempt < 3) {
                    helper.assertTrue(result == InteractionResult.FAIL && player.uses == 0, "cancelled drop charged");
                    helper.assertTrue(helper.getLevel().getBlockState(pos) == state, "cancelled drop removed block");
                    helper.assertItemEntityCountIs(Experiment028.ITEM.get(), TARGET, 4, 0);
                } else {
                    helper.assertTrue(result.consumesAction() && player.uses == 1, "successful drop must count once");
                    helper.assertTrue(helper.getLevel().isEmptyBlock(pos), "successful drop left block");
                    helper.assertItemEntityCountIs(Experiment028.ITEM.get(), TARGET, 4, 1);
                }
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(join);
            NeoForge.EVENT_BUS.unregister(toss);
            drops.forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void cancelledSpawnsDoNotChargeForUse(GameTestHelper helper) {
        var player = new TestPlayer(helper, false);
        BlockPos pos = helper.absolutePos(TARGET);
        helper.setBlock(TARGET, Blocks.STONE);
        player.getInventory().setItem(1, new ItemStack(Materials.CARMINITE_BALL.get(), 2));
        AtomicInteger cancellations = new AtomicInteger();
        Consumer<EntityJoinLevelEvent> listener = event -> {
            var entity = event.getEntity();
            if (event.getLevel() == helper.getLevel()
                    && (entity instanceof Experiment011PlateEntity
                                    && entity.blockPosition().equals(pos.above())
                            || entity instanceof CarminiteBallEntity ball && ball.getOwner() == player
                            || entity instanceof TransformationPowderEntity powder && powder.getOwner() == player)) {
                event.setCanceled(true);
                cancellations.incrementAndGet();
            }
        };
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, listener);
        try {
            ItemStack plate = new ItemStack(Experiment011.ITEM.get(), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, plate);
            var result = plate.getItem().useOn(context(player, pos));
            helper.assertTrue(result == InteractionResult.FAIL && plate.getCount() == 2, "plate placement charged");
            assertCancelled(helper, player, Experiment046.ITEM.get(), 1);
            helper.assertTrue(player.getInventory().getItem(1).getCount() == 2, "staff consumed ammunition");
            assertCancelled(helper, player, Materials.POTENT_TRANSFORMATION_POWDER.get(), 2);
            assertCancelled(helper, player, Materials.REVERSED_TRANSFORMATION_POWDER.get(), 2);
            helper.assertTrue(cancellations.get() == 4, "all four spawns must reach the cancellation listener");
            helper.assertTrue(player.uses == 0, "cancelled uses awarded statistics");
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        helper.succeed();
    }

    private static void assertCancelled(GameTestHelper helper, Player player, Item item, int count) {
        ItemStack stack = new ItemStack(item, count);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var result = stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(result.getResult() == InteractionResult.FAIL, "expected cancelled use: " + item);
        helper.assertTrue(stack.getCount() == count, "cancelled use consumed " + item);
        helper.assertTrue(!player.getCooldowns().isOnCooldown(item), "cancelled use started cooldown: " + item);
    }

    private static UseOnContext context(Player player, BlockPos pos) {
        return new UseOnContext(
                player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static final class TestPlayer extends Player {
        private int uses;

        TestPlayer(GameTestHelper helper, boolean creative) {
            super(helper.getLevel(), helper.absolutePos(TARGET), 0, new GameProfile(UUID.randomUUID(), "test-player"));
            getAbilities().instabuild = creative;
            setPos(Vec3.atCenterOf(helper.absolutePos(TARGET)));
        }

        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        public boolean isCreative() {
            return getAbilities().instabuild;
        }

        @Override
        public void awardStat(Stat<?> stat, int amount) {
            if (stat.getType() == Stats.ITEM_USED) {
                uses += amount;
            }
        }
    }
}
