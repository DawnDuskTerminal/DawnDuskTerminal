package com.dawnduskterminal.modules.material.content;

import static com.dawnduskterminal.modules.material.registry.MaterialRegistry.BLOCKS;
import static com.dawnduskterminal.modules.material.registry.MaterialRegistry.ITEMS;

import com.dawnduskterminal.modules.material.block.CarminitedLeatherBedBlock;
import com.dawnduskterminal.modules.material.block.CarminitedLeatherTableBlock;
import com.dawnduskterminal.registry.BlockSetTypeRegistry;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.world.poi.ExtendPoiTypesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.stream.Collectors;

/** 活性恶魂皮家具沿用原料的质地，外层为白地表皮，内衬为红色。 */
public final class CarminitedLeather {
    public static final String ID = "carminited_leather";

    public static final DeferredBlock<CarminitedLeatherBedBlock> BED = BLOCKS.registerBlock(
            ID + "_bed", CarminitedLeatherBedBlock::new, leather().noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<CarminitedLeatherTableBlock> TABLE = BLOCKS.registerBlock(
            ID + "_table", CarminitedLeatherTableBlock::new, leather().noOcclusion());
    public static final DeferredBlock<DoorBlock> DOOR = BLOCKS.register(
            ID + "_door",
            () -> new DoorBlock(
                    BlockSetTypeRegistry.CARMINITED_LEATHER,
                    leather().noOcclusion().pushReaction(PushReaction.DESTROY)));
    public static final DeferredBlock<TrapDoorBlock> TRAPDOOR = BLOCKS.register(
            ID + "_trapdoor",
            () -> new TrapDoorBlock(
                    BlockSetTypeRegistry.CARMINITED_LEATHER,
                    leather().noOcclusion().isValidSpawn(Blocks::never)));
    public static final DeferredBlock<WallBlock> WALL =
            BLOCKS.registerBlock(ID + "_wall", WallBlock::new, leather().forceSolidOn());

    public static final DeferredItem<BedItem> BED_ITEM =
            ITEMS.registerItem(ID + "_bed", properties -> new BedItem(BED.get(), properties.stacksTo(1)));
    public static final DeferredItem<BlockItem> TABLE_ITEM = ITEMS.registerSimpleBlockItem(TABLE);
    public static final DeferredItem<DoubleHighBlockItem> DOOR_ITEM =
            ITEMS.registerItem(ID + "_door", properties -> new DoubleHighBlockItem(DOOR.get(), properties));
    public static final DeferredItem<BlockItem> TRAPDOOR_ITEM = ITEMS.registerSimpleBlockItem(TRAPDOOR);
    public static final DeferredItem<BlockItem> WALL_ITEM = ITEMS.registerSimpleBlockItem(WALL);

    private static BlockBehaviour.Properties leather() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOL)
                .sound(SoundType.WOOL)
                .strength(0.8F);
    }

    /** 村民只认领床头，每张床仅提供一个住所。 */
    public static void registerBeds(ExtendPoiTypesEvent event) {
        event.addStatesToPoi(
                PoiTypes.HOME,
                BED.get().getStateDefinition().getPossibleStates().stream()
                        .filter(state -> state.getValue(BedBlock.PART) == BedPart.HEAD)
                        .collect(Collectors.toSet()));
    }

    public static void touch() {}

    private CarminitedLeather() {}
}
