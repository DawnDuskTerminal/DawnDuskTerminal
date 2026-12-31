package com.dawnduskterminal.world;

import com.dawnduskterminal.modules.fluid.content.PassionateTwilight;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

/**
 * 「会伤人的流体」：不稳定液体（{@code unstable_liquid}，每 2 秒 2 点 {@code stability} 伤害，
 * 见 {@code PortalBlock#entityInside}）与热情的暮光（{@code passionate_twilight}，接触即 6 点
 * {@code passionate_twilight} 伤害，见 {@code PassionateTwilightBlock#entityInside}）
 *
 * <p>两者都是「沾上就掉血」，所以生物该把它们当成岩浆那样的危险格：寻路绕开
 * （{@code HazardousFluidPathingMixin}），没有寻路的那几个（恶魂变体）由
 * {@code AvoidHazardousFluidGoal} 自己退开
 *
 * <p>只认这两种流体本身，不认 {@code #minecraft:water} 那种「泡进去只是淹」的普通液体
 */
public final class HazardousFluid {
    /** 这一格流体是不是会伤人 */
    public static boolean isHazard(FluidState fluid) {
        Fluid type = fluid.getType();
        return type == UnstableLiquid.SOURCE.get()
                || type == UnstableLiquid.FLOWING.get()
                || type == PassionateTwilight.SOURCE.get()
                || type == PassionateTwilight.FLOWING.get();
    }

    /** 这一格流体是不是不稳定液体（{@code unstable_liquid}） */
    public static boolean isUnstableLiquid(FluidState fluid) {
        Fluid type = fluid.getType();
        return type == UnstableLiquid.SOURCE.get() || type == UnstableLiquid.FLOWING.get();
    }

    public static boolean isHazard(BlockGetter level, BlockPos pos) {
        return isHazard(level.getFluidState(pos));
    }

    private HazardousFluid() {}
}
