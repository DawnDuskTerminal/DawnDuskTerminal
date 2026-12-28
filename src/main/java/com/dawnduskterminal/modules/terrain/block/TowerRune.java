package com.dawnduskterminal.modules.terrain.block;

import net.minecraft.util.StringRepresentable;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** 空状态仅用于未镶嵌的塔木。 */
public enum TowerRune implements StringRepresentable {
    NONE,
    VANISHING_BLOCK,
    UNBREAKABLE_VANISHING_BLOCK,
    REAPPEARING_BLOCK,
    LOCKED_VANISHING_BLOCK,
    CARMINITE_BUILDER,
    ANTIBUILDER,
    CARMINITE_REACTOR,
    GHAST_TRAP,
    ENCASED_FIRE_JET,
    ENCASED_SMOKER,
    LOCKED_TOWER,
    TOWERDEV_BUILDER_TYPE2,
    ANTIBUILDER_TYPE2,
    E_115_REGENERATOR,
    EXPERIMENT_052,
    EXPERIMENT_065,
    EXPERIMENT_069;

    public static final List<TowerRune> VALUES =
            Arrays.stream(values()).filter(rune -> rune != NONE).toList();

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
