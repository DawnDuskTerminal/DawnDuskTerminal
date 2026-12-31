package com.dawnduskterminal.mixin;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.DimensionRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import twilightforest.loot.TFLootTables;
import twilightforest.world.components.structures.HedgeMazeComponent;

/** 仅替换晨昏线树篱迷宫放置宝箱时的战利品表，树屋和暮色森林仍使用原表。 */
@Mixin(HedgeMazeComponent.class)
public abstract class HedgeMazeComponentMixin {
    @ModifyArg(
            method = "roomTreasure",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Ltwilightforest/loot/TFLootTables;generateChest(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;ZLnet/minecraft/resources/ResourceKey;)V"),
            index = 4)
    private ResourceKey<LootTable> ddt$mazeLoot(
            WorldGenLevel level, BlockPos pos, Direction facing, boolean trapped, ResourceKey<LootTable> table) {
        if (!level.getLevel().dimension().equals(DimensionRegistry.CHRONO)) {
            return table;
        }
        if (table.equals(TFLootTables.HEDGE_MAZE)) {
            return ResourceKey.create(Registries.LOOT_TABLE, DawnDuskTerminal.id("chests/hedge_maze"));
        }
        if (table.equals(TFLootTables.HEDGE_CLOTH)) {
            return ResourceKey.create(Registries.LOOT_TABLE, DawnDuskTerminal.id("chests/hedge_cloth"));
        }
        return table;
    }
}
