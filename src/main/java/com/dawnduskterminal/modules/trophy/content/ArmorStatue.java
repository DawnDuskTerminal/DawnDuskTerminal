package com.dawnduskterminal.modules.trophy.content;

import com.dawnduskterminal.modules.terrain.content.TerrainStones;
import com.dawnduskterminal.modules.trophy.block.ArmorStatueBlock;
import com.dawnduskterminal.modules.trophy.block.entity.ArmorStatueBlockEntity;
import com.dawnduskterminal.modules.trophy.entity.FallingArmorStatueEntity;
import com.dawnduskterminal.modules.trophy.registry.TrophyRegistry;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/** 两种石材的盔甲雕像共用方块实体和下落实体。 */
public final class ArmorStatue {
    public static final String ID = "armor_statue";

    /** 方块、落体和存档均按此顺序读写六个槽位。 */
    public static final List<EquipmentSlot> SLOTS = List.of(
            EquipmentSlot.MAINHAND,
            EquipmentSlot.OFFHAND,
            EquipmentSlot.FEET,
            EquipmentSlot.LEGS,
            EquipmentSlot.CHEST,
            EquipmentSlot.HEAD);

    public static final DeferredBlock<ArmorStatueBlock> CANOPY_STONE = register(TerrainStones.CANOPY_STONE);
    public static final DeferredBlock<ArmorStatueBlock> CHARNOCKITE = register(TerrainStones.CHARNOCKITE);
    public static final DeferredItem<BlockItem> CANOPY_STONE_ITEM =
            TrophyRegistry.ITEMS.registerSimpleBlockItem(CANOPY_STONE);
    public static final DeferredItem<BlockItem> CHARNOCKITE_ITEM =
            TrophyRegistry.ITEMS.registerSimpleBlockItem(CHARNOCKITE);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ArmorStatueBlockEntity>> BLOCK_ENTITY =
            TrophyRegistry.BLOCK_ENTITIES.register(
                    ID,
                    () -> BlockEntityType.Builder.of(ArmorStatueBlockEntity::new, CANOPY_STONE.get(), CHARNOCKITE.get())
                            .build(null));
    public static final DeferredHolder<EntityType<?>, EntityType<FallingArmorStatueEntity>> FALLING =
            TrophyRegistry.register(
                    "falling_" + ID,
                    EntityType.Builder.<FallingArmorStatueEntity>of(FallingArmorStatueEntity::new, MobCategory.MISC)
                            .sized(0.98F, 0.98F)
                            .clientTrackingRange(8)
                            .updateInterval(1));

    private static DeferredBlock<ArmorStatueBlock> register(DeferredBlock<Block> stone) {
        return TrophyRegistry.BLOCKS.register(
                stone.getId().getPath() + "_" + ID,
                () -> new ArmorStatueBlock(BlockBehaviour.Properties.ofFullCopy(stone.get())
                        .noLootTable()
                        .noOcclusion()
                        .pushReaction(PushReaction.BLOCK)));
    }

    public static void touch() {}

    private ArmorStatue() {}
}
