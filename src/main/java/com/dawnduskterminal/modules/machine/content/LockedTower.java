package com.dawnduskterminal.modules.machine.content;

import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.BLOCKS;
import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.BLOCK_ENTITIES;
import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.ITEMS;

import com.dawnduskterminal.modules.machine.block.LockedTowerBlock;
import com.dawnduskterminal.modules.machine.block.entity.LockedTowerBlockEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class LockedTower {
    public static final String ID = "locked_tower_block";
    public static final DeferredBlock<LockedTowerBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            LockedTowerBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(10.0F, 6.0F)
                    .sound(SoundType.WOOD)
                    .pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LockedTowerBlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    ID,
                    () -> BlockEntityType.Builder.of(LockedTowerBlockEntity::new, BLOCK.get())
                            .build(null));

    public static void touch() {}

    private LockedTower() {}
}
