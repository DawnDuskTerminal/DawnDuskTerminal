package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.terrain.block.PottedFlowerBlock;
import com.dawnduskterminal.modules.terrain.block.entity.PottedFlowerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 花盆种下花之后，把花盘朝向定在「面朝放置者」这一侧
 *
 * <p>原版 {@code FlowerPotBlock#useItemOn} 只是查表换方块：它直接调 {@code level.setBlock}，
 * 既不调 {@code setPlacedBy}，也不给方块状态加朝向属性，所以花盆里的花拿不到「是谁放的」。
 * 而「花盘朝放置者」只能从玩家身上取，因此在这里补一手
 *
 * <p>取的是放置者视线方向的反向：玩家的视线从眼睛指出去，反向才是从花盘指回玩家，
 * 花盘于是面朝人。视线本身带仰角（栽花时玩家低头看花盆），反向之后这个仰角就变成花盘抬起的高度，
 * 所以这里存完整的视线向量而不是只取偏航角
 *
 * <p>注入到方法末尾：手上不是方块物品、内容没有登记、这一格放不下，这几条提前返回也会走到这里，
 * 因此还要再看一眼这一格现在是不是本模组的花盆——不是就什么都不做，失败路径不写数据
 *
 * <p>服务端与客户端各跑一次：客户端那一次让本地画面立即摆正，
 * 服务端那一次写进方块实体，并广播给周围玩家与存档
 */
@Mixin(FlowerPotBlock.class)
public abstract class FlowerPotPlacementMixin {
    @Inject(method = "useItemOn", at = @At("TAIL"))
    private void ddt$rememberPlacementFacing(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit,
            CallbackInfoReturnable<ItemInteractionResult> result) {
        if (!(level.getBlockState(pos).getBlock() instanceof PottedFlowerBlock)) {
            return;
        }
        if (level.getBlockEntity(pos) instanceof PottedFlowerBlockEntity potted) {
            potted.setPlacementFacing(player.getViewVector(1.0F).scale(-1.0D), level);
        }
    }
}
