package com.dawnduskterminal.modules.ysm;

import com.dawnduskterminal.modules.creature.virtualimage.content.VirtualImage;

import java.util.List;

public final class VirtualImageYsm {
    public static final YsmModel MAIN = new YsmModel(
            VirtualImage.ID,
            "main",
            StringYsm.LARGE.texture(),
            List.of(YsmModel.animation(VirtualImage.ID, "main")),
            0.9375F,
            YsmModel.Lighting.FLUID_STRIP);

    private VirtualImageYsm() {}
}
