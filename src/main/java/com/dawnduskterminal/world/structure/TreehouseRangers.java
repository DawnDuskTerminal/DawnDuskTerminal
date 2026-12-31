package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.modules.creature.ranger.ForestRangerEntity;
import com.dawnduskterminal.modules.creature.ranger.content.ForestRanger;
import com.dawnduskterminal.registry.DimensionRegistry;
import com.google.common.base.Suppliers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;
import twilightforest.init.TFStructures;

import java.util.function.Supplier;

public final class TreehouseRangers {
    // 原版会在复核落点时用实例相等性查找选中的条目。
    private static final Supplier<MobSpawnSettings.SpawnerData> RANGER_SPAWN =
            Suppliers.memoize(() -> new MobSpawnSettings.SpawnerData(ForestRanger.FOREST_RANGER.get(), 10, 1, 1));

    private TreehouseRangers() {}

    public static void onPotentialSpawns(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory() == MobCategory.MONSTER
                && event.getLevel() instanceof ServerLevel level
                && level.dimension().equals(DimensionRegistry.CHRONO)) {
            var entry = spawnEntryAt(level, event.getPos());
            if (entry != null) {
                event.addSpawnerData(entry);
            }
        }
    }

    @Nullable
    public static MobSpawnSettings.SpawnerData spawnEntryAt(ServerLevel level, BlockPos pos) {
        return findAt(level, pos) == null ? null : RANGER_SPAWN.get();
    }

    public static void onPositionCheck(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL || !(event.getEntity() instanceof ForestRangerEntity ranger)) {
            return;
        }
        ServerLevel level = event.getLevel().getLevel();
        BlockPos home =
                level.dimension().equals(DimensionRegistry.CHRONO) ? findAt(level, ranger.blockPosition()) : null;
        if (home == null) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        } else {
            ranger.assignTreehouse(home, ForestRangerEntity.Appearance.random(ranger.getRandom()));
        }
    }

    public static void onChestInteraction(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || event.getUseBlock().isFalse()
                || !(level.getBlockEntity(event.getPos()) instanceof ChestBlockEntity chest)
                || event.getEntity().isCreative()
                || event.getEntity().isSpectator()) {
            return;
        }
        var data = chest.getPersistentData();
        if (data.contains(ForestRangerEntity.TREEHOUSE_TAG, Tag.TAG_LONG)) {
            alertResidents(level, BlockPos.of(data.getLong(ForestRangerEntity.TREEHOUSE_TAG)), event.getEntity());
            return;
        }
        BlockPos home = level.dimension().equals(DimensionRegistry.CHRONO) ? findAt(level, event.getPos()) : null;
        if (home != null) {
            alertResidents(level, home, event.getEntity());
        }
    }

    private static void alertResidents(ServerLevel level, BlockPos home, Player player) {
        for (ForestRangerEntity ranger : level.getEntitiesOfClass(
                ForestRangerEntity.class,
                player.getBoundingBox().inflate(ForestRangerEntity.ATTACK_RANGE),
                candidate -> home.equals(candidate.getTreehouse()) && candidate.isAlive())) {
            ranger.alertToChestIntruder(player);
        }
    }

    @Nullable
    private static BlockPos findAt(ServerLevel level, BlockPos pos) {
        var structure =
                level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(TFStructures.HOLLOW_TREE);
        if (structure == null) {
            return null;
        }
        for (StructureStart start : level.structureManager().startsForStructure(SectionPos.of(pos), structure)) {
            TwilightOakTreehousePiece crown = null;
            boolean insideBuilding = false;
            for (var piece : start.getPieces()) {
                if (piece instanceof TwilightOakTreehousePiece treehouse) {
                    insideBuilding |= treehouse.containsBuilding(pos);
                    if (treehouse.part() == TwilightOakTreehouses.Part.CROWN) {
                        crown = treehouse;
                    }
                }
            }
            if (insideBuilding && crown != null) {
                return crown.anchor();
            }
        }
        return null;
    }
}
