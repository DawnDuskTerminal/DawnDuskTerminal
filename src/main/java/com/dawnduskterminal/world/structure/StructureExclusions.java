package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.Structure;
import twilightforest.init.TFStructures;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 晨昏线结构由本模组的结构集和群系标签控制。外部结构还可能通过共用的海洋、丛林等标签匹配本维度，
 * 因此只允许下列外部注册项参与生成。
 */
public final class StructureExclusions {
    private static final Set<ResourceLocation> EXTERNAL = Set.of(
            ResourceLocation.withDefaultNamespace("ruined_portal"),
            ResourceLocation.withDefaultNamespace("ruined_portal_jungle"),
            ResourceLocation.withDefaultNamespace("ruined_portal_mountain"),
            ResourceLocation.withDefaultNamespace("ruined_portal_swamp"),
            ResourceLocation.withDefaultNamespace("shipwreck"),
            ResourceLocation.withDefaultNamespace("shipwreck_beached"),
            TFStructures.HOLLOW_TREE.location());

    private static final Set<ResourceLocation> LOGGED = ConcurrentHashMap.newKeySet();

    private StructureExclusions() {}

    public static void validate(Registry<Structure> structures) {
        for (ResourceLocation id : EXTERNAL) {
            if (!structures.containsKey(id)) {
                DawnDuskTerminal.LOGGER.warn("DawnDuskTerminal external structure {} is not registered", id);
            }
        }
    }

    public static boolean isAllowed(ResourceLocation id) {
        return DawnDuskTerminal.MOD_ID.equals(id.getNamespace()) || EXTERNAL.contains(id);
    }

    public static boolean isExcluded(ResourceLocation id) {
        return !isAllowed(id);
    }

    public static void logSuppressed(ResourceLocation id) {
        if (LOGGED.add(id)) {
            DawnDuskTerminal.LOGGER.info("DawnDuskTerminal structure {} is suppressed in the chrono dimension", id);
        }
    }
}
