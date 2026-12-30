package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.content.WhiteLandHolySword;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.EnvironmentScanPlacement;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WhiteLandHolySwordWorldTests {
    private WhiteLandHolySwordWorldTests() {}

    @GameTest(template = "ddt_empty")
    public static void swordFindsDryCaveFloorsInWhiteLand(GameTestHelper helper) {
        var level = helper.getLevel();
        var generator = level.getChunkSource().getGenerator();
        var features = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        var feature = features.get(DawnDuskTerminal.id(WhiteLandHolySword.ID));
        helper.assertTrue(feature != null, "白地圣剑应有对应的放置特征。");
        var whiteLand = Set.of(DawnDuskTerminal.id("white_land"), DawnDuskTerminal.id("polar_dawn_far_dry_high_ridge"));
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        for (var entry : biomes.entrySet()) {
            var id = entry.getKey().location();
            var settings = entry.getValue().getGenerationSettings();
            helper.assertTrue(settings.hasFeature(feature) == whiteLand.contains(id), "白地圣剑的群系范围有误：" + id);
            if (whiteLand.contains(id)) {
                var underground = settings.features().get(GenerationStep.Decoration.UNDERGROUND_DECORATION.ordinal());
                helper.assertTrue(
                        underground.stream().anyMatch(holder -> holder.value() == feature), "白地圣剑应在地下装饰阶段生成。");
            }
        }

        var scan = feature.placement().stream()
                .filter(EnvironmentScanPlacement.class::isInstance)
                .findFirst()
                .orElseThrow();
        var context = new PlacementContext(level, generator, Optional.of(feature));
        var random = RandomSource.create(42);
        var floor = helper.absolutePos(new BlockPos(7, 3, 7));
        var target = floor.above();
        level.setBlockAndUpdate(target.above(8), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(target, Blocks.WATER.defaultBlockState());
        helper.assertFalse(scan.getPositions(context, random, target.above()).anyMatch(target::equals), "圣剑不应覆盖洞底积水。");
        level.setBlockAndUpdate(target, Blocks.CAVE_AIR.defaultBlockState());
        level.setBlockAndUpdate(floor, Blocks.AIR.defaultBlockState());
        helper.assertFalse(scan.getPositions(context, random, target.above()).anyMatch(target::equals), "圣剑不应悬空生成。");
        level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        var candidate =
                scan.getPositions(context, random, target.above()).findFirst().orElseThrow();
        helper.assertTrue(candidate.equals(target), "圣剑应选择干燥洞底。");
        helper.assertTrue(feature.feature().value().place(level, generator, random, candidate), "放置特征应在洞底生成圣剑。");
        helper.assertTrue(level.getBlockState(target).is(WhiteLandHolySword.BLOCK.get()), "洞底应有一把插地的白地圣剑。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void minedSwordCannotBeReplanted(GameTestHelper helper) {
        var level = helper.getLevel();
        var target = helper.absolutePos(new BlockPos(7, 4, 7));
        var floor = target.below();
        level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(target, WhiteLandHolySword.BLOCK.get().defaultBlockState());
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "sword_miner"));
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(target.getCenter().add(0, 0, -2));
        helper.assertTrue(player.gameMode.destroyBlock(target), "生存模式玩家应能挖下白地圣剑。");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(target));
        helper.assertTrue(drops.size() == 1, "挖下圣剑应产生一份掉落物。");
        var sword = drops.getFirst().getItem().copy();
        helper.assertTrue(sword.is(WhiteLandHolySword.ITEM.get()) && sword.getCount() == 1, "掉落物应为一把白地圣剑。");
        drops.getFirst().discard();
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(target), Direction.UP, floor, false);
        player.gameMode.useItemOn(player, level, sword, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(level.isEmptyBlock(target) && sword.getCount() == 1, "右键地面应保留手中的圣剑，地面上方应为空。");
        helper.succeed();
    }
}
