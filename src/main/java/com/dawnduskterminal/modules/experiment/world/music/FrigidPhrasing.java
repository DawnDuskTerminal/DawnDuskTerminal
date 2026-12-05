package com.dawnduskterminal.modules.experiment.world.music;

import java.util.Arrays;

/** 寒带乐句的节奏写法由动机决定，同一动机再现时保留原有写法。 */
public enum FrigidPhrasing {
    RESPONSE,
    BROAD,
    PULSE;

    public static FrigidPhrasing of(Motif motif) {
        int hash = 31 * Arrays.hashCode(motif.sixteenths()) + Arrays.hashCode(motif.steps());
        return switch (Math.floorMod(hash, 3)) {
            case 0 -> RESPONSE;
            case 1 -> BROAD;
            default -> PULSE;
        };
    }
}
