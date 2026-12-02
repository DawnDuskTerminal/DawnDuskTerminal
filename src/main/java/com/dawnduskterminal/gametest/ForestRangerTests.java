package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.entity.projectile.SeekerArrow;
import twilightforest.init.TFItems;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class ForestRangerTests {
    private ForestRangerTests() {}

    @GameTest(template = "ddt_empty")
    public static void forestRangerSpawnsWithAnEnchantedSeekerBow(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        helper.assertTrue(ranger.getMaxHealth() == 30.0F && ranger.getHealth() == 30.0F, "Expected 30 health");
        helper.assertTrue(
                ranger.getAttributeValue(Attributes.FOLLOW_RANGE) == 100.0, "Expected 100-block follow range");
        var bow = ranger.getMainHandItem();
        helper.assertTrue(bow.is(TFItems.SEEKER_BOW.get()) && bow.isEnchanted(), "Expected an enchanted Seeker Bow");

        ForestRangerEntity loaded = ForestRanger.FOREST_RANGER.get().create(helper.getLevel());
        loaded.load(ranger.saveWithoutId(new CompoundTag()));
        helper.assertTrue(
                net.minecraft.world.item.ItemStack.matches(loaded.getMainHandItem(), bow),
                "Expected the same enchanted bow after loading");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 170)
    public static void forestRangerShootsAt100Blocks(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        ranger.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        Pig target = helper.spawn(EntityType.PIG, new BlockPos(4, 4, 4));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60.0);
        target.setHealth(60.0F);
        target.setNoAi(true);
        target.setNoGravity(true);
        ranger.setNoGravity(true);
        ranger.setPos(ranger.getX(), 150.0, ranger.getZ());
        target.setPos(ranger.getX(), ranger.getY() + 101.0, ranger.getZ());
        ranger.setTarget(target);

        BlockPos obstruction = BlockPos.containing(ranger.getX(), ranger.getY() + 4.0, ranger.getZ());
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(!ranger.isUsingItem(), "The ranger must not draw at 101 blocks");
            helper.getLevel().setBlockAndUpdate(obstruction, Blocks.STONE.defaultBlockState());
            target.setPos(ranger.getX(), ranger.getY() + 99.0, ranger.getZ());
            ranger.setTarget(target);
        });
        helper.runAtTickTime(50, () -> {
            helper.getLevel().setBlockAndUpdate(obstruction, Blocks.AIR.defaultBlockState());
            helper.assertTrue(!ranger.isUsingItem(), "The ranger must not draw at 99 blocks through a solid block");
            target.setPos(ranger.getX(), ranger.getY() + 100.0, ranger.getZ());
            ranger.setTarget(target);
        });
        helper.succeedWhen(() -> helper.assertTrue(
                target.hasEffect(MobEffects.POISON),
                "The ranger must hit the target at 100 blocks with a poison arrow"));
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 85)
    public static void forestRangerArrowTurnsAndPoisons(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        ranger.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        Pig target = helper.spawn(EntityType.PIG, new BlockPos(14, 4, 4));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60.0);
        target.setHealth(60.0F);
        target.setNoAi(true);
        target.setNoGravity(true);
        ranger.setTarget(target);
        var power = helper.getLevel()
                .registryAccess()
                .registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.POWER);
        ranger.getMainHandItem().enchant(power, 4);
        var sequence = helper.startSequence();
        sequence.thenWaitUntil(() -> helper.assertTrue(findArrow(helper, ranger) != null, "Expected a Seeker Arrow"))
                .thenExecute(() -> target.setPos(target.getX(), target.getY(), target.getZ() + 2.0))
                .thenWaitUntil(() -> {
                    var arrow = findArrow(helper, ranger);
                    helper.assertTrue(
                            arrow != null && arrow.getDeltaMovement().z > 0.05, "Arrow must turn toward its target");
                    helper.assertTrue(
                            arrow.getWeaponItem() != null
                                    && arrow.getWeaponItem().isEnchanted(),
                            "Arrow must retain bow enchantments");
                })
                .thenWaitUntil(() -> {
                    var poison = target.getEffect(MobEffects.POISON);
                    helper.assertTrue(poison != null && poison.getAmplifier() == 0, "Expected Poison I");
                })
                .thenSucceed();
    }

    private static ForestRangerEntity spawnRanger(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 4, 4);
        helper.setBlock(pos.below(), Blocks.STONE);
        ForestRangerEntity ranger = helper.spawn(ForestRanger.FOREST_RANGER.get(), pos);
        ranger.finalizeSpawn(
                helper.getLevel(),
                helper.getLevel().getCurrentDifficultyAt(ranger.blockPosition()),
                MobSpawnType.COMMAND,
                null);
        return ranger;
    }

    private static SeekerArrow findArrow(GameTestHelper helper, ForestRangerEntity ranger) {
        return helper
                .getLevel()
                .getEntitiesOfClass(
                        SeekerArrow.class, ranger.getBoundingBox().inflate(18.0), arrow -> arrow.getOwner() == ranger)
                .stream()
                .findFirst()
                .orElse(null);
    }
}
