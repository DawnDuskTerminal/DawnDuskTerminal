package com.dawnduskterminal.modules.ysm;

import com.dawnduskterminal.modules.creature.ranger.content.ForestRanger;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public final class ForestRangerYsm {
    private static final String ID = ForestRanger.ID;
    public static final ResourceLocation BASE = YsmModel.animation(ID, "main");
    public static final ResourceLocation ARM = YsmModel.animation(ID, "arm");
    public static final YsmModel MAIN = appearance("main", List.of(BASE, ARM));
    public static final List<YsmModel> APPEARANCES = List.of(MAIN, variant("variant_2"), variant("variant_3"));

    private static YsmModel variant(String name) {
        return appearance(name, List.of(YsmModel.animation(ID, name), BASE, ARM));
    }

    private static YsmModel appearance(String name, List<ResourceLocation> animations) {
        return new YsmModel(ID, name, YsmModel.texture(ID, name), animations, 0.7F, YsmModel.Lighting.NORMAL);
    }

    public static YsmModel appearance(int ordinal) {
        return ordinal >= 0 && ordinal < APPEARANCES.size() ? APPEARANCES.get(ordinal) : MAIN;
    }

    private ForestRangerYsm() {}
}
