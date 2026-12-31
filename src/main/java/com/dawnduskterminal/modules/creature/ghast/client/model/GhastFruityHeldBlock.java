package com.dawnduskterminal.modules.creature.ghast.client.model;

import com.dawnduskterminal.modules.creature.ghast.GhastFruityEntity.HeldBlock;
import com.dawnduskterminal.modules.experiment.e052.Experiment052Block;
import com.dawnduskterminal.modules.experiment.e052.content.Experiment052;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumMap;

public final class GhastFruityHeldBlock {
    private static final double HELD_FORWARD = 1.25D;
    private static final double HELD_HEIGHT = -0.25D;

    private final EnumMap<HeldBlock, BlockState> baseStates = new EnumMap<>(HeldBlock.class);

    public BlockState state(HeldBlock held, boolean ignited) {
        BlockState base = baseStates.computeIfAbsent(held, key -> {
            if (key == HeldBlock.NONE) {
                return Blocks.AIR.defaultBlockState();
            }
            Block block = key.block();
            return block == null ? Blocks.AIR.defaultBlockState() : block.defaultBlockState();
        });
        if (!base.isAir() && base.is(Experiment052.BLOCK.get())) {
            return base.setValue(Experiment052Block.ACTIVE, ignited);
        }
        return base;
    }

    /** 持块模型的占位立方体中心位于 (0, -4, -20)，顶面朝前。 */
    public static void applyPose(PoseStack stack) {
        stack.translate(0.0D, HELD_HEIGHT, -HELD_FORWARD);
        stack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        stack.translate(-0.5D, -0.5D, -0.5D);
    }
}
