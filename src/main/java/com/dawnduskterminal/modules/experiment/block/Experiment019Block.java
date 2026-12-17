package com.dawnduskterminal.modules.experiment.block;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.terrain.content.BloodOrange;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Optional;

/** 试验物品019沿用原有的形状与水平偏移，栽种后按原版树苗的规则长成血橙树。 */
public class Experiment019Block extends SaplingBlock {
    private static final TreeGrower GROWER = new TreeGrower(
            DawnDuskTerminal.id(BloodOrange.ID).toString(),
            Optional.empty(),
            Optional.of(ResourceKey.create(Registries.CONFIGURED_FEATURE, DawnDuskTerminal.id(BloodOrange.ID))),
            Optional.empty());
    public static final MapCodec<Experiment019Block> CODEC = simpleCodec(Experiment019Block::new);

    private static final VoxelShape SHAPE = box(2.0D, 0.0D, 2.0D, 14.0D, 13.0D, 14.0D);

    public Experiment019Block(BlockBehaviour.Properties properties) {
        super(GROWER, properties);
    }

    @Override
    public MapCodec<Experiment019Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Vec3 offset = state.getOffset(level, pos);
        return SHAPE.move(offset.x, offset.y, offset.z);
    }
}
