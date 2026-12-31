package com.dawnduskterminal.modules.ysm;

import com.dawnduskterminal.modules.creature.ghast.content.Ghasbigail;

public final class GhasbigailYsm {
    public static final YsmModel MAIN = new YsmModel(
            Ghasbigail.ID,
            "main",
            YsmModel.texture(Ghasbigail.ID, "main"),
            GhastFruityYsm.MAIN.animations(),
            1,
            YsmModel.Lighting.NORMAL,
            "annoyed",
            "attack");

    private GhasbigailYsm() {}
}
