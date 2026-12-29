package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.experiment.item.GhastTrapProcess;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeTools;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 双端共用方块交互距离。切换主手立即恢复原有距离，实体攻击距离保持不变。 */
@Mixin(Player.class)
abstract class TowerToolReachMixin {
    @ModifyReturnValue(method = "blockInteractionRange", at = @At("RETURN"))
    private double ddt$trapReach(double reach) {
        Player player = (Player) (Object) this;
        return UpgradeTools.rune(player.getMainHandItem()) == TowerRune.GHAST_TRAP
                ? Math.max(reach, GhastTrapProcess.LENGTH)
                : reach;
    }

    /** 原版服务端接收挖掘与使用封包时额外宽限一格。该宽限不得延长陷阱射程。 */
    @ModifyReturnValue(method = "canInteractWithBlock", at = @At("RETURN"))
    private boolean ddt$capTrapReach(boolean allowed, BlockPos pos, double padding) {
        Player player = (Player) (Object) this;
        if (!allowed || padding <= 0.0D || UpgradeTools.rune(player.getMainHandItem()) != TowerRune.GHAST_TRAP) {
            return allowed;
        }
        double reach = player.blockInteractionRange();
        return new AABB(pos).distanceToSqr(player.getEyePosition()) < reach * reach;
    }
}
