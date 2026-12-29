package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.experiment.upgrade.UpgradeTools;
import com.dawnduskterminal.modules.experiment.world.Experiment069Field;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;

/** 避免客户端在挖掘预测时提前移除依附在目标方块上的火把等方块。 */
@Mixin(MultiPlayerGameMode.class)
abstract class TowerToolPredictionMixin {
    @WrapMethod(method = "destroyBlock")
    private boolean ddt$predictSuppressedBreak(BlockPos pos, Operation<Boolean> original) {
        var player = Minecraft.getInstance().player;
        if (player != null && UpgradeTools.rune(player.getMainHandItem()) == TowerRune.EXPERIMENT_069) {
            return Experiment069Field.withoutNeighborUpdates(player.level(), pos, () -> original.call(pos));
        }
        return original.call(pos);
    }
}
