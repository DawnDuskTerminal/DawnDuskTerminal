package com.dawnduskterminal.modules.experiment.block;

import com.dawnduskterminal.modules.experiment.content.Experiment114;
import com.dawnduskterminal.modules.experiment.item.Experiment114Item;
import com.dawnduskterminal.modules.food.common.FoodValue;
import com.dawnduskterminal.modules.food.common.SlicedCakeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * 试验物品 114 摆下来的样子：暮色森林的试验物品 115 方块 {@link twilightforest.init.TFBlocks#EXPERIMENT_115} 的衍生物
 *
 * <p>共用部分见 {@link SlicedCakeBlock}：{@code slices} 按剩余片数记（1 到 8）、切口形状、支撑判定、空手吃片与
 * 比较器的基准输出。模型与侧、底、切口三张贴图直接用 115 的（{@code twilightforest:block/experiment115/*}），
 * 顶面换成本模组自己的 {@code dawnduskterminal:block/experiment114_top}
 *
 * <p>与 115 的不同之处：
 * <ol>
 *   <li>摆下来就是满的 8 片：115 的默认态是 {@code omnomnom=7}（只剩 1 片），这里的默认态是 {@code slices=8}
 *   <li>拿 114 点缺口是<b>一次补满</b>，115 一次只补一片，见 {@link #useItemOn}
 *   <li>潜行拿东西点一下收走只对全满的方块生效，吃到一半的收不走，见 {@link #useItemOn}
 *   <li>吃掉一片时额外随机放一声恶魂受伤，见 {@link #afterEatingSlice}
 *   <li>撒过红石粉的那版（{@code wailing=true}）不再自己补片，改成收到一次红石信号时随机放一声恶魂受伤，
 *       见 {@link #neighborChanged}。所以本方块没有 {@code randomTicks()}：115 的随机刻只用于给 {@code regenerate}
 *       那版补片，我们这版不补片，随机刻没有事可做
 *   <li>比较器与直连信号按剩余片数算：比较器输出 {@code slices + (wailing ? 7 : 0)}，
 *       直连信号输出 {@code 15 - (8 - slices) * 2}，与 115 的公式 {@code 8 - omnomnom} 和 {@code 15 - omnomnom * 2} 等价
 * </ol>
 *
 * <p>没有战利品表，敲下来什么都不掉，和 115 一致
 */
public class Experiment114Block extends SlicedCakeBlock {
    /**
     * 每片的数值：4 点饥饿、2.4 点饱和度，与 115 的 4 点、0.3 系数相同
     */
    public static final FoodValue SLICE_VALUE = new FoodValue(4, 2.4F);

    public static final String WAILING_NAME = "wailing";

    /**
     * 撒过红石粉的那版。115 用它标记「会自己补片」，我们用它标记「会叫」
     */
    public static final BooleanProperty WAILING = BooleanProperty.create(WAILING_NAME);

    /**
     * 一次红石信号会引来好几轮邻居更新，用一次方块刻把同一波压成一声
     *
     * <p>红石粉靠方块刻去重，不再多一个 {@code powered} 状态，状态集与 115 保持一样
     */
    private static final int SIGNAL_SOUND_DELAY = 4;

    public Experiment114Block(Properties properties) {
        // 与 115 的第一处差别：摆下来就是满的 8 片（115 的默认态是 7）。
        // BooleanProperty 的 any() 先取 true，所以 wailing 必须显式写一遍
        super(properties, SLICE_VALUE, FULL_SLICES);
        this.registerDefaultState(this.defaultBlockState().setValue(WAILING, false));
    }

    /**
     * 拿 114 补片、拿红石粉换成会叫的那版、潜行收走
     *
     * <p>骨架照 115，两处按本模组的规格改：拿 114 点缺口是**一次补满**（115 一次只补一片）；潜行收走只对
     * 全满的方块生效，吃到一半的收不走。补片与撒粉用的物品都是我们自己的 114 与红石粉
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

        if (player.isSecondaryUseActive()) {
            // 只有全满的收得走，吃到一半的收不走
            if (state.getValue(WAILING) || slices != FULL_SLICES) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }

            level.removeBlock(pos, false);
            player.playSound(SoundEvents.ITEM_PICKUP, 0.5F, 1.0F);
            if (!player.isCreative()) {
                ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(Experiment114.ITEM.get()));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }

        if (stack.is(Experiment114.ITEM.get())) {
            // 一次补满，不是补一片
            return refill(level, pos, state, player, stack, FULL_SLICES);
        }

        // 撒红石粉
        if (!state.getValue(WAILING) && slices == FULL_SLICES && stack.is(Items.REDSTONE)) {
            level.setBlockAndUpdate(pos, state.setValue(WAILING, true));
            level.playSound(
                    null, pos, state.getSoundType(level, pos, player).getPlaceSound(), SoundSource.BLOCKS, 1.0F, 1.0F);
            stack.consume(1, player);
            if (player instanceof ServerPlayer) {
                player.awardStat(Stats.ITEM_USED.get(Items.REDSTONE));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }

        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /**
     * 吃完那一下额外随机放一声恶魂受伤，其余同 {@link SlicedCakeBlock#useWithoutItem}
     */
    @Override
    protected void afterEatingSlice(Level level, BlockPos pos) {
        if (!level.isClientSide) {
            Experiment114Item.playGhastHurt(level, pos);
        }
    }

    /**
     * 与 115 的第三处差别：115 在这里给 {@code regenerate} 那版补片，我们那版不补片，改成收到一次红石信号
     * 随机放一声恶魂受伤
     *
     * <p>只有 {@code wailing} 版会响，普通 114 收到信号没反应
     */
    @Override
    protected void neighborChanged(
            BlockState state, Level level, BlockPos pos, Block fromBlock, BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, fromBlock, fromPos, isMoving);
        if (level.isClientSide || !state.getValue(WAILING) || !level.hasNeighborSignal(pos)) {
            return;
        }
        if (level.getBlockTicks().hasScheduledTick(pos, this)) {
            return;
        }
        // 排进去的方块刻只当去重标记用，不打算被处理；声音就在这里立刻放
        level.scheduleTick(pos, this, SIGNAL_SOUND_DELAY);
        Experiment114Item.playGhastHurt(level, pos);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WAILING);
    }

    /**
     * {@code slices + (wailing ? 7 : 0)}，与 115 的 {@code 8 - omnomnom} 那套公式等价
     */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return state.getValue(SLICES) + (state.getValue(WAILING) ? 7 : 0);
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return state.getValue(WAILING);
    }

    /**
     * {@code 15 - (8 - slices) * 2}，与 115 的 {@code 15 - omnomnom * 2} 等价
     */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return state.getValue(WAILING) ? 15 - (FULL_SLICES - state.getValue(SLICES)) * 2 : 0;
    }
}
