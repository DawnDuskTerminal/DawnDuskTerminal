package com.dawnduskterminal.modules.portal.content;

import static com.dawnduskterminal.modules.portal.registry.ModPortal.FLUIDS;
import static com.dawnduskterminal.modules.portal.registry.ModPortal.FLUID_TYPES;

import com.dawnduskterminal.modules.portal.logic.PortalFluidLight;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * 传送门流体在流动行为与（客户端）渲染行为上都照搬 {@code minecraft:water}
 *
 * <ul>
 *   <li><b>流动</b>：{@link #properties()} 原样带着水的数值
 *       （{@code tickRate 5}、{@code slopeFindDistance 4}、{@code levelDecreasePerBlock 1}、
 *       {@code explosionResistance 100.0F}，见 {@code WaterFluid} / {@code Fluids.waterProperties}），
 *       而且两个流体都不再覆写 {@code tick}。真正负责扩散的 {@code FlowingFluid.tick} 因此用的是继承
 *       实现，一般扩散与原版水一致，晨昏线维度的长距离下落交给装饰瀑布。这一点很关键，因为本流体就是晨昏线维度的
 *       {@code default_fluid}（海洋 含水层 泉 湖全部按传送门流体生成）</li>
 *   <li><b>渲染</b>：静止与流动贴图带真实 alpha 通道
 *       （{@code portal_fluid_still.png} / {@code portal_fluid_flow.png} 统一是 230/255），所以流体
 *       必须画在半透明区块层。该注册在 {@link com.dawnduskterminal.client.DdtClient} 里，对照原版给
 *       {@code Fluids.WATER} / {@code Fluids.FLOWING_WATER} 的 {@code ItemBlockRenderTypes} 条目</li>
 * </ul>
 */
public final class PortalFluid {
    /** 流体类型与流体处于两个注册表，但共用同一个 ID */
    public static final String ID = "portal_fluid";

    public static final DeferredHolder<FluidType, FluidType> TYPE = FLUID_TYPES.register(
            ID,
            () ->
                    new FluidType(FluidType.Properties.create()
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
                            .sound(SoundActions.BUCKET_EMPTY, net.minecraft.sounds.SoundEvents.BUCKET_EMPTY)) {
                        @Override
                        public int getLightLevel(FluidState state, BlockAndTintGetter level, BlockPos pos) {
                            return PortalFluidLight.emission(state, level, pos);
                        }
                    });

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> FLUID =
            FLUIDS.register(ID, () -> new BaseFlowingFluid.Source(properties()));

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> FLOWING =
            FLUIDS.register("flowing_portal_fluid", () -> new FallingPortalFluid(properties()));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private PortalFluid() {}

    /**
     * 原版水的流动属性，逐值照拄：
     *
     * <pre>
     * FlowingFluid.Properties waterProperties = new FlowingFluid.Properties(FluidTypes.WATER, FLOWING_WATER, WATER)
     *     .block(Blocks.WATER)
     *     .bucket(Items.WATER_BUCKET)
     *     .tickRate(5)
     *     .slopeFindDistance(4)
     *     .levelDecreasePerBlock(1)
     *     .explosionResistance(100.0F);
     * </pre>
     *
     * <p>有意不照拄水的地方：
     * <ul>
     *   <li>{@code canConvertToSource}：{@code WaterFluid} 跟随水源游戏规则，但传送门流体的
     *       {@link FluidType} 保持 {@code canConvertToSource(false)}，所以两个相邻源不会生出第三个
     *       （不会无限传送门流体）</li>
     *   <li>{@code canBeReplacedWith}：{@code BaseFlowingFluid} 的实现是拿流体和自己比，而不是判断
     *       {@code #minecraft:water}，所以从上方落下的外来水不会被吞掉</li>
     * </ul>
     */
    private static BaseFlowingFluid.Properties properties() {
        return new BaseFlowingFluid.Properties(TYPE, FLUID, FLOWING)
                .block(PortalFluidBlock.BLOCK)
                .bucket(Canocan.BUCKET)
                .slopeFindDistance(4)
                .levelDecreasePerBlock(1)
                .tickRate(5)
                .explosionResistance(100.0F);
    }
}
