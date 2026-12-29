package com.dawnduskterminal.modules.experiment.block;

import com.dawnduskterminal.modules.experiment.block.entity.ArmorBarrierBlockEntity;
import com.dawnduskterminal.modules.experiment.upgrade.TemporaryBuilder;
import com.dawnduskterminal.modules.machine.block.DroneBuiltBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import twilightforest.init.TFSounds;

/** 屏障沿用临时构建方块的消失过程，仅允许放置者本人穿过。 */
public final class ArmorBarrierBlock extends DroneBuiltBlock implements EntityBlock {
    public ArmorBarrierBlock(Properties properties) {
        super(properties);
    }

    @Override
    public ArmorBarrierBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArmorBarrierBlockEntity(pos, state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!level.isClientSide && !old.is(this)) level.scheduleTick(pos, this, TemporaryBuilder.ACTIVATION_DELAY);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // BuilderBlock.activateBuiltBlocks 只接受暮色森林原有的构建方块。屏障自行播放启动音，沿用父类的消失过程。
        if (!state.getValue(ACTIVE)) {
            level.playSound(null, pos, TFSounds.BUILDER_REPLACE.get(), SoundSource.BLOCKS, 0.3F, 0.6F);
        }
        super.tick(state, level, pos, random);
    }

    @Override
    protected VoxelShape getCollisionShape(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext collision
                && collision.getEntity() instanceof Player player
                && level.getBlockEntity(pos) instanceof ArmorBarrierBlockEntity barrier
                && barrier.belongsTo(player)) {
            return Shapes.empty();
        }
        return Shapes.block();
    }
}
