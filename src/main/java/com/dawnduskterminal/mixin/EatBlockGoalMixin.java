package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.terrain.content.RosyGround;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** 采食目标直接引用草方块和泥土。仅替换脚下为霞草时的两个引用，保留原版采食和破坏判定。 */
@Mixin(EatBlockGoal.class)
public abstract class EatBlockGoalMixin {
    @Shadow
    @Final
    private Mob mob;

    @ModifyExpressionValue(
            method = {"canUse", "tick"},
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/level/block/Blocks;GRASS_BLOCK:Lnet/minecraft/world/level/block/Block;"))
    private Block ddt$grass(Block original) {
        return ddt$onRosyGrass() ? RosyGround.ROSY_GRASS.get() : original;
    }

    @ModifyExpressionValue(
            method = "tick",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/level/block/Blocks;DIRT:Lnet/minecraft/world/level/block/Block;"))
    private Block ddt$dirt(Block original) {
        return ddt$onRosyGrass() ? RosyGround.ROSY_DIRT.get() : original;
    }

    private boolean ddt$onRosyGrass() {
        return mob.level().getBlockState(mob.blockPosition().below()).is(RosyGround.ROSY_GRASS.get());
    }
}
