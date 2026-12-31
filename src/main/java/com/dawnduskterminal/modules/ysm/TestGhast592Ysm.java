package com.dawnduskterminal.modules.ysm;

import com.dawnduskterminal.modules.creature.ghast.content.TestGhast592;

import java.util.List;

public final class TestGhast592Ysm {
    private static final String ID = TestGhast592.ID;
    public static final YsmModel MAIN = new YsmModel(
            ID,
            "main",
            YsmModel.texture(ID, "main"),
            List.of(
                    YsmModel.animation(ID, "main"),
                    TowerGhastYsm.MAIN.animations().getFirst()),
            TowerGhastYsm.MAIN.scale(),
            YsmModel.Lighting.NORMAL);

    private TestGhast592Ysm() {}
}
