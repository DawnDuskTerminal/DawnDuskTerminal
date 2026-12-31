package com.dawnduskterminal.modules.machine.block.entity;

import com.dawnduskterminal.modules.machine.content.LockedTower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class LockedTowerBlockEntity extends BlockEntity {
    public static final String LOCK_ID = "dawnduskterminal:lock_id";

    // 空值表示门锁尚未绑定，只有同样未绑定的钥匙才能与其建立配对。
    @Nullable
    private UUID lockId;

    public LockedTowerBlockEntity(BlockPos pos, BlockState state) {
        super(LockedTower.BLOCK_ENTITY.get(), pos, state);
    }

    @Nullable
    public UUID lockId() {
        return lockId;
    }

    public void bind(UUID id) {
        lockId = id;
        setChanged();
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        lockId = tag.hasUUID(LOCK_ID) ? tag.getUUID(LOCK_ID) : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (lockId != null) {
            tag.putUUID(LOCK_ID, lockId);
        }
    }
}
