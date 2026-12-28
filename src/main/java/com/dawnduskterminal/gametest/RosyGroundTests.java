package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.terrain.content.CanopyFrost;
import com.dawnduskterminal.modules.terrain.content.RosyGround;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class RosyGroundTests {
    private static final BlockPos BED = new BlockPos(7, 4, 7);

    @GameTest(template = "ddt_empty")
    public static void rosySoilsSupportGrassAndDirtInteractions(GameTestHelper helper) {
        var grass = RosyGround.ROSY_GRASS.get().defaultBlockState();
        var dirt = RosyGround.ROSY_DIRT.get().defaultBlockState();
        for (var tag : java.util.List.of(
                BlockTags.VALID_SPAWN,
                BlockTags.ANIMALS_SPAWNABLE_ON,
                BlockTags.RABBITS_SPAWNABLE_ON,
                BlockTags.WOLVES_SPAWNABLE_ON,
                BlockTags.FOXES_SPAWNABLE_ON,
                BlockTags.PARROTS_SPAWNABLE_ON,
                BlockTags.FROGS_SPAWNABLE_ON)) {
            helper.assertTrue(grass.is(tag), "missing grass tag " + tag.location());
        }
        helper.assertTrue(
                grass.is(BlockTags.SNIFFER_DIGGABLE_BLOCK) && dirt.is(BlockTags.SNIFFER_DIGGABLE_BLOCK),
                "sniffers must be able to dig both soils");
        helper.assertTrue(
                dirt.is(BlockTags.CONVERTABLE_TO_MUD) && !grass.is(BlockTags.CONVERTABLE_TO_MUD),
                "only bare dirt should turn to mud");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void grassSpreadsToRosyDirtOnlyAndWithersUnderCover(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(BED);
        var grass = RosyGround.ROSY_GRASS.get();
        var dirt = RosyGround.ROSY_DIRT.get();
        helper.setBlock(BED, grass);
        helper.setBlock(BED.east(), dirt);
        helper.setBlock(BED.east().above(), CanopyFrost.CANOPY_FROST.get());
        helper.setBlock(BED.west(), Blocks.DIRT);
        helper.setBlock(BED.north(), dirt);
        helper.setBlock(BED.north().above(), Blocks.STONE);
        helper.setBlock(BED.above(2), Blocks.GLOWSTONE);
        helper.runAfterDelay(5, () -> {
            var random = RandomSource.create(414);
            for (int i = 0; i < 100; i++) {
                level.getBlockState(pos).randomTick(level, pos, random);
            }
            helper.assertBlockPresent(grass, BED.east());
            helper.assertTrue(
                    level.getBlockState(pos.east()).getValue(SnowyDirtBlock.SNOWY), "frost must cover the new grass");
            helper.assertBlockPresent(Blocks.DIRT, BED.west());
            helper.assertBlockPresent(dirt, BED.north());
            helper.setBlock(BED.above(), Blocks.STONE);
            level.getBlockState(pos).randomTick(level, pos, random);
            helper.assertBlockPresent(dirt, BED);
            helper.setBlock(BED, grass);
            helper.setBlock(BED.above(), Blocks.WATER);
            level.getBlockState(pos).randomTick(level, pos, random);
            helper.assertBlockPresent(dirt, BED);
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty")
    public static void grassAcceptsBonemealAndSheep(GameTestHelper helper) {
        var level = helper.getLevel();
        var grass = RosyGround.ROSY_GRASS.get();
        var pos = helper.absolutePos(BED);
        helper.setBlock(BED, grass);
        var sheep = helper.spawn(EntityType.SHEEP, BED.above());
        var eat = new EatBlockGoal(sheep);
        eat.start();
        while (eat.canContinueToUse()) {
            eat.tick();
        }
        helper.assertBlockPresent(RosyGround.ROSY_DIRT.get(), BED);
        helper.setBlock(BED, grass);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        use(player, pos, Items.BONE_MEAL);
        helper.assertTrue(!level.isEmptyBlock(pos.above()), "bonemeal must grow vegetation");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void hoeShovelAndSeedsUseNormalToolActions(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var pos = helper.absolutePos(BED);
        for (var ground : java.util.List.of(RosyGround.ROSY_GRASS.get(), RosyGround.ROSY_DIRT.get())) {
            helper.assertTrue(
                    ground.defaultBlockState().is(BlockTags.MINEABLE_WITH_SHOVEL), "soil must be shovel-mineable");
            helper.setBlock(BED, ground);
            helper.setBlock(BED.above(), Blocks.STONE);
            use(player, pos, Items.IRON_HOE);
            use(player, pos, Items.IRON_SHOVEL);
            helper.assertBlockPresent(ground, BED);
            helper.setBlock(BED.above(), Blocks.AIR);
            use(player, pos, Items.IRON_SHOVEL);
            helper.assertBlockPresent(Blocks.DIRT_PATH, BED);
            helper.setBlock(BED, ground);
            use(player, pos, Items.IRON_HOE);
            helper.assertBlockPresent(RosyGround.ROSY_FARMLAND.get(), BED);
            helper.assertTrue(player.getMainHandItem().getDamageValue() == 1, "one till must cost one durability");
            use(player, pos, Items.WHEAT_SEEDS);
            helper.assertBlockPresent(Blocks.WHEAT, BED.above());
            helper.setBlock(BED.above(), Blocks.AIR);
        }
        helper.setBlock(BED, Blocks.DIRT);
        use(player, pos, Items.IRON_HOE);
        helper.assertBlockPresent(Blocks.FARMLAND, BED);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void rosyFarmlandHydratesAndDriesWithoutLosingCrops(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(BED);
        var random = RandomSource.create(723);
        var farmland = RosyGround.ROSY_FARMLAND.get();
        helper.setBlock(BED.above(3), Blocks.GLOWSTONE);
        helper.setBlock(BED, farmland);
        helper.setBlock(BED.east(4), Blocks.WATER);
        level.getBlockState(pos).randomTick(level, pos, random);
        helper.assertTrue(
                level.getBlockState(pos).getValue(FarmBlock.MOISTURE) == 7, "water at four blocks must hydrate");
        helper.setBlock(BED.east(4), Blocks.AIR);
        helper.setBlock(BED.east(5), Blocks.WATER);
        helper.setBlock(BED.above(), Blocks.WHEAT);
        for (int i = 6; i >= 0; i--) {
            level.getBlockState(pos).randomTick(level, pos, random);
            helper.assertTrue(
                    level.getBlockState(pos).getValue(FarmBlock.MOISTURE) == i, "moisture must decrease by one");
        }
        level.getBlockState(pos).randomTick(level, pos, random);
        helper.assertBlockPresent(farmland, BED);
        helper.assertBlockPresent(Blocks.WHEAT, BED.above());
        helper.setBlock(BED.above(), Blocks.AIR);
        level.getBlockState(pos).randomTick(level, pos, random);
        helper.assertBlockPresent(RosyGround.ROSY_DIRT.get(), BED);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void rosyFarmlandDropsAndTramplesToRosyDirt(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(BED);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var farmland = RosyGround.ROSY_FARMLAND.get();
        helper.setBlock(BED, farmland);
        var state = level.getBlockState(pos);
        helper.assertTrue(state.is(BlockTags.MINEABLE_WITH_SHOVEL), "farmland must be shovel-mineable");
        var drops = Block.getDrops(state, level, pos, null);
        helper.assertTrue(
                drops.size() == 1
                        && drops.getFirst().is(RosyGround.ROSY_DIRT_ITEM.get())
                        && drops.getFirst().getCount() == 1,
                "farmland must drop one rosy dirt");
        farmland.fallOn(level, state, pos, player, 2.0F);
        helper.assertBlockPresent(RosyGround.ROSY_DIRT.get(), BED);
        helper.setBlock(BED, Blocks.FARMLAND);
        Blocks.FARMLAND.fallOn(level, level.getBlockState(pos), pos, player, 2.0F);
        helper.assertBlockPresent(Blocks.DIRT, BED);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void coveredRosyFarmlandRevertsBeforeAndAfterPlacement(GameTestHelper helper) {
        helper.setBlock(BED.below(), Blocks.STONE);
        helper.setBlock(BED.above(), Blocks.STONE);
        use(
                helper.makeMockPlayer(GameType.SURVIVAL),
                helper.absolutePos(BED.below()),
                RosyGround.ROSY_FARMLAND_ITEM.get());
        helper.assertBlockPresent(RosyGround.ROSY_DIRT.get(), BED);
        helper.setBlock(BED.east(), RosyGround.ROSY_FARMLAND.get());
        helper.setBlock(BED.east().above(), Blocks.STONE);
        helper.setBlock(BED.west(), Blocks.FARMLAND);
        helper.setBlock(BED.west().above(), Blocks.STONE);
        helper.runAfterDelay(2, () -> {
            helper.assertBlockPresent(RosyGround.ROSY_DIRT.get(), BED.east());
            helper.assertBlockPresent(Blocks.DIRT, BED.west());
            helper.succeed();
        });
    }

    private static void use(Player player, BlockPos pos, Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        player.getMainHandItem()
                .useOn(new UseOnContext(
                        player,
                        InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
    }

    private RosyGroundTests() {}
}
