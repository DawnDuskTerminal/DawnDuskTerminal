package com.dawnduskterminal.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public final class DimensionRegistry {
    public static final ResourceKey<Level> CHRONO =
            ResourceKey.create(Registries.DIMENSION, com.dawnduskterminal.DawnDuskTerminal.id("chrono"));

    private DimensionRegistry() {}
}
