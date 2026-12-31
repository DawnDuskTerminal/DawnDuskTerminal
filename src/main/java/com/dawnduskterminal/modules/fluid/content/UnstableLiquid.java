package com.dawnduskterminal.modules.fluid.content;

import static com.dawnduskterminal.modules.fluid.registry.FluidRegistry.BLOCKS;
import static com.dawnduskterminal.modules.fluid.registry.FluidRegistry.FLUIDS;
import static com.dawnduskterminal.modules.fluid.registry.FluidRegistry.FLUID_TYPES;
import static com.dawnduskterminal.modules.fluid.registry.FluidRegistry.flowingFluidId;

import com.dawnduskterminal.modules.fluid.common.FluidBlocks;
import com.dawnduskterminal.modules.fluid.fluid.FallingUnstableLiquid;
import com.dawnduskterminal.modules.portal.block.PortalBlock;
import com.dawnduskterminal.modules.portal.logic.PortalFluidLight;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * 不稳定液体在流动行为与（客户端）渲染行为上都照搬 {@code minecraft:water}
 *
 * <ul>
 *   <li><b>流动</b>：{@link #properties()} 原样带着水的数值 {@link net.minecraft.world.level.material.WaterFluid}
 *       而且两个流体都不再覆写 {@code tick}。真正负责扩散的 {@code FlowingFluid.tick} 因此用的是继承
 *       实现，一般扩散与原版水一致，晨昏线维度的长距离下落交给装饰瀑布。这一点很关键，因为本流体就是晨昏线维度的
 *       {@code default_fluid}（海洋 含水层 泉 湖全部按不稳定液体生成）</li>
 *   <li><b>渲染</b>：静止与流动贴图带真实 alpha 通道
 *       （{@code unstable_liquid_still.png} / {@code unstable_liquid_flow.png} 统一是 230/255），所以流体
 *       必须画在半透明区块层。该注册在 {@link com.dawnduskterminal.client.DdtClient} 里，对照原版给
 *       {@code Fluids.WATER} / {@code Fluids.FLOWING_WATER} 的 {@code ItemBlockRenderTypes} 条目</li>
 * </ul>
 */
public final class UnstableLiquid {
    /**
     * 流体类型与流体处于两个注册表，但共用同一个 ID
     */
    public static final String ID = "unstable_liquid";

    public static final DeferredHolder<FluidType, FluidType> TYPE =
            FLUID_TYPES.register(ID, () -> new FluidType(fluidTypeProperties()) {
                @Override
                public int getLightLevel(FluidState state, BlockAndTintGetter level, BlockPos pos) {
                    return PortalFluidLight.emission(state, level, pos);
                }
            });

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> SOURCE =
            FLUIDS.register(ID, () -> new BaseFlowingFluid.Source(properties()));

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> FLOWING =
            FLUIDS.register(flowingFluidId(ID), () -> new FallingUnstableLiquid(properties()));

    /**
     * 晨昏线维度的 {@code default_fluid}，也是各维度水池灌门时的门内方块
     */
    public static final DeferredBlock<PortalBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            props -> new PortalBlock(SOURCE.get(), props),
            FluidBlocks.dynamicLiquidBlockProperties(MapColor.COLOR_CYAN));

    /**
     * 触发本类静态初始化：注册字段只有在这一刻才会进入注册表
     */
    public static void touch() {}

    private UnstableLiquid() {}

    /**
     * 不稳定液体的 {@link FluidType} 属性
     */
    private static FluidType.Properties fluidTypeProperties() {
        return FluidType.Properties.create()
                .density(1600)
                .viscosity(1200)
                .lightLevel(PortalFluidLight.SURFACE_LIGHT)
                .canSwim(true)
                .canDrown(false)
                .canPushEntity(true)
                .canConvertToSource(false)
                .canHydrate(false)
                .motionScale(0.014D)
                .supportsBoating(false)
                .rarity(Rarity.UNCOMMON)
                .sound(SoundActions.BUCKET_FILL, net.minecraft.sounds.SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY, net.minecraft.sounds.SoundEvents.BUCKET_EMPTY);
    }

    /**
     * 原版水的流动属性，逐值照抄
     */
    private static BaseFlowingFluid.Properties properties() {
        return new BaseFlowingFluid.Properties(TYPE, SOURCE, FLOWING)
                .block(BLOCK)
                .bucket(Canocan.PORTAL_BUCKET)
                .slopeFindDistance(4)
                .levelDecreasePerBlock(1)
                .tickRate(5)
                .explosionResistance(100.0F);
    }
}
