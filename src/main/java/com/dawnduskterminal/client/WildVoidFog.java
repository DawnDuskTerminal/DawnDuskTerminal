package com.dawnduskterminal.client;

import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.world.PaletteBiomeSource;
import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * 野生空置域的雾
 *
 * <p>群系本身只铺在洞壁附近（见 {@code WildVoidDensity#inBiomeBand}），所以雾不能再按"相机所在格的群系
 * 是不是野生空置域"一步接管——那样每跨一格就是一次跳变。这里改成对相机邻域求加权后的"壁附近比例"，
 * 视距按它插值：壁外是原版视距，贴到壁上收到 8~64 格。
 *
 * <p>雾色不在这里接管：原版 {@code FogRenderer} 本来就对群系雾色做 6×6×6 的高斯采样，壳内的
 * {@code fog_color} 为 0，颜色会自己平滑过渡；再叠一层只会把陡坡做得更陡。
 */
final class WildVoidFog {
    private static final int[] QUART_XZ = {-6, -3, 0, 3, 6};
    private static final double[] WEIGHT_XZ = {1, 3, 6, 3, 1};
    private static final int[] QUART_Y = {-4, 0, 4};
    private static final double[] WEIGHT_Y = {1, 2, 1};

    // 同一世界内按方块位置复用采样结果，切换世界后即使坐标相同也须重新采样。
    private static Level cachedLevel;
    private static BlockPos cachedPos = BlockPos.ZERO;
    private static double cachedPresence;

    private WildVoidFog() {}

    static void distance(ViewportEvent.RenderFog event) {
        Camera camera = event.getCamera();
        if (camera.getFluidInCamera() != FogType.NONE || camera.getEntity() == null) {
            return;
        }
        Level level = camera.getEntity().level();
        if (!level.dimension().equals(DimensionRegistry.CHRONO)) {
            return;
        }
        double presence = presence(level, camera.getPosition());
        if (presence <= 0.0D) {
            return;
        }
        float far = event.getFarPlaneDistance();
        float wallFar = (float) Mth.clampedLerp(8.0, 64.0, camera.getPosition().y / 96.0);
        float blended = Mth.lerp((float) presence, far, Math.min(far, wallFar));
        float near = Mth.lerp((float) presence, event.getNearPlaneDistance(), blended * 0.15F);
        event.setFarPlaneDistance(blended);
        event.setNearPlaneDistance(Math.min(near, blended * 0.9F));
        event.setCanceled(true);
    }

    /** 相机周围 {@code wild_void} 的加权占比，约 ±24 格的过渡带 */
    private static double presence(Level level, Vec3 position) {
        BlockPos key = BlockPos.containing(position);
        if (level == cachedLevel && key.equals(cachedPos)) {
            return cachedPresence;
        }
        int qx = QuartPos.fromBlock(Mth.floor(position.x));
        int qy = QuartPos.fromBlock(Mth.floor(position.y));
        int qz = QuartPos.fromBlock(Mth.floor(position.z));
        double sum = 0.0D;
        double total = 0.0D;
        for (int i = 0; i < QUART_XZ.length; i++) {
            for (int j = 0; j < QUART_XZ.length; j++) {
                for (int k = 0; k < QUART_Y.length; k++) {
                    double weight = WEIGHT_XZ[i] * WEIGHT_XZ[j] * WEIGHT_Y[k];
                    total += weight;
                    if (level.getNoiseBiome(qx + QUART_XZ[i], qy + QUART_Y[k], qz + QUART_XZ[j])
                            .is(PaletteBiomeSource.WILD_VOID)) {
                        sum += weight;
                    }
                }
            }
        }
        cachedLevel = level;
        cachedPos = key;
        cachedPresence = total == 0.0D ? 0.0D : sum / total;
        return cachedPresence;
    }
}
