package com.dawnduskterminal.modules.experiment.e115.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.e115.Experiment115CapBlock;
import com.dawnduskterminal.modules.experiment.e115.Experiment115PillarBlock;
import com.dawnduskterminal.modules.experiment.e115.Experiment115Shot;
import com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class Experiment115Pillar {
    public static final String ID = "experiment_115_pillar";
    public static final DeferredBlock<Experiment115PillarBlock> PILLAR = BLOCKS.registerBlock(
            ID,
            Experiment115PillarBlock::new,
            BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.WOOL).noOcclusion());
    public static final DeferredBlock<CarpetBlock> FLAKE = BLOCKS.registerBlock(
            ID + "_flake",
            CarpetBlock::new,
            BlockBehaviour.Properties.of()
                    .instabreak()
                    .noOcclusion()
                    .noCollission()
                    .sound(SoundType.SAND));
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(PILLAR);
    public static final DeferredItem<BlockItem> FLAKE_ITEM = ITEMS.registerSimpleBlockItem(FLAKE);

    public static final DeferredBlock<Experiment115CapBlock> CAP = BLOCKS.registerBlock(
            ID + "_cap",
            Experiment115CapBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(0.5F)
                    .noOcclusion()
                    .randomTicks()
                    .sound(SoundType.WOOL));
    public static final DeferredHolder<EntityType<?>, EntityType<Experiment115Shot>> SHOT = ExperimentRegistry.register(
            ID + "_shot",
            EntityType.Builder.of(Experiment115Shot::new, MobCategory.MISC)
                    .sized(0.65F, 0.4F)
                    .updateInterval(1));

    public static void touch() {}

    private Experiment115Pillar() {}
}
