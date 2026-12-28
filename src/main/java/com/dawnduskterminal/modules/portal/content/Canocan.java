package com.dawnduskterminal.modules.portal.content;

import static com.dawnduskterminal.modules.portal.registry.ModPortal.BLOCKS;
import static com.dawnduskterminal.modules.portal.registry.ModPortal.BLOCK_ENTITIES;
import static com.dawnduskterminal.modules.portal.registry.ModPortal.COMPONENTS;
import static com.dawnduskterminal.modules.portal.registry.ModPortal.ITEMS;

import com.dawnduskterminal.modules.machine.content.ScorchingTwilight;
import com.dawnduskterminal.modules.portal.block.CanocanBlock;
import com.dawnduskterminal.modules.portal.block.CanocanGlassBlock;
import com.dawnduskterminal.modules.portal.block.entity.CanocanBlockEntity;
import com.dawnduskterminal.modules.portal.item.CanocanBucketItem;
import com.dawnduskterminal.modules.portal.item.CanocanFluidHandler;
import com.dawnduskterminal.modules.portal.item.CanocanItem;
import com.dawnduskterminal.modules.portal.item.FilledCanocanItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class Canocan {
    public static final String ID = "canocan";
    public static final String BUCKET_ID = "portal_bucket";

    public static final DeferredBlock<CanocanBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            CanocanBlock::new,
            CanocanGlassBlock.glassProperties().lightLevel(state -> state.getValue(CanocanBlock.LIGHT)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CanocanBlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    ID,
                    () -> BlockEntityType.Builder.of(CanocanBlockEntity::new, BLOCK.get())
                            .build(null));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>> FLUID =
            COMPONENTS.registerComponentType(
                    ID + "_fluid",
                    builder -> builder.persistent(SimpleFluidContent.CODEC)
                            .networkSynchronized(SimpleFluidContent.STREAM_CODEC));

    public static final DeferredItem<CanocanItem> ITEM =
            ITEMS.register(ID, () -> new CanocanItem(BLOCK.get(), new Item.Properties()));
    public static final DeferredItem<BucketItem> BUCKET = ITEMS.register(
            BUCKET_ID, () -> new CanocanBucketItem(PortalFluid.FLUID.get(), new Item.Properties().stacksTo(1)));

    /** 单独注册通用装液罐，避免部分装液的罐参与空罐或满罐配方。 */
    public static final DeferredItem<FilledCanocanItem> FILLED =
            ITEMS.register(ID + "_filled", () -> new FilledCanocanItem(new Item.Properties().stacksTo(1)));

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BLOCK_ENTITY.get(), (can, side) -> can.tank());
        event.registerItem(
                Capabilities.FluidHandler.ITEM,
                (stack, context) -> new CanocanFluidHandler(stack),
                ITEM.get(),
                FILLED.get(),
                BUCKET.get(),
                ScorchingTwilight.ITEM.get());
    }

    public static void touch() {}

    private Canocan() {}
}
