package com.dawnduskterminal.modules.food.common;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 分片蛋糕方块的共用部分：可疑蛋糕与试验物品 114 共用一套片数状态、切口形状、支撑判定与空手吃片流程
 *
 * <p>状态是剩余片数 {@code slices}（1 到 8），与暮色森林试验物品 115 的咬口计数 {@code omnomnom}（0 到 7）相反；
 * 比较器默认输出剩余片数，与 115 的公式 {@code 8 - omnomnom} 等价。
 * 补片、收走等交互差异留给子类
 */
public abstract class SlicedCakeBlock extends Block {
    /**
     * 满片时的片数
     */
    public static final int FULL_SLICES = 8;

    /**
     * 最少片数：只剩最后一片
     */
    public static final int MIN_SLICES = 1;

    public static final String SLICES_NAME = "slices";

    /**
     * 还剩几片：8 是满的，1 是只剩 1 片
     */
    public static final IntegerProperty SLICES = IntegerProperty.create(SLICES_NAME, MIN_SLICES, FULL_SLICES);

    private static final VoxelShape QUARTER_SHAPE = box(1.0D, 0.0D, 1.0D, 8.0D, 8.0D, 8.0D);
    private static final VoxelShape HALF_SHAPE = box(1.0D, 0.0D, 1.0D, 8.0D, 8.0D, 15.0D);
    private static final VoxelShape THREE_QUARTER_SHAPE =
            Shapes.join(HALF_SHAPE, box(8.0D, 0.0D, 8.0D, 15.0D, 8.0D, 15.0D), BooleanOp.OR);
    private static final VoxelShape FULL_SHAPE = box(1.0D, 0.0D, 1.0D, 15.0D, 8.0D, 15.0D);

    /**
     * 这一块的一片给多少
     */
    private final FoodValue foodValue;

    protected SlicedCakeBlock(Properties properties, FoodValue foodValue, int defaultSlices) {
        super(properties);
        this.foodValue = foodValue;
        this.registerDefaultState(this.stateDefinition.any().setValue(SLICES, defaultSlices));
    }

    public FoodValue foodValue() {
        return foodValue;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(SLICES)) {
            case 5, 6 -> THREE_QUARTER_SHAPE;
            case 3, 4 -> HALF_SHAPE;
            case 1, 2 -> QUARTER_SHAPE;
            default -> FULL_SHAPE;
        };
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return Block.canSupportCenter(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(
            BlockState state,
            Direction facing,
            BlockState facingState,
            LevelAccessor level,
            BlockPos currentPos,
            BlockPos facingPos) {
        return facing == Direction.DOWN && !state.canSurvive(level, currentPos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, facing, facingState, level, currentPos, facingPos);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SLICES);
    }

    /**
     * 输出剩余片数，与 115 的公式 {@code 8 - omnomnom} 等价
     */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return state.getValue(SLICES);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /**
     * 空手右键吃一片：按 {@link #foodValue()} 给数值，吃掉的这一片由 {@link #removeSlice} 扣掉
     */
    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.canEat(false)) {
            return InteractionResult.PASS;
        }

        player.awardStat(Stats.EAT_CAKE_SLICE);
        player.getFoodData().eat(foodValue.nutrition(), foodValue.saturationModifier());
        level.playSound(
                null, pos, SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
        afterEatingSlice(level, pos);

        int slices = state.getValue(SLICES);
        removeSlice(level, pos, state);

        if (player instanceof ServerPlayer serverPlayer) {
            CriteriaTriggers.CONSUME_ITEM.trigger(serverPlayer, new ItemStack(this.asItem(), slices));
            player.awardStat(Stats.ITEM_USED.get(this.asItem()));
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * 吃掉一片之后的附加效果，默认不做
     */
    protected void afterEatingSlice(Level level, BlockPos pos) {}

    /**
     * 取走或吃掉一片：还有剩余就减一片，只剩最后一片时整块移除
     */
    protected static void removeSlice(Level level, BlockPos pos, BlockState state) {
        int slices = state.getValue(SLICES);
        if (slices > MIN_SLICES) {
            level.setBlock(pos, state.setValue(SLICES, slices - 1), Block.UPDATE_ALL);
        } else {
            level.removeBlock(pos, false);
        }
    }

    /**
     * 用同一块蛋糕的物品给缺口补片：已满回 {@link ItemInteractionResult#FAIL}，否则把片数设到 {@code targetSlices}、
     * 放摆声、扣一个物品并触发放置进度。一次补一片与一次补满的差别只在 {@code targetSlices}
     */
    protected ItemInteractionResult refill(
            Level level, BlockPos pos, BlockState state, Player player, ItemStack stack, int targetSlices) {
        if (state.getValue(SLICES) == FULL_SLICES) {
            return ItemInteractionResult.FAIL;
        }
        level.setBlockAndUpdate(pos, state.setValue(SLICES, targetSlices));
        level.playSound(
                null, pos, state.getSoundType(level, pos, player).getPlaceSound(), SoundSource.BLOCKS, 1.0F, 1.0F);
        stack.consume(1, player);
        if (player instanceof ServerPlayer serverPlayer) {
            CriteriaTriggers.PLACED_BLOCK.trigger(serverPlayer, pos, stack);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }
}
