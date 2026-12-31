package com.dawnduskterminal.gametest;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

import com.dawnduskterminal.modules.creature.livingarmor.content.LivingArmor;
import com.dawnduskterminal.modules.terrain.content.TerrainStones;
import com.dawnduskterminal.modules.trophy.block.ArmorStatueBlock;
import com.dawnduskterminal.modules.trophy.block.entity.ArmorStatueBlockEntity;
import com.dawnduskterminal.modules.trophy.content.ArmorStatue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class ArmorStatueTests {
    private static final BlockPos BASE = new BlockPos(6, 2, 6);

    @GameTest(template = "ddt_empty")
    public static void oneBlockStatueCanBeTargetedAtHeadHeight(GameTestHelper helper) {
        var creative = creativePlayer(helper);
        var level = helper.getLevel();
        var statue = place(helper, creative, BASE, ArmorStatue.CANOPY_STONE.get(), TerrainStones.CANOPY_STONE.get());
        var base = statue.getBlockPos();
        var state = statue.getBlockState();
        helper.assertTrue(level.isEmptyBlock(base.above()), "Statue occupied the block above");
        helper.assertTrue(
                state.getShape(level, base).max(Direction.Axis.Y) == 2
                        && state.getCollisionShape(level, base).max(Direction.Axis.Y) == 1,
                "Expected a two-block outline and one-block collision");
        helper.setBlock(BASE.above(), Blocks.STONE);
        helper.assertTrue(
                level.getBlockEntity(base) == statue
                        && state.getShape(level, base).max(Direction.Axis.Y) == 1,
                "The statue must leave the block above accessible");
        helper.setBlock(BASE.above(), Blocks.AIR);
        helper.assertTrue(level.getBlockEntity(base) == statue, "Removing a block above removed the statue");

        var eye = Vec3.atBottomCenterOf(base).add(-3, 1.75, 0);
        var end = eye.add(5, 0, 0);
        var miss = BlockHitResult.miss(end, Direction.WEST, BlockPos.containing(end));
        var hit = ArmorStatueBlock.pick(level, eye, end, miss);
        helper.assertTrue(
                hit instanceof BlockHitResult blockHit
                        && hit.getType() == HitResult.Type.BLOCK
                        && blockHit.getBlockPos().equals(base)
                        && hit.getLocation().y == base.getY() + 1.5,
                "A horizontal ray at head height must target the statue's head slot");
        var wall = base.above().west(2);
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        var original =
                level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, creative));
        helper.assertTrue(
                original.getBlockPos().equals(wall)
                        && ArmorStatueBlock.pick(level, eye, original.getLocation(), original) == original,
                "Head targeting must respect intervening blocks");

        helper.setBlock(BASE.above(), Blocks.STONE);
        mine(helper, creative, base);
        helper.assertTrue(level.isEmptyBlock(base), "Mining did not remove the statue");
        helper.assertBlockPresent(Blocks.STONE, BASE.above());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void onlyCreativePlayersCanChangeEquipment(GameTestHelper helper) {
        var creative = creativePlayer(helper);
        var survival = helper.makeMockPlayer(GameType.SURVIVAL);
        var statue = place(helper, creative, BASE, ArmorStatue.CANOPY_STONE.get(), TerrainStones.CANOPY_STONE.get());
        var helmet = new ItemStack(Items.IRON_HELMET);
        use(helper, survival, statue, helmet, 1.5, 0);
        helper.assertTrue(statue.getItem(EquipmentSlot.HEAD).isEmpty(), "Survival equipped a helmet");
        use(helper, creative, statue, helmet, 1.5, 0);
        use(helper, survival, statue, ItemStack.EMPTY, 1.5, 0);
        helper.assertTrue(
                statue.getItem(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "Helmet missing after survival use");
        use(helper, creative, statue, ItemStack.EMPTY, 1.5, 0);
        helper.assertTrue(
                statue.getItem(EquipmentSlot.HEAD).isEmpty()
                        && creative.getMainHandItem().is(Items.IRON_HELMET),
                "Creative player could not retrieve the helmet");

        use(helper, creative, statue, new ItemStack(Items.TORCH, 16), 1.2, 0.375);
        helper.assertTrue(
                statue.getItem(EquipmentSlot.OFFHAND).is(Items.TORCH)
                        && statue.getItem(EquipmentSlot.OFFHAND).getCount() == 1,
                "Expected one torch in the left hand");
        use(helper, creative, statue, ItemStack.EMPTY, 1.2, 0.375);
        helper.assertTrue(
                statue.getItem(EquipmentSlot.OFFHAND).isEmpty()
                        && creative.getMainHandItem().is(Items.TORCH),
                "Could not retrieve the offhand torch");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void creativeMiningAndIncompleteArmorNeverAwaken(GameTestHelper helper) {
        var creative = creativePlayer(helper);
        var level = helper.getLevel();
        var base = helper.absolutePos(BASE);
        for (var head :
                List.of(new ItemStack(Items.IRON_HELMET), ItemStack.EMPTY, new ItemStack(Items.CARVED_PUMPKIN))) {
            var statue = place(helper, creative, BASE, ArmorStatue.CHARNOCKITE.get(), TerrainStones.CHARNOCKITE.get());
            equip(helper, creative, statue, head);
            if (head.is(Items.IRON_HELMET)) {
                mine(helper, creative, base);
            } else {
                level.destroyBlock(base, true);
            }
            helper.assertTrue(level.isEmptyBlock(base), "Statue was not removed");
            helper.assertEntityNotPresent(LivingArmor.LIVING_ARMOR.get());
            helper.assertEntityNotPresent(EntityType.ITEM);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void survivalMiningAwakensArmorWithoutFillingEmptyHands(GameTestHelper helper) {
        var creative = creativePlayer(helper);
        var statue = place(helper, creative, BASE, ArmorStatue.CHARNOCKITE.get(), TerrainStones.CHARNOCKITE.get());
        equip(helper, creative, statue, new ItemStack(Items.IRON_HELMET));
        use(helper, creative, statue, ItemStack.EMPTY, 1.2, 0.375);
        use(helper, creative, statue, ItemStack.EMPTY, 1.2, -0.375);
        mine(helper, helper.makeMockPlayer(GameType.SURVIVAL), statue.getBlockPos());
        var awakened = helper.getEntities(LivingArmor.LIVING_ARMOR.get());
        helper.assertTrue(awakened.size() == 1, "Mining the statue should awaken one living armor");
        var armor = awakened.getFirst();
        helper.assertTrue(
                armor.getMainHandItem().isEmpty() && armor.getOffhandItem().isEmpty(), "Unexpected weapon");
        helper.assertEntityNotPresent(EntityType.ITEM);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void indirectBreakByCreativePlayerPreservesAllSixSlots(GameTestHelper helper) {
        var creative = creativePlayer(helper);
        var statue = place(helper, creative, BASE, ArmorStatue.CANOPY_STONE.get(), TerrainStones.CANOPY_STONE.get());
        var gear = equip(helper, creative, statue, new ItemStack(Items.IRON_HELMET));
        var base = statue.getBlockPos();
        var level = helper.getLevel();
        var center = Vec3.atCenterOf(base);
        var explosion = new Explosion(
                level,
                creative,
                center.x,
                center.y,
                center.z,
                4F,
                false,
                Explosion.BlockInteraction.DESTROY,
                List.of(base));
        explosion.finalizeExplosion(false);
        helper.assertTrue(level.isEmptyBlock(base), "Statue was not removed");
        var awakened = helper.getEntities(LivingArmor.LIVING_ARMOR.get());
        helper.assertTrue(awakened.size() == 1, "Expected one living armor, got " + awakened.size());
        gear.forEach((slot, stack) -> helper.assertTrue(
                ItemStack.matches(awakened.getFirst().getItemBySlot(slot), stack), "Changed equipment in " + slot));
        helper.assertEntityNotPresent(EntityType.ITEM);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void blockedLandingBreaksTheStatueWithoutDroppingItems(GameTestHelper helper) {
        var creative = creativePlayer(helper);
        var start = BASE.above(4);
        helper.setBlock(BASE.below(), Blocks.STONE);
        helper.setBlock(BASE, Blocks.TORCH);
        var statue = place(helper, creative, start, ArmorStatue.CANOPY_STONE.get(), TerrainStones.CANOPY_STONE.get());
        var gear = equip(helper, creative, statue, new ItemStack(Items.IRON_HELMET));
        helper.setBlock(start.below(), Blocks.AIR);
        helper.runAfterDelay(22, () -> {
            helper.assertBlockPresent(Blocks.TORCH, BASE);
            helper.assertEntityNotPresent(ArmorStatue.FALLING.get());
            helper.assertEntityNotPresent(EntityType.ITEM);
            var awakened = helper.getEntities(LivingArmor.LIVING_ARMOR.get());
            helper.assertTrue(awakened.size() == 1, "Expected one living armor at the occupied landing site");
            gear.forEach((slot, stack) -> helper.assertTrue(
                    ItemStack.matches(awakened.getFirst().getItemBySlot(slot), stack), "Lost equipment in " + slot));
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty")
    public static void fallingStatueHitsLikeAnAnvilAndKeepsItsEquipment(GameTestHelper helper) {
        var creative = creativePlayer(helper);
        var start = BASE.above(7);
        helper.setBlock(BASE.below(), Blocks.STONE);
        var golem = helper.spawn(EntityType.IRON_GOLEM, BASE);
        golem.setNoAi(true);
        var health = golem.getHealth();
        helper.setBlock(BASE.above(), Blocks.STRUCTURE_VOID);
        var statue = place(helper, creative, start, ArmorStatue.CHARNOCKITE.get(), TerrainStones.CHARNOCKITE.get());
        var gear = equip(helper, creative, statue, new ItemStack(Items.IRON_HELMET));
        var state = statue.getBlockState();
        helper.setBlock(start.above(), Blocks.STONE);
        helper.setBlock(start.below(), Blocks.AIR);
        helper.runAfterDelay(8, () -> {
            var falling = helper.getEntities(ArmorStatue.FALLING.get());
            helper.assertTrue(falling.size() == 1, "Expected a single falling statue");
            var copy = ArmorStatue.FALLING.get().create(helper.getLevel());
            copy.load(falling.getFirst().saveWithoutId(new CompoundTag()));
            helper.assertTrue(copy.blockState() == state, "Lost facing or material on reload");
            gear.forEach((slot, stack) -> helper.assertTrue(
                    ItemStack.matches(copy.getItem(slot), stack), "Reload changed equipment in " + slot));
            helper.assertEntityNotPresent(LivingArmor.LIVING_ARMOR.get());
        });
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(
                    golem.getHealth() < health
                            && golem.getLastDamageSource() != null
                            && golem.getLastDamageSource().is(DamageTypes.FALLING_ANVIL),
                    "Missing anvil damage");
            helper.assertBlockPresent(Blocks.STONE, start.above());
            helper.assertBlockPresent(Blocks.STRUCTURE_VOID, BASE.above());
            helper.assertTrue(helper.getBlockState(BASE) == state, "Landing changed the statue or its facing");
            ArmorStatueBlockEntity landed = helper.getBlockEntity(BASE);
            var saved = landed.saveWithoutMetadata(helper.getLevel().registryAccess());
            var reloaded = new ArmorStatueBlockEntity(landed.getBlockPos(), state);
            reloaded.loadWithComponents(saved, helper.getLevel().registryAccess());
            gear.forEach((slot, stack) -> helper.assertTrue(
                    ItemStack.matches(reloaded.getItem(slot), stack), "Fall changed equipment in " + slot));
            helper.assertEntityNotPresent(ArmorStatue.FALLING.get());
            helper.assertEntityNotPresent(LivingArmor.LIVING_ARMOR.get());
            helper.assertEntityNotPresent(EntityType.ITEM);
            helper.succeed();
        });
    }

    private static Player creativePlayer(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        GameType.CREATIVE.updatePlayerAbilities(player.getAbilities());
        player.setYRot(90.0F);
        return player;
    }

    private static void mine(GameTestHelper helper, Player player, BlockPos pos) {
        var level = helper.getLevel();
        var state = level.getBlockState(pos);
        state = state.getBlock().playerWillDestroy(level, pos, state, player);
        state.onDestroyedByPlayer(level, pos, player, false, level.getFluidState(pos));
    }

    private static ArmorStatueBlockEntity place(
            GameTestHelper helper, Player player, BlockPos pos, Block block, Block stone) {
        helper.setBlock(pos.below(), Blocks.STONE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block));
        var support = helper.absolutePos(pos.below());
        helper.useBlock(
                pos.below(), player, new BlockHitResult(Vec3.atCenterOf(support), Direction.UP, support, false));
        var state = helper.getBlockState(pos);
        helper.assertTrue(
                state.is(block) && state.is(BlockTags.MINEABLE_WITH_PICKAXE), "Expected pickaxe-mineable statue");
        helper.assertTrue(
                state.getDestroySpeed(helper.getLevel(), support.above())
                        == stone.defaultBlockState().getDestroySpeed(helper.getLevel(), support.above()),
                "Incorrect hardness");
        return helper.getBlockEntity(pos);
    }

    private static Map<EquipmentSlot, ItemStack> equip(
            GameTestHelper helper, Player player, ArmorStatueBlockEntity statue, ItemStack head) {
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setDamageValue(7);
        var gear = Map.of(
                EquipmentSlot.HEAD, head,
                EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE),
                EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS),
                EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS),
                EquipmentSlot.MAINHAND, sword,
                EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        gear.forEach((slot, stack) -> {
            if (!stack.isEmpty()) {
                use(helper, player, statue, stack.copy(), 1.2, 0);
            }
            helper.assertTrue(ItemStack.matches(statue.getItem(slot), stack), "Failed to equip " + slot);
        });
        return gear;
    }

    private static void use(
            GameTestHelper helper,
            Player player,
            ArmorStatueBlockEntity statue,
            ItemStack stack,
            double height,
            double left) {
        var facing = statue.getBlockState().getValue(HORIZONTAL_FACING);
        var base = statue.getBlockPos();
        var point = Vec3.atBottomCenterOf(base).add(0, height, 0).relative(facing.getCounterClockWise(), left);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos relative = BASE.above(base.getY() - helper.absolutePos(BASE).getY());
        helper.useBlock(relative, player, new BlockHitResult(point, facing, base, false));
    }

    private ArmorStatueTests() {}
}
