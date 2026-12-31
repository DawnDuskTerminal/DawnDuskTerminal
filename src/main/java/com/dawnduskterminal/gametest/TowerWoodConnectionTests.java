package com.dawnduskterminal.gametest;

import com.dawnduskterminal.client.model.ConnectedTexture47;
import com.dawnduskterminal.modules.experiment.e051.content.Experiment051;
import com.dawnduskterminal.modules.experiment.e052.content.Experiment052;
import com.dawnduskterminal.modules.experiment.e065.content.Experiment065;
import com.dawnduskterminal.modules.experiment.e069.content.Experiment069;
import com.dawnduskterminal.modules.experiment.e076.content.Experiment076;
import com.dawnduskterminal.modules.machine.content.AntibuildBlockType2;
import com.dawnduskterminal.modules.machine.content.AntibuilderType2;
import com.dawnduskterminal.modules.machine.content.DroneBuilt;
import com.dawnduskterminal.modules.machine.content.E115Regenerator;
import com.dawnduskterminal.modules.machine.content.LockedTower;
import com.dawnduskterminal.modules.machine.content.TowerdevBuilderType2;
import com.dawnduskterminal.modules.machine.content.TowerdevBuiltType2;
import com.dawnduskterminal.modules.terrain.block.TowerWoodConnections;
import com.dawnduskterminal.modules.terrain.content.TowerWood;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.block.VanishingBlock;
import twilightforest.init.TFBlocks;

import java.util.List;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class TowerWoodConnectionTests {
    @GameTest(template = "ddt_empty")
    public static void towerWoodRecognizesDevicesAndTheirVisibleStates(GameTestHelper helper) {
        var woods = List.of(
                TowerWood.MOUNTED_TOWERWOOD,
                TowerWood.ENCASED_TOWERBEAM,
                TowerWood.CHISELED_TOWERBEAM,
                TowerWood.WARNING_TOWERWOOD);
        helper.assertTrue(woods.equals(TowerWoodConnections.FULL_BLOCKS), "Unexpected tower wood models");
        for (var wood : woods) {
            var connects = TowerWoodConnections.neighboursOf(wood.get());
            for (var other : woods) {
                helper.assertTrue(
                        connects.test(other.get().defaultBlockState()) == (wood == other),
                        "Different tower wood patterns must keep their borders");
            }
            for (var device : List.of(
                    TFBlocks.VANISHING_BLOCK,
                    TFBlocks.UNBREAKABLE_VANISHING_BLOCK,
                    TFBlocks.LOCKED_VANISHING_BLOCK,
                    TFBlocks.REAPPEARING_BLOCK,
                    TFBlocks.CARMINITE_BUILDER,
                    TFBlocks.BUILT_BLOCK,
                    TFBlocks.ANTIBUILDER,
                    TFBlocks.ANTIBUILT_BLOCK,
                    TFBlocks.CARMINITE_REACTOR,
                    TFBlocks.GHAST_TRAP,
                    TFBlocks.ENCASED_FIRE_JET,
                    TFBlocks.ENCASED_SMOKER,
                    LockedTower.BLOCK,
                    DroneBuilt.BLOCK,
                    AntibuilderType2.BLOCK,
                    AntibuildBlockType2.BLOCK,
                    TowerdevBuilderType2.BLOCK,
                    TowerdevBuiltType2.BLOCK,
                    E115Regenerator.BLOCK,
                    Experiment052.BLOCK,
                    Experiment065.BLOCK,
                    Experiment069.BLOCK,
                    Experiment076.BLOCK)) {
                for (var state : device.get().getStateDefinition().getPossibleStates()) {
                    boolean vanished = (device == TFBlocks.REAPPEARING_BLOCK || device == LockedTower.BLOCK)
                            && state.getValue(VanishingBlock.VANISHED);
                    helper.assertTrue(connects.test(state) != vanished, "Unexpected connection to " + state);
                }
            }
            for (var other : List.of(
                    TFBlocks.FIRE_JET,
                    TFBlocks.SMOKER,
                    TFBlocks.TOWERWOOD,
                    TFBlocks.REACTOR_DEBRIS,
                    TowerWood.TOWERWOOD_WINDOW,
                    TowerWood.ENCASED_TOWERBEAM_SLAB,
                    Experiment051.BLOCK)) {
                helper.assertTrue(!connects.test(other.get().defaultBlockState()), "Unexpected device " + other);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void towerDevicesFillEdgesAndCorners(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(4, 4, 4));
        var connects = TowerWoodConnections.neighboursOf(TowerWood.WARNING_TOWERWOOD.get());
        level.setBlockAndUpdate(pos.east(), TFBlocks.ENCASED_SMOKER.get().defaultBlockState());
        level.setBlockAndUpdate(pos.above(), E115Regenerator.BLOCK.get().defaultBlockState());
        helper.assertTrue(ConnectedTexture47.index(level, pos, Direction.SOUTH, connects) == 17, "Open corner");
        var lock = LockedTower.BLOCK.get().defaultBlockState();
        level.setBlockAndUpdate(pos.above().east(), lock);
        helper.assertTrue(ConnectedTexture47.index(level, pos, Direction.SOUTH, connects) == 20, "Filled corner");
        level.setBlockAndUpdate(pos.above().east(), lock.setValue(VanishingBlock.VANISHED, true));
        helper.assertTrue(ConnectedTexture47.index(level, pos, Direction.SOUTH, connects) == 17, "Vanished corner");
        helper.succeed();
    }

    private TowerWoodConnectionTests() {}
}
