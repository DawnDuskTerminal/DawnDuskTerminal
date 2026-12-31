package com.dawnduskterminal.modules.trophy.block;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

import com.dawnduskterminal.modules.creature.livingarmor.LivingArmorEntity;
import com.dawnduskterminal.modules.trophy.block.entity.ArmorStatueBlockEntity;
import com.dawnduskterminal.modules.trophy.entity.FallingArmorStatueEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Function;

/** 雕像只占底座所在的一格。模型和可选中的轮廓向上延伸一格。 */
public final class ArmorStatueBlock extends FallingBlock implements EntityBlock {
    private static final MapCodec<ArmorStatueBlock> CODEC = simpleCodec(ArmorStatueBlock::new);
    private static final VoxelShape[] COLLISION = {collision(false), collision(true)};
    private static final VoxelShape[] OUTLINE = {
        Shapes.or(COLLISION[0], box(0, 16, 4, 16, 24, 12), box(4, 24, 3, 12, 32, 13)),
        Shapes.or(COLLISION[1], box(4, 16, 0, 12, 24, 16), box(3, 24, 4, 13, 32, 12))
    };
    private static final double HEAD_HEIGHT = 1.5;

    public ArmorStatueBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<ArmorStatueBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_FACING);
    }

    private static VoxelShape collision(boolean eastWest) {
        return Shapes.or(
                eastWest ? box(2, 0, 1, 14, 3, 15) : box(1, 0, 2, 15, 3, 14),
                eastWest ? box(5, 3, 4, 11, 13, 12) : box(4, 3, 5, 12, 13, 11),
                eastWest ? box(4, 13, 0, 12, 16, 16) : box(0, 13, 4, 16, 16, 12));
    }

    private static int axis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getAxis() == Direction.Axis.X ? 1 : 0;
    }

    @Override
    protected VoxelShape getCollisionShape(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION[axis(state)];
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (level.getBlockState(pos.above()).isAir() ? OUTLINE : COLLISION)[axis(state)];
    }

    /** 原版射线只检查途经的格子。沿可见线段检查下方雕像，补充对上半身的命中。 */
    public static HitResult pick(BlockGetter level, Vec3 eye, Vec3 end, HitResult original) {
        BlockHitResult hit = BlockGetter.traverseBlocks(
                eye,
                end,
                level,
                (world, pos) -> {
                    BlockPos base = pos.below();
                    BlockState state = world.getBlockState(base);
                    if (!(state.getBlock() instanceof ArmorStatueBlock)
                            || !world.getBlockState(pos).isAir()) {
                        return null;
                    }
                    return OUTLINE[axis(state)].clip(eye, end, base);
                },
                world -> null);
        if (hit == null) {
            // 俯视时，原版射线可能已经在底座所在格选中了延伸出去的头部。
            if (!(original instanceof BlockHitResult block)
                    || block.getType() != HitResult.Type.BLOCK
                    || block.getLocation().y <= block.getBlockPos().getY() + HEAD_HEIGHT
                    || !(level.getBlockState(block.getBlockPos()).getBlock() instanceof ArmorStatueBlock)) {
                return original;
            }
            hit = block;
        }
        // 原版交互包要求命中点各轴与方块中心相距至多一格。整个头部共用颈部高度。
        Vec3 point = hit.getLocation();
        double neck = hit.getBlockPos().getY() + HEAD_HEIGHT;
        return point.y <= neck
                ? hit
                : new BlockHitResult(
                        new Vec3(point.x, neck, point.z), hit.getDirection(), hit.getBlockPos(), hit.isInside());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HORIZONTAL_FACING, rotation.rotate(state.getValue(HORIZONTAL_FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(HORIZONTAL_FACING, mirror.mirror(state.getValue(HORIZONTAL_FACING)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArmorStatueBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        if (stack.isEmpty() || !player.isCreative()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(level.getBlockEntity(pos) instanceof ArmorStatueBlockEntity statue)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        EquipmentSlot slot = player.getEquipmentSlotForItem(stack);
        if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) {
            EquipmentSlot target = clickedSlot(statue, hit);
            if (target.getType() == EquipmentSlot.Type.HAND) {
                slot = target;
            } else if (slot != EquipmentSlot.OFFHAND) {
                slot = EquipmentSlot.MAINHAND;
            }
        }
        statue.swap(player, hand, slot);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isCreative() || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        return level.getBlockEntity(pos) instanceof ArmorStatueBlockEntity statue
                        && statue.swap(player, InteractionHand.MAIN_HAND, clickedSlot(statue, hit))
                ? InteractionResult.sidedSuccess(level.isClientSide)
                : InteractionResult.PASS;
    }

    /** 按雕像自身的左右区分主副手。其余部位的分界与人形模型的脚、腿、胸和头对齐。 */
    private static EquipmentSlot clickedSlot(ArmorStatueBlockEntity statue, BlockHitResult hit) {
        Vec3 local = hit.getLocation().subtract(Vec3.atBottomCenterOf(statue.getBlockPos()));
        if (local.y >= HEAD_HEIGHT) {
            return EquipmentSlot.HEAD;
        }
        if (local.y < 13.0 / 16.0) {
            return local.y < 7.0 / 16.0 ? EquipmentSlot.FEET : EquipmentSlot.LEGS;
        }
        Direction right = statue.getBlockState().getValue(HORIZONTAL_FACING).getClockWise();
        double side = local.x * right.getStepX() + local.z * right.getStepZ();
        if (Math.abs(side) >= 0.25) {
            return side > 0 ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
        }
        return EquipmentSlot.CHEST;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (isFree(level.getBlockState(pos.below()))
                && level.getBlockEntity(pos) instanceof ArmorStatueBlockEntity statue) {
            FallingArmorStatueEntity.fall(level, statue);
        }
    }

    @Override
    public boolean onDestroyedByPlayer(
            BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        if (!level.isClientSide
                && player != null
                && player.isCreative()
                && level.getBlockEntity(pos) instanceof ArmorStatueBlockEntity statue) {
            statue.clearBeforeRemoval();
        }
        return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (newState.is(this)) {
            return;
        }
        BlockEntity equipment = level.getBlockEntity(pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (level instanceof ServerLevel server
                && equipment instanceof ArmorStatueBlockEntity statue
                && !statue.isFalling()) {
            shatter(server, Vec3.atBottomCenterOf(pos), state, statue::getItem);
        }
    }

    /** 爆炸和直接替换方块均可能省略原版破坏事件。先发送上下两段的石屑，再尝试唤醒。 */
    public static void shatter(
            ServerLevel level, Vec3 base, BlockState state, Function<EquipmentSlot, ItemStack> equipment) {
        var fragments = new BlockParticleOption(ParticleTypes.BLOCK, state);
        level.sendParticles(fragments, base.x, base.y + 0.35, base.z, 24, 0.22, 0.18, 0.22, 0.12);
        level.sendParticles(fragments, base.x, base.y + 1.33, base.z, 32, 0.24, 0.30, 0.24, 0.15);
        LivingArmorEntity.awakenFromStatue(level, base, state.getValue(HORIZONTAL_FACING), equipment);
    }
}
