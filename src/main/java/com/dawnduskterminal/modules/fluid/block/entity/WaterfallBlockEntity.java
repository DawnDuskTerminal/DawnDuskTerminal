package com.dawnduskterminal.modules.fluid.block.entity;

import com.dawnduskterminal.modules.fluid.content.Waterfall;
import com.dawnduskterminal.modules.fluid.world.WaterfallColumns;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 长度随方块状态保存，方块实体负责呈现跨格的外观。 */
public final class WaterfallBlockEntity extends BlockEntity {
    // 同一游戏刻可能渲染多帧，每个锚点只在首次尝试时参与尘粒生成。
    private long lastParticleTick = Long.MIN_VALUE;

    public WaterfallBlockEntity(BlockPos pos, BlockState state) {
        super(Waterfall.BLOCK_ENTITY.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            WaterfallColumns.track(server, worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel server) {
            WaterfallColumns.untrack(server, worldPosition);
        }
        super.setRemoved();
    }

    public boolean beginParticleTick(long time) {
        if (lastParticleTick == time) {
            return false;
        }
        lastParticleTick = time;
        return true;
    }
}
