package com.dawnduskterminal.modules.portal.logic;

import com.dawnduskterminal.modules.material.content.Materials;
import com.dawnduskterminal.modules.portal.content.NetherGate;
import com.dawnduskterminal.modules.portal.content.PortalFluidBlock;
import com.dawnduskterminal.modules.portal.content.TwilightPoolPortal;
import com.dawnduskterminal.registry.DimensionRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import twilightforest.init.TFDimension;

import java.util.function.Supplier;

public enum PortalRoute {
    OVERWORLD(Level.OVERWORLD, PortalFluidBlock.BLOCK),
    TWILIGHT(TFDimension.DIMENSION_KEY, TwilightPoolPortal.BLOCK),
    NETHER(Level.NETHER, NetherGate.BLOCK);

    private final ResourceKey<Level> endpoint;
    private final Supplier<? extends Block> block;

    PortalRoute(ResourceKey<Level> endpoint, Supplier<? extends Block> block) {
        this.endpoint = endpoint;
        this.block = block;
    }

    public Block block() {
        return block.get();
    }

    public ResourceKey<Level> destination(ResourceKey<Level> source) {
        if (source.equals(DimensionRegistry.CHRONO)) return endpoint;
        return source.equals(endpoint) ? DimensionRegistry.CHRONO : null;
    }

    public static PortalRoute from(BlockState state) {
        for (PortalRoute route : values()) {
            if (state.is(route.block())) return route;
        }
        return null;
    }

    public static PortalRoute poolRoute(ResourceKey<Level> source, ItemStack stack) {
        if (stack.is(Items.DIAMOND) && source.equals(DimensionRegistry.CHRONO)) return TWILIGHT;
        if (!stack.is(Materials.ENCASED_DUST.get())) return null;
        if (source.equals(TFDimension.DIMENSION_KEY)) return TWILIGHT;
        return OVERWORLD.destination(source) == null ? null : OVERWORLD;
    }
}
