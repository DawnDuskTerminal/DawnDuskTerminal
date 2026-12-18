package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.entity.RagdollBackend.Kind;

/** 共用活体盔甲骨架的外观编号同时用于同步与归档。零保留给已有的活体盔甲。 */
public enum HumanoidAppearance {
    ARMOR(0, Kind.LIVING_ARMOR, false),
    ZOMBIE(1, Kind.ZOMBIE, false),
    ZOMBIE_LEFT(2, Kind.ZOMBIE, true),
    LOYAL_ZOMBIE(3, Kind.LOYAL_ZOMBIE, false),
    LOYAL_ZOMBIE_LEFT(4, Kind.LOYAL_ZOMBIE, true);

    private static final HumanoidAppearance[] ALL = values();
    private final int id;
    public final Kind kind;
    public final boolean leftHanded;

    HumanoidAppearance(int id, Kind kind, boolean leftHanded) {
        this.id = id;
        this.kind = kind;
        this.leftHanded = leftHanded;
    }

    static int encode(Kind kind, boolean leftHanded) {
        if (kind == Kind.LIVING_ARMOR) return ARMOR.id;
        for (var appearance : ALL) {
            if (appearance.kind == kind && appearance.leftHanded == leftHanded) return appearance.id;
        }
        throw new IllegalArgumentException("人形外观不受支持：" + kind);
    }

    public static HumanoidAppearance decode(int id) {
        for (var appearance : ALL) if (appearance.id == id) return appearance;
        return null;
    }
}
