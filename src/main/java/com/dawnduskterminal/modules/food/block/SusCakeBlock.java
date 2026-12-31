package com.dawnduskterminal.modules.food.block;

import com.dawnduskterminal.modules.food.common.FoodValue;
import com.dawnduskterminal.modules.food.common.SlicedCakeBlock;
import com.dawnduskterminal.modules.food.enums.SusCakeFlavor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * 可疑蛋糕摆下来的样子：暮色森林试验物品 115 方块 {@link twilightforest.init.TFBlocks#EXPERIMENT_115} 的衍生物，交互逐条照 115
 *
 * <p><b>一块蛋糕是 8 片，物品就是一片</b>：摆下来是只剩 1 片的 {@code slices=1}（115 的默认态是 {@code omnomnom=7}），
 * 拿同一块蛋糕点一下缺口加一片、潜行点一下从缺口取回一片（只剩最后一片时整块取回），空手点吃一片。
 * 切口形状照 115，模型是 115 的那八个原样复制过来的；状态按剩余片数记（1 到 8），
 * 与 115 的咬口计数相反（比较器的输出两者相同，都是剩余片数），
 * 只把顶、侧、底、切口四张贴图换成各自那份 {@code dawnduskterminal:block/sus_cake_<口味>_*}
 *
 * <p>与 115 的差别有两处：
 * <ol>
 *   <li>吃一片给 {@link FoodValue} 指定的量：默认 {@link SusCakeFlavor.FoodValues#DEFAULT} 是 6 点饥饿、4 点饱和度，
 *       血橙与红丝绒那一档是 {@link SusCakeFlavor.FoodValues#EIGHT} 的 8 点饥饿、8 点饱和度；115 是一片 4 点饥饿、2.4 点饱和度
 *   <li><b>不需要撒红石粉就会自己补片</b>：115 要先拿红石粉点成 {@code regenerate=true} 那版才在随机刻里补片，
 *       这里没有 {@code regenerate} 状态，吃到一半就被随机刻一片一片补回去，见 {@link #randomTick}
 * </ol>
 *
 * <p>补片速度就是原版的随机刻速度：每一个随机刻被抽中一次补一片，没有额外的骰子（115 那版也一样），
 * 默认 {@code randomTickSpeed=3} 下期望间隔 4096/3 ≈ 1365 tick（约 68 秒）
 *
 * <p>方块属性 {@code noLootTable}、{@code pushReaction(DESTROY)}、{@code sound(WOOL)}、{@code strength(0.5)}
 * 照搬 115；不同的一处是 {@code randomTicks()}，因为这里真的要靠随机刻补片。没有战利品表，
 * 敲下来什么都不掉（115 同样没有），要收回只能照 115 那样潜行一片一片点
 */
public class SusCakeBlock extends SlicedCakeBlock {
    public SusCakeBlock(Properties properties) {
        this(properties, SusCakeFlavor.FoodValues.DEFAULT);
    }

    public SusCakeBlock(Properties properties, FoodValue foodValue) {
        // 摆下来是只剩 1 片：一块蛋糕要摆 8 次才满。没有 regenerate 之类的第二个状态
        super(properties, foodValue, MIN_SLICES);
    }

    /**
     * 与 115 的第二处差别：不用先撒红石粉，吃到一半就在随机刻里自己补一片
     *
     * <p>没有额外的骰子：随机刻每抽中这个方块一次就补一片，115 的 {@code regenerate} 那版也是这么写的
     */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int slices = state.getValue(SLICES);
        if (slices == FULL_SLICES) {
            return;
        }
        level.setBlockAndUpdate(pos, state.setValue(SLICES, slices + 1));
    }

    /**
     * 拿同一块蛋糕点缺口加一片、潜行点一下取回一片，两条都照 115
     *
     * <p>补片与取片用的都是本方块自己的物品（{@link #asItem()}），每种口味只认自己那一种；满片时再点不给补，
     * 回 {@link ItemInteractionResult#FAIL}
     */
    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        int slices = state.getValue(SLICES);

        // 潜行：从缺口取回一片，只剩 1 片时整块取走
        if (player.isSecondaryUseActive()) {
            removeSlice(level, pos, state);
            player.playSound(SoundEvents.ITEM_PICKUP, 0.5F, 1.0F);
            if (!player.isCreative()) {
                ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(this.asItem()));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }

        // 手持 item 时补片
        if (stack.is(this.asItem())) {
            // 一次只补一片，115 也是这么补的
            return refill(level, pos, state, player, stack, slices + 1);
        }

        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
}
