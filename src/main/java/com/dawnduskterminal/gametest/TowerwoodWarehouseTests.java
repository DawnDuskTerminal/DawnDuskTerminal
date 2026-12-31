package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.world.structure.TowerwoodWarehouseStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.EmptyPoolElement;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFBlocks;
import twilightforest.loot.TFLootTables;

import java.util.HashSet;
import java.util.Set;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TowerwoodWarehouseTests {
    private static final String ID = TowerwoodWarehouseStructure.ID;
    private static final ResourceKey<LootTable> BOOKS =
            ResourceKey.create(Registries.LOOT_TABLE, DawnDuskTerminal.id("chests/" + ID + "_books"));
    private static final ResourceKey<LootTable> LEATHER =
            ResourceKey.create(Registries.LOOT_TABLE, DawnDuskTerminal.id("chests/" + ID + "_leather"));

    private TowerwoodWarehouseTests() {}

    @GameTest(template = "ddt_treehouse_test", batch = "towerwood_warehouse", timeoutTicks = 240)
    public static void warehouseAcrossChunks(GameTestHelper helper) {
        int occupied = TowerwoodStructureTestHelper.checkRotations(helper, ID, main -> checkShelves(helper, main));
        helper.assertTrue(occupied > 0 && occupied < 112, "仓库空位抽取异常");
        helper.succeed();
    }

    private static int checkShelves(GameTestHelper helper, PoolElementStructurePiece main) {
        var level = helper.getLevel();
        int occupied = 0;
        for (int y : new int[] {2, 7, 13}) {
            for (int x : y == 2 ? new int[] {6, 12} : new int[] {5, 13}) {
                for (int z = 5; z <= 29; z += 6) {
                    int count = 0;
                    for (var local : BlockPos.betweenClosed(x, y, z, x + 1, y, z + 2)) {
                        var pos = main.getPosition().offset(local.rotate(main.getRotation()));
                        if (!level.isEmptyBlock(pos)) count++;
                    }
                    if (y == 2 && z == 17) {
                        helper.assertTrue(count == (x == 6 ? 0 : 3), "首层中央通道及原有地毯发生变化");
                        continue;
                    }
                    helper.assertTrue(count == 0 || count == 6, "货堆跨区块后不完整");
                    if (count == 6) occupied++;
                }
            }
        }
        var seeds = new HashSet<Long>();
        int water = 0;
        var box = main.getBoundingBox();
        for (var pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var state = level.getBlockState(pos);
            if (state.is(Blocks.WATER)) {
                water++;
                helper.assertTrue(level.isEmptyBlock(pos.above()), "水道上方被货物占用");
            }
            if (!state.is(TFBlocks.DARK_CHEST.get())) continue;
            var chest = (RandomizableContainer) level.getBlockEntity(pos);
            helper.assertTrue(
                    chest != null
                            && Set.of(BOOKS, LEATHER, TFLootTables.DARKTOWER_CACHE)
                                    .contains(chest.getLootTable())
                            && chest.getLootTableSeed() != 0
                            && seeds.add(chest.getLootTableSeed()),
                    "黑木箱战利品表或种子有误：" + pos);
            chest.getItem(0);
            helper.assertTrue(!chest.isEmpty() && chest.getLootTable() == null, "黑木箱首次开启时未生成战利品");
        }
        helper.assertTrue(water == 52, "仓库水道不完整");
        return occupied;
    }

    @GameTest(template = "ddt_empty", batch = "towerwood_warehouse")
    public static void cargoWeightsAndLoot(GameTestHelper helper) {
        var level = helper.getLevel();
        var pools = level.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL);
        for (String name : new String[] {"cargo", "upper_cargo"}) {
            int types = name.equals("cargo") ? 15 : 13;
            var pool = pools.getOptional(DawnDuskTerminal.id(ID + "/" + name)).orElseThrow();
            var draws = pool.getShuffledTemplates(RandomSource.create(1L));
            helper.assertTrue(
                    draws.size() == 3 * types
                            && draws.stream()
                                            .filter(e -> e == EmptyPoolElement.INSTANCE)
                                            .count()
                                    == types
                            && draws.stream().distinct().count() == types + 1,
                    "货物种类或空位权重错误：" + name);
        }
        var params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .create(LootContextParamSets.CHEST);
        var enchantments = new HashSet<ItemEnchantments>();
        boolean leather = false;
        for (var key : Set.of(BOOKS, LEATHER)) {
            var table = level.getServer().reloadableRegistries().getLootTable(key);
            for (long seed = 1; seed <= 128; seed++) {
                var stacks = table.getRandomItems(params, seed);
                helper.assertTrue(stacks.size() >= 11, "黑暗高塔基础池或追加池缺失");
                for (var stack : stacks) {
                    if (stack.is(Items.ENCHANTED_BOOK)) {
                        helper.assertTrue(key.equals(BOOKS), "皮革箱抽到了书架箱的物品");
                        enchantments.add(stack.get(DataComponents.STORED_ENCHANTMENTS));
                    }
                    if (stack.is(Items.MUTTON)) {
                        helper.assertTrue(key.equals(LEATHER), "书架箱抽到了皮革箱的物品");
                        leather = true;
                    }
                }
            }
        }
        helper.assertTrue(leather && enchantments.size() > 1, "缺少皮革货物或附魔书未随机附魔");
        helper.succeed();
    }
}
