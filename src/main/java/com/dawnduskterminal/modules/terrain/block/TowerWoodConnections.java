package com.dawnduskterminal.modules.terrain.block;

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
import com.dawnduskterminal.modules.terrain.content.TowerWood;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredBlock;
import twilightforest.block.VanishingBlock;
import twilightforest.init.TFBlocks;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** 四种实心塔木各自连接同种方块，也向相邻的塔木机关延伸纹理。 */
public final class TowerWoodConnections {
    public static final List<DeferredBlock<Block>> FULL_BLOCKS = List.of(
            TowerWood.MOUNTED_TOWERWOOD,
            TowerWood.ENCASED_TOWERBEAM,
            TowerWood.CHISELED_TOWERBEAM,
            TowerWood.WARNING_TOWERWOOD);

    // 连接范围独立于装饰符文，仍包括构建方块、反建方块与试验物品 076。
    private static final Set<Block> DEVICES = Set.of(
            TFBlocks.VANISHING_BLOCK.get(),
            TFBlocks.UNBREAKABLE_VANISHING_BLOCK.get(),
            TFBlocks.REAPPEARING_BLOCK.get(),
            TFBlocks.LOCKED_VANISHING_BLOCK.get(),
            TFBlocks.CARMINITE_BUILDER.get(),
            TFBlocks.BUILT_BLOCK.get(),
            TFBlocks.ANTIBUILDER.get(),
            TFBlocks.ANTIBUILT_BLOCK.get(),
            TFBlocks.CARMINITE_REACTOR.get(),
            TFBlocks.GHAST_TRAP.get(),
            TFBlocks.ENCASED_FIRE_JET.get(),
            TFBlocks.ENCASED_SMOKER.get(),
            LockedTower.BLOCK.get(),
            DroneBuilt.BLOCK.get(),
            TowerdevBuilderType2.BLOCK.get(),
            TowerdevBuiltType2.BLOCK.get(),
            AntibuilderType2.BLOCK.get(),
            AntibuildBlockType2.BLOCK.get(),
            E115Regenerator.BLOCK.get(),
            Experiment052.BLOCK.get(),
            Experiment065.BLOCK.get(),
            Experiment069.BLOCK.get(),
            Experiment076.BLOCK.get());

    public static Predicate<BlockState> neighboursOf(Block wood) {
        return state -> state.is(wood)
                || (DEVICES.contains(state.getBlock())
                        && !(state.hasProperty(VanishingBlock.VANISHED) && state.getValue(VanishingBlock.VANISHED)));
    }

    private TowerWoodConnections() {}
}
