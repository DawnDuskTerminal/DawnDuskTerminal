package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.creature.entity.CarminiteFireball;
import com.dawnduskterminal.modules.creature.entity.GhastKin;
import com.dawnduskterminal.modules.machine.content.CarminiteFire;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 方块射线与实体结算分别读取威力。仅替换母机火球在方块射线起点处的第一次读取。 */
@Mixin(Explosion.class)
public abstract class CarminiteFireballExplosionMixin {
    /** 在原版选定的起火点直接放置砷铅铁火焰，避免原版火焰触发更新或蔓延。 */
    @WrapOperation(
            method = "finalizeExplosion(Z)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/block/BaseFireBlock;getState(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState ddt$ghastFire(BlockGetter blocks, BlockPos pos, Operation<BlockState> original) {
        if (blocks instanceof Level level
                && GhastKin.carminiteIgnition(((Explosion) (Object) this).getDirectSourceEntity(), level, pos)) {
            return CarminiteFire.BLOCK.get().defaultBlockState();
        }
        return original.call(blocks, pos);
    }

    @ModifyExpressionValue(
            method = "explode()V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/Explosion;radius:F", ordinal = 0),
            require = 1)
    private float ddt$blockPower(float power) {
        return ((Explosion) (Object) this).getDirectSourceEntity() instanceof CarminiteFireball
                ? CarminiteFireball.BLOCK_POWER
                : power;
    }
}
