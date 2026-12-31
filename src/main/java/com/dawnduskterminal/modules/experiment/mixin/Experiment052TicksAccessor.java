package com.dawnduskterminal.modules.experiment.mixin;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.SavedTick;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(LevelChunkTicks.class)
public interface Experiment052TicksAccessor {
    @Nullable
    @Accessor("pendingTicks")
    List<SavedTick<Block>> ddt$getPendingTicks();

    @Accessor("pendingTicks")
    void ddt$setPendingTicks(List<SavedTick<Block>> ticks);
}
