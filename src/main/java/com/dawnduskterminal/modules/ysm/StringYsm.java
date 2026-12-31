package com.dawnduskterminal.modules.ysm;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.surface.content.Strings;

import java.util.List;

public final class StringYsm {
    public static final YsmModel MAIN = form("main", "still");
    public static final YsmModel LARGE = form("large", "flow");

    private static YsmModel form(String name, String fluid) {
        return new YsmModel(
                Strings.ID,
                name,
                DawnDuskTerminal.id("textures/block/unstable_liquid_" + fluid + ".png"),
                List.of(YsmModel.animation(Strings.ID, name)),
                1,
                YsmModel.Lighting.FLUID_STRIP);
    }

    public static YsmModel form(boolean large) {
        return large ? LARGE : MAIN;
    }

    private StringYsm() {}
}
