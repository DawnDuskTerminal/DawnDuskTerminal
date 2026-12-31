package com.dawnduskterminal.gametest;

import com.dawnduskterminal.client.model.VerticalConnection;
import com.dawnduskterminal.modules.experiment.e010.content.Experiment010;
import com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry;
import com.dawnduskterminal.modules.terrain.content.TowerWood;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class Experiment010Tests {
    private static final BlockPos CENTER = new BlockPos(5, 5, 5);

    @GameTest(template = "ddt_empty")
    @SuppressWarnings("deprecation")
    public static void cageHasFullCollisionAndVisibleOpenings(GameTestHelper helper) {
        var block = Experiment010.BLOCK.get();
        var state = block.defaultBlockState();
        var level = helper.getLevel();
        var pos = helper.absolutePos(CENTER);
        helper.setBlock(CENTER, state);
        helper.assertTrue(
                ExperimentRegistry.behaviorItems().get(10) == Experiment010.ITEM
                        && block.asItem() == Experiment010.ITEM.get(),
                "010 must place its own block");
        helper.assertTrue(block.getExplosionResistance() == 1200.0F, "Incorrect cage blast resistance");
        helper.assertTrue(state.isCollisionShapeFullBlock(level, pos), "Cage must prevent passage");
        helper.assertTrue(!state.canOcclude() && state.propagatesSkylightDown(level, pos), "Bars must transmit light");
        for (var face : Direction.values()) {
            helper.assertTrue(state.skipRendering(state, face), "Interior face must be hidden " + face);
            helper.assertFalse(state.skipRendering(Blocks.AIR.defaultBlockState(), face), "Lost exterior face " + face);
        }
        var pickaxe = new ItemStack(Items.WOODEN_PICKAXE);
        helper.assertTrue(pickaxe.isCorrectToolForDrops(state), "Wooden pickaxe must harvest the cage");
        var drops = Block.getDrops(state, level, pos, null, null, pickaxe);
        helper.assertTrue(
                drops.size() == 1 && ItemStack.matches(drops.getFirst(), new ItemStack(block)), "Wrong cage drops");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void cageConnectsAlongEachFacesVerticalAxis(GameTestHelper helper) {
        var cage = Experiment010.BLOCK.get();
        var level = helper.getLevel();
        var pos = helper.absolutePos(CENTER);
        helper.setBlock(CENTER, cage);
        // 枚举六个相邻位置的全部 64 种组合，横向邻居不得改变纵向分段。
        for (int mask = 0; mask < 64; mask++) {
            for (Direction dir : Direction.values()) {
                helper.setBlock(CENTER.relative(dir), (mask & (1 << dir.ordinal())) != 0 ? cage : Blocks.GLASS);
            }
            var connection = VerticalConnection.at(level, pos, cage, true);
            for (Direction face : Direction.values()) {
                Direction up = switch (face) {
                    case UP -> Direction.NORTH;
                    case DOWN -> Direction.SOUTH;
                    default -> Direction.UP;
                };
                int expected =
                        (mask >> up.ordinal() & 1) | ((mask >> up.getOpposite().ordinal() & 1) << 1);
                helper.assertTrue(connection.tile(face) == expected, "Wrong tile for " + face + " with mask " + mask);
            }
        }
        var window = TowerWood.TOWERWOOD_WINDOW.get();
        helper.setBlock(CENTER, window);
        helper.setBlock(CENTER.north(), window);
        helper.setBlock(CENTER.above(), window);
        var connections = VerticalConnection.at(level, pos, window, false);
        helper.assertTrue(connections.equals(new VerticalConnection(1, 0, 0)), "Towerwood window caps must stay fixed");
        helper.succeed();
    }

    private Experiment010Tests() {}
}
