package com.dawnduskterminal.modules.ysm;

import com.dawnduskterminal.modules.creature.ghast.content.GhastFruity;
import net.minecraft.resources.ResourceLocation;

public final class GhastFruityYsm {
    public static final YsmModel MAIN = new YsmModel(GhastFruity.ID, YsmModel.Lighting.NORMAL, "annoyed", "attack");
    public static final ResourceLocation HELD_BLOCK = YsmModel.file(GhastFruity.ID, "models/held_block.json");

    public static ResourceLocation geometry(boolean held) {
        return held ? HELD_BLOCK : MAIN.geometry();
    }

    private GhastFruityYsm() {}
}
