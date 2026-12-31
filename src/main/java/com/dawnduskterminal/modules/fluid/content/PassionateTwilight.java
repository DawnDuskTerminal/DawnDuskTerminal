package com.dawnduskterminal.modules.fluid.content;

import static com.dawnduskterminal.modules.fluid.registry.FluidRegistry.BLOCKS;
import static com.dawnduskterminal.modules.fluid.registry.FluidRegistry.FLUIDS;
import static com.dawnduskterminal.modules.fluid.registry.FluidRegistry.FLUID_TYPES;
import static com.dawnduskterminal.modules.fluid.registry.FluidRegistry.flowingFluidId;

import com.dawnduskterminal.modules.fluid.block.PassionateTwilightBlock;
import com.dawnduskterminal.modules.fluid.common.FluidBlocks;
import com.dawnduskterminal.modules.fluid.fluid.PassionateTwilightFluid;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * 热情的暮光
 */
public final class PassionateTwilight {

    /** 流体类型、流体与方块共用一个 id */
    public static final String ID = "passionate_twilight";

    public static final DeferredHolder<FluidType, FluidType> FLUID_TYPE =
            FLUID_TYPES.register(ID, () -> new FluidType(fluidTypeProperties()));

    public static final DeferredHolder<Fluid, PassionateTwilightFluid.Source> SOURCE =
            FLUIDS.register(ID, PassionateTwilightFluid.Source::new);

    public static final DeferredHolder<Fluid, PassionateTwilightFluid.Flowing> FLOWING =
            FLUIDS.register(flowingFluidId(ID), PassionateTwilightFluid.Flowing::new);

    /**
     * 热情的暮光的流体方块，行为见 {@link PassionateTwilightBlock}
     */
    public static final DeferredBlock<LiquidBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            props -> new PassionateTwilightBlock(SOURCE.get(), props),
            FluidBlocks.liquidBlockProperties(MapColor.FIRE));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private PassionateTwilight() {}

    /**
     * 热情的暮光的 {@link FluidType} 属性
     */
    private static FluidType.Properties fluidTypeProperties() {
        return FluidType.Properties.create()
                .density(3000)
                .viscosity(6000)
                .temperature(1300)
                .lightLevel(15)
                .canSwim(false)
                .canDrown(false)
                .canPushEntity(true)
                .canConvertToSource(false)
                .canHydrate(false)
                .motionScale(0.0023D)
                .supportsBoating(false)
                .rarity(Rarity.UNCOMMON)
                .sound(SoundActions.BUCKET_FILL, net.minecraft.sounds.SoundEvents.BUCKET_FILL_LAVA)
                .sound(SoundActions.BUCKET_EMPTY, net.minecraft.sounds.SoundEvents.BUCKET_EMPTY_LAVA);
    }
}
