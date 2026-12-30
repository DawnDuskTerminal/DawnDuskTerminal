package com.dawnduskterminal.advancement;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.material.entity.CanopyBoatEntity;
import com.dawnduskterminal.registry.ModDimensions;
import com.dawnduskterminal.world.ChronoMusicRegion;
import com.dawnduskterminal.world.ChronoRain;
import com.dawnduskterminal.world.ChronoTerrain;
import com.dawnduskterminal.world.PaletteBiomeSource;
import com.dawnduskterminal.world.PolarBandLayout;
import com.dawnduskterminal.world.SkyIslandDensity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.DensityFunction;

public final class ExplorationAdvancements {
    private static final ResourceKey<Biome> SKY_GATE =
            ResourceKey.create(Registries.BIOME, DawnDuskTerminal.id("floatrees"));
    private static final ResourceKey<Biome> MUSHROOM_FIELDS =
            ResourceKey.create(Registries.BIOME, DawnDuskTerminal.id("mushroom_fields"));

    private ExplorationAdvancements() {}

    public static void tick(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (level.dimension() != ModDimensions.CHRONO || (player.tickCount + player.getId()) % 20 != 0) return;
        BlockPos pos = player.blockPosition();
        var biome = level.getBiome(pos);
        var random = level.getChunkSource().randomState();
        if (biome.is(SKY_GATE) && player.onGround() && !player.isPassenger()) {
            BlockPos support = player.mainSupportingBlockPos.orElse(null);
            if (support != null && standsOnIsland(level, support, SkyIslandDensity.of(random))) {
                ChronoAdvancements.award(player, "sky_gate");
            }
        }

        var terrain = ((ChronoTerrain.RandomStateAccess) (Object) random).ddt$chronoTerrain();
        if (biome.is(PaletteBiomeSource.WILD_VOID)
                || (terrain != null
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

    private static boolean standsOnIsland(ServerLevel level, BlockPos support, SkyIslandDensity islands) {
        int x = support.getX();
        int y = support.getY();
        int z = support.getZ();
        // 空岛表层可覆雪，生成器判定岛列时也会取顶面以下一格。
        return islands.isIsland(x, y, z) || (!level.isEmptyBlock(support.below()) && islands.isIsland(x, y - 1, z));
    }
}
