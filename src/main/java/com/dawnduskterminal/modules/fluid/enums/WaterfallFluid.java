package com.dawnduskterminal.modules.fluid.enums;

import com.dawnduskterminal.modules.fluid.content.PassionateTwilight;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import com.dawnduskterminal.modules.fluid.logic.WaterfallSupply;
import com.dawnduskterminal.registry.DimensionRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/**
 * 保存在瀑布锚点中的流体种类。
 */
public enum WaterfallFluid implements StringRepresentable {
    UNSTABLE_LIQUID(UnstableLiquid.ID, UnstableLiquid.FLOWING::get),
    PASSIONATE_TWILIGHT(PassionateTwilight.ID, PassionateTwilight.FLOWING::get),
    WATER("water", () -> Fluids.FLOWING_WATER),
    LAVA("lava", () -> Fluids.FLOWING_LAVA);

    private static final WaterfallFluid[] ALL = values();

    private final String name;
    private final Supplier<FlowingFluid> flowing;

    WaterfallFluid(String name, Supplier<FlowingFluid> flowing) {
        this.name = name;
        this.flowing = flowing;
    }

    /**
     * 装饰段对应的流体种类
     *
     * <p>两种模组流体与水的 {@code isSame} 各自只认得自己的源与流动，岩浆同理，
     * 因此四种判定互不重叠，未知流体返回 {@code null}（其余模组的流体不走装饰瀑布）
     */
    @Nullable
    public static WaterfallFluid of(Fluid fluid) {
        for (WaterfallFluid type : ALL) {
            if (type.flowing().isSame(fluid)) {
                return type;
            }
        }
        return null;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public FlowingFluid flowing() {
        return flowing.get();
    }

    public boolean stopsDetachedFlow(Level level, BlockPos pos, FluidState state) {
        return !state.isEmpty()
                && state.getValue(FlowingFluid.FALLING)
                && level instanceof ServerLevel server
                && server.dimension().equals(DimensionRegistry.CHRONO)
                && !WaterfallSupply.isSupplied(server, pos, flowing());
    }
}
