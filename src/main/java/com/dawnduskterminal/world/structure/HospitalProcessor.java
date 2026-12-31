package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.modules.experiment.e010.content.Experiment010;
import com.dawnduskterminal.registry.PotionRegistry;
import com.dawnduskterminal.registry.ProcessorRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import javax.annotation.Nullable;

/** 医院的酿造台在放置前写入药水，使瓶位外观与方块实体的物品保持一致。 */
public final class HospitalProcessor extends StructureProcessor {
    public static final HospitalProcessor INSTANCE = new HospitalProcessor();
    public static final MapCodec<HospitalProcessor> CODEC = MapCodec.unit(INSTANCE);

    private HospitalProcessor() {}

    @Override
    protected StructureProcessorType<?> getType() {
        return ProcessorRegistry.HOSPITAL.get();
    }

    @Override
    public StructureTemplate.StructureBlockInfo process(
            LevelReader level,
            BlockPos pos,
            BlockPos pivot,
            StructureTemplate.StructureBlockInfo raw,
            StructureTemplate.StructureBlockInfo current,
            StructurePlaceSettings settings,
            @Nullable StructureTemplate template) {
        var box = settings.getBoundingBox();
        if (box != null && !box.isInside(current.pos())) return current;
        var state = current.state();
        if (state.is(Experiment010.BLOCK.get())) {
            // 铁笼各面以世界方向存储，旋转时须同时变换四个水平面的连接状态。
            var rotated = state;
            for (var face : Direction.Plane.HORIZONTAL) {
                var target = settings.getRotation().rotate(face);
                rotated = rotated.setValue(
                        PipeBlock.PROPERTY_BY_DIRECTION.get(target),
                        state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(face)));
            }
            return new StructureTemplate.StructureBlockInfo(current.pos(), rotated, current.nbt());
        }
        if (!state.is(Blocks.BREWING_STAND)) {
            return TowerwoodStructure.rotateHollowLog(current, settings.getRotation());
        }

        // 与创造模式物品栏共用药水注册表和功能开关，专用服务器无需访问客户端类。
        var potions = level.registryAccess()
                .lookupOrThrow(Registries.POTION)
                .listElements()
                .filter(potion -> potion.value().isEnabled(level.enabledFeatures()))
                .toList();
        if (potions.isEmpty()) return current;
        var random = level instanceof WorldGenLevel world
                ? RandomSource.create(BandProcessor.positionHash(current.pos(), world.getSeed()))
                : settings.getRandom(current.pos());
        var items = NonNullList.withSize(5, ItemStack.EMPTY);
        for (int slot = 0; slot < BrewingStandBlock.HAS_BOTTLE.length; slot++) {
            boolean filled = random.nextInt(3) == 0;
            state = state.setValue(BrewingStandBlock.HAS_BOTTLE[slot], filled);
            if (filled) items.set(slot, bottle(potions.get(random.nextInt(potions.size()))));
        }
        var tag = current.nbt() == null ? new CompoundTag() : current.nbt().copy();
        ContainerHelper.saveAllItems(tag, items, level.registryAccess());
        return new StructureTemplate.StructureBlockInfo(current.pos(), state, tag);
    }

    private static ItemStack bottle(Holder<Potion> potion) {
        var type = potion.value();
        if (type == PotionRegistry.STABILITY.get() || type == PotionRegistry.LONG_STABILITY.get()) {
            return PotionContents.createItemStack(PotionRegistry.STABILITY_POTION.get(), potion);
        }
        if (type == PotionRegistry.COMPOUND_EROSION.get() || type == PotionRegistry.LONG_COMPOUND_EROSION.get()) {
            return PotionContents.createItemStack(PotionRegistry.COMPOUND_EROSION_POTION.get(), potion);
        }
        return PotionContents.createItemStack(Items.POTION, potion);
    }
}
