package com.dawnduskterminal.modules.ysm;

import com.dawnduskterminal.modules.creature.ghast.content.TowerGhast;

import java.util.List;
import java.util.Map;

public final class TowerGhastYsm {
    private static final String ID = TowerGhast.ID;
    public static final YsmModel MAIN = new YsmModel(
            ID,
            "main",
            YsmModel.texture(ID, "ghast"),
            List.of(YsmModel.animation(ID, "main"), YsmModel.animation(ID, "extra")),
            0.7F,
            YsmModel.Lighting.NORMAL);

    private TowerGhastYsm() {}

    /** 首帧的 pre_parallel2 先于 parallel0 读取尺寸，因此初值须与后者的赋值规则一致。 */
    public static double initialSize(Map<String, Double> syncedRoaming) {
        double size = syncedRoaming.getOrDefault("roaming.size2", 0.0);
        return size == 0 ? 1 : size;
    }
}
