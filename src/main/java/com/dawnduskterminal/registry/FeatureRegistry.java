package com.dawnduskterminal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.terrain.content.CharnockitePebbles;
import com.dawnduskterminal.modules.terrain.content.Cycad;
import com.dawnduskterminal.modules.terrain.content.SteeleafOre;
import com.dawnduskterminal.modules.terrain.content.WhiteLand;
import com.dawnduskterminal.modules.terrain.world.CharnockiteLichenPatchFeature;
import com.dawnduskterminal.modules.terrain.world.CharnockitePebblesFeature;
import com.dawnduskterminal.modules.terrain.world.CycadFeature;
import com.dawnduskterminal.modules.terrain.world.FairyDianthusFeature;
import com.dawnduskterminal.modules.terrain.world.LamppostFeature;
import com.dawnduskterminal.modules.terrain.world.SteeleafOreFeature;
import com.dawnduskterminal.modules.terrain.world.SunflowerFeature;
import com.dawnduskterminal.modules.terrain.world.WhiteLandFeature;
import com.dawnduskterminal.modules.terrain.world.WildMagicTreeFeature;
import com.dawnduskterminal.world.ChronoFreezeFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FeatureRegistry {
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, DawnDuskTerminal.MOD_ID);

    public static final DeferredHolder<Feature<?>, WhiteLandFeature> WHITE_LAND =
            FEATURES.register(WhiteLand.ID, WhiteLandFeature::new);

    /** 接管 {@code minecraft:freeze_top_layer}，原版那个是在代码里放原版雪与冰 */
    public static final DeferredHolder<Feature<?>, ChronoFreezeFeature> FREEZE_TOP_LAYER =
            FEATURES.register("freeze_top_layer", ChronoFreezeFeature::new);

    /** 仙灵石竹的一簇：矮的那片先撒，高的几根在同一片里长，见 {@link FairyDianthusFeature} */
    public static final DeferredHolder<Feature<?>, FairyDianthusFeature> FAIRY_DIANTHUS =
            FEATURES.register("fairy_dianthus", FairyDianthusFeature::new);

    public static final DeferredHolder<Feature<?>, LamppostFeature> LAMPPOST =
            FEATURES.register("lamppost", LamppostFeature::new);

    public static final DeferredHolder<Feature<?>, CharnockiteLichenPatchFeature> CHARNOCKITE_LICHEN_PATCH =
            FEATURES.register("charnockite_lichen_patch", CharnockiteLichenPatchFeature::new);

    /** 向日葵的一簇：半径内撒若干株、每株 1~3 格，见 {@link SunflowerFeature} */
    public static final DeferredHolder<Feature<?>, SunflowerFeature> SUNFLOWER =
            FEATURES.register("sunflower", SunflowerFeature::new);

    public static final DeferredHolder<Feature<?>, WildMagicTreeFeature> WILD_MAGIC_TREE =
            FEATURES.register("wild_magic_tree", WildMagicTreeFeature::new);

    public static final DeferredHolder<Feature<?>, CharnockitePebblesFeature> CHARNOCKITE_PEBBLES =
            FEATURES.register(CharnockitePebbles.ID, CharnockitePebblesFeature::new);
    public static final DeferredHolder<Feature<?>, CycadFeature> CYCAD = FEATURES.register(Cycad.ID, CycadFeature::new);
    public static final DeferredHolder<Feature<?>, SteeleafOreFeature> STEELEAF_ORE =
            FEATURES.register(SteeleafOre.ID, SteeleafOreFeature::new);

    private FeatureRegistry() {}

    public static void register(IEventBus bus) {
        FEATURES.register(bus);
    }
}
