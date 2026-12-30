package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.experiment.upgrade.UpgradeTools;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
abstract class TowerToolMiningMixin {
    @Shadow
    @Final
    protected ServerPlayer player;

    @Shadow
    private boolean isDestroyingBlock;

    @Shadow
    private BlockPos destroyPos;

    @Shadow
    private boolean hasDelayedDestroy;

    @Shadow
    private BlockPos delayedDestroyPos;

    @Unique
    @Nullable
    private ItemStack ddt$trapTool;

    @Unique
    @Nullable
    private ItemStack ddt$delayedTrapTool;

    /** 原版允许前一次挖掘进入延迟结算后立即开始下一次挖掘，两次操作分别记录工具。 */
    @WrapMethod(method = "handleBlockBreakAction")
    private void ddt$trackRemoteTool(
            BlockPos pos, Action action, Direction face, int height, int sequence, Operation<Void> original) {
        if (action == Action.STOP_DESTROY_BLOCK && pos.equals(destroyPos) && ddt$cancelRemote(ddt$trapTool, pos)) {
            isDestroyingBlock = false;
            return;
        }
        boolean pending = hasDelayedDestroy;
        original.call(pos, action, face, height, sequence);
        if (action == Action.START_DESTROY_BLOCK && isDestroyingBlock && pos.equals(destroyPos)) {
            ItemStack held = player.getMainHandItem();
            boolean trap = UpgradeTools.rune(held) == TowerRune.GHAST_TRAP;
            ddt$trapTool = trap && UpgradeTools.remote(player, pos) ? held : null;
            if (trap) UpgradeTools.pullAtBlock(player, pos, true);
        }
        if (!pending && hasDelayedDestroy) ddt$delayedTrapTool = ddt$trapTool;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void ddt$checkRemoteTool(CallbackInfo ci) {
        if (isDestroyingBlock && ddt$cancelRemote(ddt$trapTool, destroyPos)) isDestroyingBlock = false;
        if (hasDelayedDestroy && ddt$cancelRemote(ddt$delayedTrapTool, delayedDestroyPos)) hasDelayedDestroy = false;
        if (!isDestroyingBlock) ddt$trapTool = null;
        if (!hasDelayedDestroy) ddt$delayedTrapTool = null;
    }

    @Unique
    private boolean ddt$cancelRemote(@Nullable ItemStack tool, BlockPos pos) {
        if (tool == null
                || (player.getMainHandItem() == tool
                        && UpgradeTools.rune(tool) == TowerRune.GHAST_TRAP
                        && player.canInteractWithBlock(pos, 0.0D))) return false;
        var level = player.serverLevel();
        level.destroyBlockProgress(player.getId(), pos, -1);
        if (level.isLoaded(pos)) player.connection.send(new ClientboundBlockUpdatePacket(level, pos));
        return true;
    }

    @Inject(method = "incrementDestroyProgress", at = @At("RETURN"))
    private void ddt$pullWhileMining(BlockState state, BlockPos pos, int start, CallbackInfoReturnable<Float> cir) {
        if (UpgradeTools.rune(player.getMainHandItem()) == TowerRune.GHAST_TRAP) {
            UpgradeTools.pullAtBlock(player, pos, false);
        }
    }

    @WrapMethod(method = "destroyBlock")
    private boolean ddt$mineLine(BlockPos pos, Operation<Boolean> original) {
        return UpgradeTools.mine(player, pos, original::call);
    }
}
