package com.dawnduskterminal.modules.trophy.content;

import com.dawnduskterminal.modules.trophy.entity.RangerFigurineEntity;
import com.dawnduskterminal.modules.trophy.registry.TrophyRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 游侠雕像：可摆放的坐姿雕像，通入红石信号时整块甩出一条高抛物线
 *
 * <p>收到红石信号（<b>任意</b>一个面都算，{@link Level#hasNeighborSignal}）就发射：
 * 落点与弧线由 {@link RangerFigurineEntity#launch} 决定，发射一律成功；
 * 落点可以落在脆弱方块上并在落地时顶掉它。发射一次之后方块已经不在，同一波信号不会重复发射；
 * 落地放回方块同样走 {@link #onPlace}，落点处有红石信号就会当场再次发射。
 */
public class RangerFigurine extends Block {
    public static final String ID = "forest_ranger_figurine";
    public static final DeferredBlock<RangerFigurine> BLOCK = TrophyRegistry.BLOCKS.register(ID, RangerFigurine::new);
    public static final DeferredItem<BlockItem> ITEM = TrophyRegistry.ITEMS.registerSimpleBlockItem(BLOCK);
    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 15, 14);

    private RangerFigurine() {
        super(Properties.of()
                .mapColor(MapColor.STONE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F)
                .sound(SoundType.STONE)
                .noCollission()
                .noOcclusion());
    }

    public static void touch() {}

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.ROTATION_16);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(BlockStateProperties.ROTATION_16, RotationSegment.convertToSegment(context.getRotation()));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(
                BlockStateProperties.ROTATION_16,
                rotation.rotate(state.getValue(BlockStateProperties.ROTATION_16), 16));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(
                BlockStateProperties.ROTATION_16, mirror.mirror(state.getValue(BlockStateProperties.ROTATION_16), 16));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** 摆到一片已经通着电的位置上要立刻发射，与 {@code Experiment052Block} 同一条路 */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide || oldState.is(this)) {
            return;
        }
        tryLaunch(level, pos, state);
    }

    @Override
    protected void neighborChanged(
            BlockState state, Level level, BlockPos pos, Block fromBlock, BlockPos fromPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, fromBlock, fromPos, movedByPiston);
        if (level.isClientSide) {
            return;
        }
        tryLaunch(level, pos, state);
    }

    /** 有信号就试着发射一次；发射成不成功由 {@link RangerFigurineEntity#launch} 决定 */
    private static void tryLaunch(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel server) || !level.hasNeighborSignal(pos)) {
            return;
        }
        RangerFigurineEntity.launch(server, pos, state);
    }

    /**
     * 把落地的那一尊放回方块：落点必须是软方块（空气、流体、花草树苗火把这类零碰撞且可替换或硬度不高的方块），
     * 换回的是出发时的方块状态（含朝向）
     *
     * <p>落点原本是脆弱方块（花草、树苗、火把、红石粉之类）时先按原版破坏流程清掉它，只放破坏效果、不掉物品；
     * 只在落地这一格清，飞行途中不碰方块。
     * 这一放会走 {@link #onPlace}，落点处有红石信号时当场再次发射。
     *
     * @return 是否放下了；落点是实心方块或者被别的东西占了时返回 {@code false}，由调用方决定掉物品
     */
    public static boolean placeLanded(ServerLevel level, BlockPos pos, BlockState state) {
        if (!RangerFigurineEntity.isSoft(level, pos)) {
            return false;
        }
        if (RangerFigurineEntity.isFragile(level, pos)) {
            level.destroyBlock(pos, false);
        }
        return level.setBlock(pos, state, 3);
    }
}
