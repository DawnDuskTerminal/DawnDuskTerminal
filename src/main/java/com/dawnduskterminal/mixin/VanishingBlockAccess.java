package com.dawnduskterminal.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import twilightforest.block.VanishingBlock;

@Mixin(VanishingBlock.class)
public interface VanishingBlockAccess {
    @Invoker("areBlocksLocked")
    static boolean ddt$areBlocksLocked(BlockGetter level, BlockPos pos) {
        throw new AssertionError();
    }

    @Invoker("activate")
    void ddt$activate(Level level, BlockPos pos);
}
