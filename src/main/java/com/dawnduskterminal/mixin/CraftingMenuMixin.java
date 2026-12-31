package com.dawnduskterminal.mixin;

import com.dawnduskterminal.registry.BlockTagRegistry;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** 保留原版工作台的判定，仅为标签内的其他合成台补充相同的交互距离检查。 */
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuMixin {
    @Shadow
    @Final
    private ContainerLevelAccess access;

    @ModifyReturnValue(method = "stillValid(Lnet/minecraft/world/entity/player/Player;)Z", at = @At("RETURN"))
    private boolean ddt$stillValidForCraftingTables(boolean original, Player player) {
        return original
                || this.access.evaluate(
                        (level, pos) -> {
                            var state = level.getBlockState(pos);
                            return !state.is(Blocks.CRAFTING_TABLE)
                                    && state.is(BlockTagRegistry.CRAFTING_TABLES)
                                    && player.canInteractWithBlock(pos, 4.0);
                        },
                        false);
    }
}
