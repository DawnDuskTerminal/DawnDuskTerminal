package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.experiment.upgrade.UpgradeTools;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;

/** 在 NeoForge 结算方块快照及放置事件之后才追加下一格操作。 */
@Mixin(ItemStack.class)
abstract class TowerToolUseMixin {
    @WrapMethod(method = "useOn")
    private InteractionResult ddt$useAlongLine(UseOnContext context, Operation<InteractionResult> original) {
        return UpgradeTools.use(context, original::call);
    }
}
