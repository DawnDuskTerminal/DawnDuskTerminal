package com.dawnduskterminal.advancement;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.material.entity.CanopyBoatEntity;
import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.world.ChronoMusicRegion;
import com.dawnduskterminal.world.ChronoRain;
import com.dawnduskterminal.world.ChronoTerrain;
import com.dawnduskterminal.world.PaletteBiomeSource;
import com.dawnduskterminal.world.PolarBandLayout;
import com.dawnduskterminal.world.SkyIslandClouds;
import com.dawnduskterminal.world.SkyIslandDensity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.DensityFunction;

public final class ExplorationAdvancements {
    private static final ResourceKey<Biome> MUSHROOM_FIELDS =
            ResourceKey.create(Registries.BIOME, DawnDuskTerminal.id("mushroom_fields"));

    private ExplorationAdvancements() {}

    public static void tick(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (level.dimension() != DimensionRegistry.CHRONO) return;
        // 短暂越过高度边界、进入群系或落地也应计入探索进度。
        if (player.getY() < -10) ChronoAdvancements.award(player, "deep_light");
        BlockPos pos = player.blockPosition();
        var biome = level.getBiome(pos);
        var random = level.getChunkSource().randomState();
        // 群系由气候深度决定，较低的天然空岛仍可能属于森林等地表群系。
        if (pos.getY() >= SkyIslandClouds.ISLAND_MIN_TOP_Y
                && player.onGround()
                && !player.isPassenger()
                && pending(player, "sky_gate")
                && standsOnIsland(level, player.getOnPos(), SkyIslandDensity.of(random))) {
            ChronoAdvancements.award(player, "sky_gate");
        }

        var terrain = ((ChronoTerrain.RandomStateAccess) (Object) random).ddt$chronoTerrain();
        if (biome.is(PaletteBiomeSource.WILD_VOID)
                || (terrain != null
                        && pending(player, "wild_void")
                        && terrain.voidDensity(
                                        new DensityFunction.SinglePointContext(pos.getX(), pos.getY(), pos.getZ()))
                                < 0)) {
            ChronoAdvancements.award(player, "wild_void");
        }

        switch (ChronoMusicRegion.fromBiome(biome)) {
            case POLAR_DAWN -> ChronoAdvancements.award(player, "polar_dawn");
            case POLAR_DUSK -> {
                ChronoAdvancements.award(player, "polar_dusk");
                if (ChronoRain.isRainy(level) && ChronoRain.isOpenSky(level, pos) && ChronoRain.snowsAt(level, pos)) {
                    ChronoAdvancements.award(player, "polar_snow");
                }
            }
            default -> {}
        }

        if (biome.is(MUSHROOM_FIELDS)) {
            // 两侧共用蘑菇岛的群系键。由群系管理器定位实际选中的四格气候单元，以免在温带边缘误判。
            var cell = new BlockPos.MutableBlockPos();
            level.getBiomeManager()
                    .withDifferentSource((x, y, z) -> {
                        cell.set(x, y, z);
                        return biome;
                    })
                    .getBiome(pos);
            int band = PaletteBiomeSource.polarBandAt(random.sampler(), cell.getX(), cell.getY(), cell.getZ());
            if (band == PolarBandLayout.DAWN) ChronoAdvancements.award(player, "tidal_day");
            if (band == PolarBandLayout.DUSK) ChronoAdvancements.award(player, "tidal_night");
        }
        if (player.getVehicle() instanceof CanopyBoatEntity boat && boat.isFloatingOnPortalFluid()) {
            ChronoAdvancements.award(player, "sail_sea");
        }
    }

    private static boolean pending(ServerPlayer player, String path) {
        var entry = player.server.getAdvancements().get(DawnDuskTerminal.id(path));
        return entry != null
                && !player.getAdvancements().getOrStartProgress(entry).isDone();
    }

    private static boolean standsOnIsland(ServerLevel level, BlockPos support, SkyIslandDensity islands) {
        // 岛面可能覆盖植被、积雪或建筑。沿连续方块向下查找岛体，遇到空气即排除悬空平台。
        var cursor = support.mutable();
        while (cursor.getY() >= SkyIslandClouds.ISLAND_MIN_TOP_Y && !level.isEmptyBlock(cursor)) {
            if (islands.isIsland(cursor.getX(), cursor.getY(), cursor.getZ())) return true;
            cursor.move(0, -1, 0);
        }
        return false;
    }
}
