package com.dawnduskterminal.world;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.function.IntPredicate;

/** 首次抵达极昼只看群系，常规选曲还要区分玩家所在的地形层。 */
public enum ChronoMusicRegion {
    GENERAL,
    POLAR_DAWN,
    POLAR_DUSK,
    SKY,
    UNDERGROUND,
    DEEP;

    private static final int SKY_Y = UnderIslandSurface.BODY_FLOOR_Y;
    private static final int COVER_THICKNESS = 3;

    public static ChronoMusicRegion biomeAt(Level level, BlockPos pos) {
        return level.getBiome(pos)
                .unwrapKey()
                .map(ResourceKey::location)
                .map(ChronoMusicRegion::biome)
                .orElse(GENERAL);
    }

    static ChronoMusicRegion biome(ResourceLocation id) {
        if (!DawnDuskTerminal.MOD_ID.equals(id.getNamespace())) return GENERAL;
        String path = id.getPath();
        if (path.startsWith("polar_dawn_") || path.equals("white_land")) return POLAR_DAWN;
        if (path.startsWith("polar_dusk_") || path.equals("blue_desert")) return POLAR_DUSK;
        return switch (path) {
            case "dripstone_caves", "lush_caves", "deep_dark" -> UNDERGROUND;
            default -> GENERAL;
        };
    }

    public static ChronoMusicRegion at(Level level, BlockPos pos) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        BlockPos.MutableBlockPos cursor = pos.mutable();
        return select(pos.getY(), biomeAt(level, pos), top, y -> {
            BlockState state = level.getBlockState(cursor.setY(y));
            return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND);
        });
    }

    static ChronoMusicRegion select(int y, ChronoMusicRegion biome, int top, IntPredicate terrain) {
        if (y >= SKY_Y) return SKY;
        if (y < 0) return DEEP;
        if (y == 0) return GENERAL;
        if (biome == UNDERGROUND) return UNDERGROUND;

        // 高度图包含浮空岛。只检查高空带以下连续的岩土层，排除树冠、薄屋顶及空岛的遮挡。
        int cover = 0;
        for (int h = y + 2; h < Math.min(top, SKY_Y); h++) {
            cover = terrain.test(h) ? cover + 1 : 0;
            if (cover >= COVER_THICKNESS) return UNDERGROUND;
        }
        return biome;
    }
}
