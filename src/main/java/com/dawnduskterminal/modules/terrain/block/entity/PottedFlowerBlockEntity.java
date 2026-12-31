package com.dawnduskterminal.modules.terrain.block.entity;

import com.dawnduskterminal.registry.BlockEntityRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * 花盆里的花那一格方块实体：缓存几何，并记下花盘该朝哪边
 *
 * <p>柱身与叶片的顶点按株底坐标算一次就固定下来，所以缓存那一份顶点。
 * 缓存不持久化：换存档、重进世界时按坐标重算一遍即可，反正是坐标的纯函数
 *
 * <p>花盘朝向是一个完整的单位向量，不是单独的偏航角：玩家栽花时低头看花盆，
 * 花盘要面朝人并跟着抬起，仰角的一部分就在这个向量里。
 * 它写进 NBT：花盆方块本身没有状态，栽下去之后要一直记住，重启服务器也不能丢。
 * 写入由 {@code mixin/FlowerPotPlacementMixin} 在「花盆种下」之后触发
 */
public final class PottedFlowerBlockEntity extends BlockEntity {
    /** 柱身与叶片：每顶点 9 个 float，格式见 {@code SunflowerRenderer} */
    private float[] body;

    /** 有没有记下花盘朝向；没有时花盘照太阳或月亮摆 */
    private boolean placementRecorded;

    /** 花盘法线，单位向量，已归一化 */
    private float faceX;

    private float faceY;

    private float faceZ;

    public PottedFlowerBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityRegistry.POTTED_FLOWER.get(), pos, state);
    }

    /** 缓存的顶点；还没算过时为 {@code null} */
    public float[] body() {
        return this.body;
    }

    public void setBody(float[] body) {
        this.body = body;
    }

    /** 花盘朝向是否已经定下 */
    public boolean hasPlacementFacing() {
        return this.placementRecorded;
    }

    /** 花盘法线，单位向量；只在 {@link #hasPlacementFacing} 为真时有意义 */
    public Vec3 placementFacing() {
        return new Vec3(this.faceX, this.faceY, this.faceZ);
    }

    /**
     * 定下花盘朝向并同步给客户端
     *
     * <p>服务端与客户端各执行一次：客户端那一次让本地画面立刻摆正，
     * 服务端那一次写进方块实体，并广播给周围玩家与存档
     */
    public void setPlacementFacing(Vec3 facing, Level level) {
        Vec3 unit = facing.normalize();
        this.placementRecorded = true;
        this.faceX = (float) unit.x;
        this.faceY = (float) unit.y;
        this.faceZ = (float) unit.z;
        this.setChanged();
        if (level instanceof ServerLevel server) {
            BlockState state = this.getBlockState();
            server.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (this.placementRecorded) {
            tag.putBoolean("placement", true);
            tag.putFloat("face_x", this.faceX);
            tag.putFloat("face_y", this.faceY);
            tag.putFloat("face_z", this.faceZ);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.placementRecorded = tag.getBoolean("placement");
        this.faceX = tag.getFloat("face_x");
        this.faceY = tag.getFloat("face_y");
        this.faceZ = tag.getFloat("face_z");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
