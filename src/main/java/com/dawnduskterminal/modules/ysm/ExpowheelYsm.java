package com.dawnduskterminal.modules.ysm;

import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;

import java.util.List;

public final class ExpowheelYsm {
    public static final YsmModel MAIN = new YsmModel(
            ExpowheelFleshbook.ID,
            "main",
            TowerGhastYsm.MAIN.texture(),
            List.of(YsmModel.animation(ExpowheelFleshbook.ID, "main")),
            1,
            YsmModel.Lighting.FULL_BRIGHT);

    private ExpowheelYsm() {}
}
