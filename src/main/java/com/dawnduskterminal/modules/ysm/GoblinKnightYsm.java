package com.dawnduskterminal.modules.ysm;

import com.dawnduskterminal.modules.creature.goblinknight.content.GoblinKnight;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** 四种配色共用同一副骨架和 YSM 默认的全身、手部动画。 */
public final class GoblinKnightYsm {
    private static final String ID = GoblinKnight.ID;
    public static final float SCALE = 0.7F;
    private static final List<ResourceLocation> ANIMATIONS =
            List.of(YsmModel.animation(ID, "main"), YsmModel.animation(ID, "arm"));

    public static final YsmModel MAIN = variant("main");
    public static final YsmModel SILVER_WOODSTOCK = variant("silver_woodstock");
    public static final YsmModel PHANTOM = variant("phantom");
    public static final YsmModel OLIVE_THISTLE = variant("olive_thistle");
    private static final List<YsmModel> APPEARANCES = List.of(MAIN, SILVER_WOODSTOCK, PHANTOM, OLIVE_THISTLE);

    public static YsmModel appearance(int id) {
        return id >= 0 && id < APPEARANCES.size() ? APPEARANCES.get(id) : MAIN;
    }

    private static YsmModel variant(String name) {
        return new YsmModel(ID, "main", YsmModel.texture(ID, name), ANIMATIONS, SCALE, YsmModel.Lighting.NORMAL);
    }

    private GoblinKnightYsm() {}
}
