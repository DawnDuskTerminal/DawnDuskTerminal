package com.dawnduskterminal.modules.experiment.world;

import com.dawnduskterminal.modules.experiment.content.Experiment003;
import com.dawnduskterminal.modules.experiment.content.Experiment015;
import com.dawnduskterminal.modules.experiment.content.Experiment059;
import com.dawnduskterminal.modules.experiment.content.Experiment060;
import net.minecraft.Util;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import twilightforest.init.TFEntities;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ExperimentSlimes {
    private static final Set<Item> REQUIRED = Set.of(
            Experiment003.ITEM.get(), Experiment015.ITEM.get(), Experiment059.ITEM.get(), Experiment060.ITEM.get());
    private static final List<EntityType<? extends Slime>> TYPES =
            List.of(EntityType.SLIME, EntityType.MAGMA_CUBE, TFEntities.MAZE_SLIME.get());

    private ExperimentSlimes() {}

    public static boolean hasSet(ServerPlayer player) {
        var inventory = player.getInventory();
        var items = new HashSet<Item>();
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            items.add(inventory.getItem(slot).getItem());
        }
        return items.containsAll(REQUIRED);
    }

    public static void spawn(ServerPlayer player) {
        var level = player.serverLevel();
        var type = Util.getRandom(TYPES, level.getRandom());
        type.spawn(
                level,
                slime -> slime.setPos(player.position()),
                player.blockPosition(),
                MobSpawnType.TRIGGERED,
                false,
                false);
    }
}
