package com.dawnduskterminal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.machine.content.ScorchingTwilightFluid;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ScorchingTwilightRegistry {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, DawnDuskTerminal.MOD_ID);
    public static final DeferredRegister<net.minecraft.world.level.material.Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, DawnDuskTerminal.MOD_ID);

    /** 流体类型、流体与方块处于三个注册表，但共用同一个 ID */
    public static final String ID = "enthu_fluid";

    public static final DeferredHolder<FluidType, FluidType> TYPE = FLUID_TYPES.register(
            ID,
            () -> new FluidType(FluidType.Properties.create()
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
                    .sound(SoundActions.BUCKET_EMPTY, net.minecraft.sounds.SoundEvents.BUCKET_EMPTY_LAVA)));

    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, ScorchingTwilightFluid.Source> SOURCE =
            FLUIDS.register(ID, ScorchingTwilightFluid.Source::new);

    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, ScorchingTwilightFluid.Flowing>
            FLOWING = FLUIDS.register("flowing_enthu_fluid", ScorchingTwilightFluid.Flowing::new);

    private ScorchingTwilightRegistry() {}

    public static void register(IEventBus bus) {
        FLUID_TYPES.register(bus);
        FLUIDS.register(bus);
    }
}
