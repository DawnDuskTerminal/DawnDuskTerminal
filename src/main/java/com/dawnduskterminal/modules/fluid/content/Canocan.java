package com.dawnduskterminal.modules.fluid.content;

import static com.dawnduskterminal.modules.fluid.registry.FluidRegistry.BLOCKS;
import static com.dawnduskterminal.modules.fluid.registry.FluidRegistry.BLOCK_ENTITIES;
import static com.dawnduskterminal.modules.fluid.registry.FluidRegistry.COMPONENTS;
import static com.dawnduskterminal.modules.fluid.registry.FluidRegistry.ITEMS;

import com.dawnduskterminal.modules.fluid.block.CanocanBlock;
import com.dawnduskterminal.modules.fluid.block.CanocanGlassBlock;
import com.dawnduskterminal.modules.fluid.block.entity.CanocanBlockEntity;
import com.dawnduskterminal.modules.fluid.item.CanocanBucketItem;
import com.dawnduskterminal.modules.fluid.item.CanocanFluidHandler;
import com.dawnduskterminal.modules.fluid.item.CanocanItem;
import com.dawnduskterminal.modules.fluid.item.FilledCanocanItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 流体模块负责注册苍穹罐及其装液形式。
 */
public final class Canocan {

    public static final String ID = "canocan";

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

    /** 单独注册通用装液罐，避免部分装液的罐参与空罐或满罐配方。 */
    public static final DeferredItem<FilledCanocanItem> FILLED =
            ITEMS.register(ID + "_filled", () -> new FilledCanocanItem(new Item.Properties().stacksTo(1)));

    /**
     * 罐装的不稳定液体
     */
    public static final DeferredItem<BucketItem> PORTAL_BUCKET = ITEMS.register(
            bucketId(UnstableLiquid.ID),
            () -> new CanocanBucketItem(UnstableLiquid.SOURCE.get(), new Item.Properties().stacksTo(1)));

    /**
     * 罐装的热情暮光
     */
    public static final DeferredItem<BucketItem> SCORCHING_BUCKET = ITEMS.register(
            bucketId(PassionateTwilight.ID),
            () -> new CanocanBucketItem(
                    PassionateTwilight.SOURCE.get(),
                    new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BLOCK_ENTITY.get(), (can, side) -> can.tank());
        event.registerItem(
                Capabilities.FluidHandler.ITEM,
                (stack, context) -> new CanocanFluidHandler(stack),
                ITEM.get(),
                FILLED.get(),
                PORTAL_BUCKET.get(),
                SCORCHING_BUCKET.get());
    }

    /**
     * 罐装物品的注册名：流体 id 加 {@code _bucket} 后缀
     */
    private static String bucketId(String fluidId) {
        return fluidId + "_bucket";
    }

    /**
     * 触发本类静态初始化：注册字段只有在这一刻才会进入注册表
     */
    public static void touch() {}

    private Canocan() {}
}
