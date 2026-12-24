package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.experiment.item.JukeboxRequiem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 唱片机里的镇魂曲：每 tick 的那一段，以及物品进宫时摇一支曲子
 *
 * <p>原版唱片机没有任何「每 tick 处理一下里面那件物品」的公开钩子，但它在装了唱片之后会 tick 方块实体，
 * 而 {@code JukeboxBlockEntity#tick} 是静态方法，直接就是推进点。客户端也会 tick 同一个方法
 * （{@code LevelChunk#updateBlockEntityTicker} 不分端），所以这里先判服务端再做事，客户端不准扣耐久
 *
 * <p>「曲子放完」与耐久都不归原版管：原版只认物品上的组件，同一件物品永远同一支曲子，
 * 也不会碰耐久。摇曲子放在 {@code setTheItem} 的头上——那一刻物品还没被读，
 * 组件一改，紧接着的 {@code play} 用的就是新曲子；漏斗投料也走同一条路
 *
 * <p>投入者不在这里：它记在物品自己的组件上，见 {@code DataComponentRegistry#REQUIEM_OWNER}，
 * 随物品一起存档，方块实体不必另存一份
 */
@Mixin(JukeboxBlockEntity.class)
public abstract class JukeboxBlockEntityMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private static void ddt$tickRequiem(
            Level level, BlockPos pos, BlockState state, JukeboxBlockEntity jukebox, CallbackInfo ci) {
        if (level instanceof ServerLevel server) {
            JukeboxRequiem.tick(server, pos, jukebox);
        }
    }

    @Inject(method = "setTheItem", at = @At("HEAD"))
    private void ddt$pickRequiemTrack(ItemStack stack, CallbackInfo ci) {
        JukeboxRequiem.onTheItemSet((JukeboxBlockEntity) (Object) this, stack);
    }
}
