package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.terrain.content.RosyGround;
import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.world.ChronoRain;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** 霞耕地沿用原版耕作规则，退化时还原为霞土。 */
@Mixin(FarmBlock.class)
public abstract class FarmBlockMixin {
    @Unique
    private static final String DDT_DIRT =
            "Lnet/minecraft/world/level/block/Blocks;DIRT:Lnet/minecraft/world/level/block/Block;";

    /** 放置时上方受阻及触发踩踏事件时，使用与耕地对应的泥土。 */
    @ModifyExpressionValue(
            method = {"getStateForPlacement", "fallOn"},
            at = @At(value = "FIELD", target = DDT_DIRT))
    private Block ddt$placementAndTrampleDirt(Block original) {
        return (Object) this == RosyGround.ROSY_FARMLAND.get() ? RosyGround.ROSY_DIRT.get() : original;
    }

    /** 土径也调用此方法，因此须根据退化前的方块状态区分。 */
    @ModifyExpressionValue(method = "turnToDirt", at = @At(value = "FIELD", target = DDT_DIRT))
    private static Block ddt$revertedDirt(Block original, @Local(argsOnly = true) BlockState state) {
        return state.is(RosyGround.ROSY_FARMLAND.get()) ? RosyGround.ROSY_DIRT.get() : original;
    }

    /** 晨昏线的露天位置可能达不到原版降雨判定所需的天光亮度。 */
    @WrapOperation(
            method = "randomTick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerLevel;isRainingAt(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean ddt$rainOnRosyFarmland(ServerLevel level, BlockPos pos, Operation<Boolean> original) {
        if ((Object) this == RosyGround.ROSY_FARMLAND.get() && level.dimension().equals(DimensionRegistry.CHRONO)) {
            return ChronoRain.isExposed(level, pos);
        }
        return original.call(level, pos);
    }
}
