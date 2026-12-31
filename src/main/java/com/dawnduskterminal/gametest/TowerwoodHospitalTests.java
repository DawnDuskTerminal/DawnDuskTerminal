package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.e010.content.Experiment010;
import com.dawnduskterminal.registry.PotionRegistry;
import com.dawnduskterminal.world.structure.HospitalProcessor;
import com.dawnduskterminal.world.structure.TowerwoodHospitalStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFBlocks;

import java.util.HashSet;

@GameTestHolder(DawnDuskTerminal.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TowerwoodHospitalTests {
    private static final String ID = TowerwoodHospitalStructure.ID;

    private TowerwoodHospitalTests() {}

    @GameTest(template = "ddt_treehouse_test", batch = ID, timeoutTicks = 240)
    public static void hospitalAcrossChunks(GameTestHelper helper) {
        int filled = TowerwoodStructureTestHelper.checkRotations(helper, ID, main -> checkHospital(helper, main));
        helper.assertTrue(filled > 0 && filled < 120, "医院的酿造台未随机放置药水");
        helper.succeed();
    }

    private static int checkHospital(GameTestHelper helper, PoolElementStructurePiece main) {
        var level = helper.getLevel();
        var template = level.getStructureManager()
                .get(DawnDuskTerminal.id(ID + "/main"))
                .orElseThrow();
        var settings = new StructurePlaceSettings().setRotation(main.getRotation());
        var origin = main.getPosition();
        var stands = template.filterBlocks(origin, settings, Blocks.BREWING_STAND);
        helper.assertTrue(stands.size() == 10, "酿造台数量错误");
        int filled = 0;
        for (var info : stands) {
            var pos = info.pos();
            var state = level.getBlockState(pos);
            var stand = (BrewingStandBlockEntity) level.getBlockEntity(pos);
            helper.assertTrue(
                    stand != null
                            && stand.getItem(3).isEmpty()
                            && stand.getItem(4).isEmpty(),
                    "酿造原料或燃料槽异常");
            for (int slot = 0; slot < 3; slot++) {
                var stack = stand.getItem(slot);
                helper.assertTrue(
                        state.getValue(BrewingStandBlock.HAS_BOTTLE[slot]) == !stack.isEmpty(), "酿造台瓶位外观有误：" + pos);
                if (stack.isEmpty()) continue;
                filled++;
                var contents = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
                helper.assertTrue(
                        stack.getCount() == 1
                                && contents.potion().orElseThrow().value().isEnabled(level.enabledFeatures()),
                        "酿造台内出现不可用药水");
            }
        }
        var expected = ResourceKey.create(Registries.LOOT_TABLE, DawnDuskTerminal.id("chests/" + ID));
        var chests = template.filterBlocks(origin, settings, TFBlocks.DARK_CHEST.get());
        helper.assertTrue(chests.size() == 4, "医院黑木箱数量错误");
        var seeds = new HashSet<Long>();
        for (var info : chests) {
            var chest = (RandomizableContainer) level.getBlockEntity(info.pos());
            helper.assertTrue(expected.equals(chest.getLootTable()), "医院黑木箱战利品表错误：" + info.pos());
            helper.assertTrue(chest.getLootTableSeed() != 0 && seeds.add(chest.getLootTableSeed()), "黑木箱缺少独立种子");
            chest.getItem(0);
            helper.assertTrue(!chest.isEmpty(), "医院黑木箱未生成物品");
        }
        var cage = template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Experiment010.BLOCK.get());
        helper.assertTrue(cage.size() == 26, "医院铁笼不完整");
        for (var info : cage) {
            var actual = level.getBlockState(origin.offset(info.pos().rotate(main.getRotation())));
            for (var face : Direction.values()) {
                var expectedFace = info.state().getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(face));
                var rotated = main.getRotation().rotate(face);
                helper.assertTrue(
                        actual.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(rotated)) == expectedFace, "铁笼表面方向错误");
            }
        }
        return filled;
    }

    @GameTest(template = "ddt_empty", batch = ID)
    public static void independentPotionSlots(GameTestHelper helper) {
        var level = helper.getLevel();
        var settings = new StructurePlaceSettings();
        int[] counts = new int[3];
        boolean vanilla = false;
        boolean modded = false;
        int patterns = 0;
        int samples = 2048;
        for (int i = 0; i < samples; i++) {
            var pos = new BlockPos(i, 64, 0);
            var input = new StructureTemplate.StructureBlockInfo(pos, Blocks.BREWING_STAND.defaultBlockState(), null);
            var result = HospitalProcessor.INSTANCE.process(level, pos, pos, input, input, settings, null);
            var items = NonNullList.withSize(5, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(result.nbt(), items, level.registryAccess());
            int mask = 0;
            for (int slot = 0; slot < 3; slot++) {
                var stack = items.get(slot);
                if (stack.isEmpty()) continue;
                counts[slot]++;
                mask |= 1 << slot;
                vanilla |= stack.is(Items.POTION);
                modded |= stack.is(PotionRegistry.STABILITY_POTION.get())
                        || stack.is(PotionRegistry.COMPOUND_EROSION_POTION.get());
            }
            patterns |= 1 << mask;
        }
        for (int count : counts) {
            helper.assertTrue(Math.abs(count / (double) samples - 1.0 / 3.0) < 0.05, "瓶位出现药水的概率异常：" + count);
        }
        helper.assertTrue(patterns == 255 && vanilla && modded, "瓶位未独立抽取或缺少原版、模组药水");
        helper.succeed();
    }
}
