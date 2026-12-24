package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.experiment.item.Experiment095Item;
import com.dawnduskterminal.modules.experiment.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxPlayable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 玩家亲手把 095 投进唱片机时，把投入者写进物品自己的组件
 *
 * <p>原版这条路只做三件事：看物品有没有 {@code minecraft:jukebox_playable} 组件、把物品塞进方块实体、
 * 记一笔 {@code PLAY_RECORD} 统计。谁放进去的没人管，而镇魂曲的场要对投入者免疫。
 *
 * <p>UUID 写进物品而不是方块实体：物品会被取出来、掉在地上、被漏斗吸走再塞进另一台唱片机，
 * 记在方块上就只认「这一次是谁塞的」，漏斗投料更是彻底没有投入者。记在物品上，
 * 掉落物本身就能认出主人，漏斗那一路什么都不用做
 *
 * <p>挂在返回处而不是开头，是因为要等方块实体真的装好物品才知道塞的是哪一件；
 * 判据也取方块实体里那件物品，原参数 {@code stack} 在插入成功之后已经被缩成空了
 */
@Mixin(JukeboxPlayable.class)
public final class JukeboxPlayableMixin {
    @Inject(method = "tryInsertIntoJukebox", at = @At("RETURN"))
    private static void ddt$stampRequiemOwner(
            Level level,
            BlockPos pos,
            ItemStack stack,
            Player player,
            CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (level.isClientSide || !cir.getReturnValue().consumesAction()) {
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof JukeboxBlockEntity jukebox)) {
            return;
        }
        ItemStack stored = jukebox.getTheItem();
        if (!(stored.getItem() instanceof Experiment095Item)) {
            return;
        }
        stored.set(DataComponentRegistry.REQUIEM_OWNER, player.getUUID());
        jukebox.setChanged();
    }
}
