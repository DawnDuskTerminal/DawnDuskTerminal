package com.dawnduskterminal.world;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.livingarmor.content.LivingArmor;
import com.dawnduskterminal.modules.terrain.content.RosyGround;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import twilightforest.entity.monster.CarminiteGhastguard;
import twilightforest.entity.monster.CarminiteGhastling;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFEntities;

import java.util.List;

/** 黑森林腹地按脚下方块划分地面与树冠两层，生成权重由群系数据决定。 */
public final class DarkForestSpawns {
    public static final ResourceKey<Biome> BIOME =
            ResourceKey.create(Registries.BIOME, DawnDuskTerminal.id("dark_forest"));
    private static final int GHASTGUARD_LIMIT = 4;
    private static final int GHASTLING_LIMIT = 6;

    private DarkForestSpawns() {}

    public static void onPositionCheck(MobSpawnEvent.PositionCheck event) {
        MobSpawnType spawnType = event.getSpawnType();
        if (spawnType != MobSpawnType.NATURAL && spawnType != MobSpawnType.CHUNK_GENERATION) {
            return;
        }
        Mob mob = event.getEntity();
        BlockPos pos = mob.blockPosition();
        if (!event.getLevel().getBiome(pos).is(BIOME)) {
            return;
        }
        if (!allowsOn(mob.getType(), event.getLevel().getBlockState(pos.below()))) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
            return;
        }
        if (spawnType == MobSpawnType.NATURAL && isCanopyMob(mob.getType())) {
            ServerLevel level = event.getLevel().getLevel();
            var players = level.getChunkSource().chunkMap.getPlayersCloseForSpawning(new ChunkPos(pos));
            if (!hasCanopySpawnRoom(level, players, pos, mob.getType())) {
                event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
            }
        }
    }

    /** 按原版刷怪区统计当前仍在黑森林腹地的同类生物。 */
    public static boolean hasCanopySpawnRoom(
            ServerLevel level, List<? extends Player> players, BlockPos pos, EntityType<?> type) {
        if (type == TFEntities.CARMINITE_GHASTGUARD.get()) {
            return LocalSpawnLimit.hasRoom(
                    level,
                    players,
                    pos,
                    CarminiteGhastguard.class,
                    GHASTGUARD_LIMIT,
                    guard -> guard.getType() == type
                            && level.getBiome(guard.blockPosition()).is(BIOME));
        }
        if (type == TFEntities.CARMINITE_GHASTLING.get()) {
            return LocalSpawnLimit.hasRoom(
                    level,
                    players,
                    pos,
                    CarminiteGhastling.class,
                    GHASTLING_LIMIT,
                    ghastling -> level.getBiome(ghastling.blockPosition()).is(BIOME));
        }
        return true;
    }

    public static boolean isCanopyMob(EntityType<?> type) {
        return type == TFEntities.CARMINITE_GHASTLING.get() || type == TFEntities.CARMINITE_GHASTGUARD.get();
    }

    public static boolean isCanopy(BlockState ground) {
        return ground.is(TFBlocks.DARK_LEAVES.get()) || ground.is(TFBlocks.HARDENED_DARK_LEAVES.get());
    }

    public static boolean allowsOn(EntityType<?> type, BlockState ground) {
        if (isCanopyMob(type)) {
            return isCanopy(ground);
        }
        if (type == LivingArmor.LIVING_ARMOR.get()
                || type == TFEntities.KING_SPIDER.get()
                || type == TFEntities.PINCH_BEETLE.get()) {
            return ground.is(RosyGround.ROSY_GRASS.get()) || ground.is(RosyGround.ROSY_DIRT.get());
        }
        return true;
    }
}
