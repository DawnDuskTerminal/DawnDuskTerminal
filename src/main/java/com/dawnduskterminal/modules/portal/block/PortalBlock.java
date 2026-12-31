package com.dawnduskterminal.modules.portal.block;

import com.dawnduskterminal.advancement.ChronoAdvancements;
import com.dawnduskterminal.modules.material.entity.CanopyBoatEntity;
import com.dawnduskterminal.modules.portal.logic.PortalBuilder;
import com.dawnduskterminal.modules.portal.logic.PortalFluidLight;
import com.dawnduskterminal.modules.portal.logic.PortalRoute;
import com.dawnduskterminal.modules.portal.logic.PortalShape;
import com.dawnduskterminal.modules.portal.logic.PortalTeleporter;
import com.dawnduskterminal.modules.portal.logic.PortalTrigger;
import com.dawnduskterminal.registry.DamageTypeRegistry;
import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.registry.EffectRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Optional;

public class PortalBlock extends LiquidBlock {
    /**
     * 传送后给实体留的同一刻防重入标记。玩家的跨维度传送在同一 tick 里不会被移除，包围盒覆盖的
     * 其余传送门方块还会继续走 {@code entityInside}；到达维度如果恰好也有门，会立刻被送回原维度
     */
    private static final int REENTRY_GUARD_TICKS = 1;

    /**
     * 能站在不稳定液体上的生物踩的液面
     *
     * <p>原版 {@link LiquidBlock#STABLE_SHAPE} 只有半格高，炽足兽站在岩浆上时脚陷进去半格；
     * 「虚像」是人形，半格会把小腿埋进液面。这里给它一个贴近流体渲染高度（8/9 格）的面，
     * 凡是通过 {@link CollisionContext#canStandOnFluid} 声明能站在这种液体上的实体都适用
     */
    private static final VoxelShape WALKABLE_SURFACE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 16.0D * 8.0D / 9.0D, 16.0D);

    public PortalBlock(FlowingFluid fluid, Properties properties) {
        super(fluid, properties);
    }

    @Override
    public boolean hasDynamicLightEmission(BlockState state) {
        return true;
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return PortalFluidLight.emission(state.getFluidState(), level, pos);
    }

    @Override
    protected VoxelShape getCollisionShape(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(LEVEL) == 0
                        && context.canStandOnFluid(level.getFluidState(pos.above()), state.getFluidState())
                        && context.isAbove(WALKABLE_SURFACE, pos, true)
                ? WALKABLE_SURFACE
                : Shapes.empty();
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!PortalShape.isCompletePortalPart(level, pos)) return;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos edge = pos.relative(direction);
            if (PortalShape.isPlantable(level.getBlockState(edge))) {
                if (TwilightPoolPortalBlock.isFramed(level, pos, this)) {
                    TwilightPoolPortalBlock.animatePool(level, pos, random);
                }
                return;
            }
        }
    }

    @Override
    protected void randomTick(
            BlockState state,
            net.minecraft.server.level.ServerLevel level,
            BlockPos pos,
            net.minecraft.util.RandomSource random) {
        if (com.dawnduskterminal.modules.portal.logic.PortalShape.countNeighbors(level, pos) == 0) {
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        }
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);
        touch(state, level, pos, entity);
    }

    static void touch(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide) {
            return;
        }
        // 只认本方块刚写下的标记，不去管原版下界门留下的 300 tick 冷却
        if (entity.getPortalCooldown() == REENTRY_GUARD_TICKS) {
            return;
        }
        if (entity instanceof LivingEntity living) {
            // 坐在苍穹船上的乘客不算「碰着不稳定液体」：这条船就是造来在上面行船的，
            // 船浮在液面上、乘客的箱子却仍然压进这一格（脚底在液面之上，仍与方块格子相交），
            // 不挡这一下就会每 2 秒挨一次 stability 伤害，站在真门前还会被传送走
            if (living.getVehicle() instanceof CanopyBoatEntity) {
                return;
            }
            boolean teleports = living instanceof Player
                    ? !living.hasEffect(EffectRegistry.STABILITY)
                    : living.hasEffect(EffectRegistry.STABILITY);
            if (teleports) {
                // 完整门与游泳豁免原来只在 PortalTrigger 里，但没有调用方；不接上的话
                // 单格不稳定液体和游泳状态也会直接过门
                if (!PortalTrigger.shouldTeleport(living, pos)) {
                    return;
                }
                PortalTeleporter.teleportEntity(living, PortalRoute.from(state), pos);
                living.setPortalCooldown(REENTRY_GUARD_TICKS);
            } else if (living.tickCount % 40 == 0
                    && living.hurt(living.damageSources().source(DamageTypeRegistry.STABILITY), 2.0F)) {
                level.playSound(
                        null,
                        living.getX(),
                        living.getY(),
                        living.getZ(),
                        com.dawnduskterminal.registry.SoundRegistry.PORTAL_HURT.get(),
                        living.getSoundSource(),
                        1.0F,
                        0.8F + living.getRandom().nextFloat() * 0.4F);
            }
            return;
        }
        if (entity instanceof ItemEntity item) {
            tryIgnite(level, pos, item);
        }
    }

    public static void tryIgnite(Level level, BlockPos pos, ItemEntity item) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        ItemStack stack = item.getItem();
        PortalRoute route = PortalRoute.poolRoute(level.dimension(), stack);
        if (route == null) {
            return;
        }
        Entity owner = item.getOwner();
        Player player = owner instanceof Player p ? p : null;
        Optional<PortalShape> shape = PortalBuilder.build(serverLevel, pos, route);
        if (shape.isEmpty()) {
            return;
        }
        stack.shrink(1);
        if (stack.isEmpty()) {
            item.discard();
        } else {
            item.setItem(stack);
        }
        if (player instanceof ServerPlayer serverPlayer
                && serverLevel.dimension().equals(DimensionRegistry.CHRONO)) {
            ChronoAdvancements.award(serverPlayer, "routes", route == PortalRoute.TWILIGHT ? "twilight" : "overworld");
        }
        causeLightning(serverLevel, Vec3.atBottomCenterOf(pos));
        if (shape.get().hasOnlyLiliesOfTheValley()
                && player != null
                && player.level() instanceof ServerLevel playerLevel) {
            causeLightning(playerLevel, player.position());
        }
        emitParticles(serverLevel, pos);
        serverLevel.playSound(
                null,
                pos,
                com.dawnduskterminal.registry.SoundRegistry.PORTAL_OPEN.get(),
                net.minecraft.sounds.SoundSource.BLOCKS,
                1.0F,
                1.0F);
    }

    private static void causeLightning(ServerLevel level, Vec3 pos) {
        LightningBolt bolt = new LightningBolt(EntityType.LIGHTNING_BOLT, level);
        bolt.setPos(pos.x, pos.y, pos.z);
        level.addFreshEntity(bolt);
    }

    private static void emitParticles(ServerLevel level, BlockPos pos) {
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 1.0D;
        double z = pos.getZ() + 0.5D;
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y, z, 160, 1.6D, 1.2D, 1.6D, 0.15D);
        level.sendParticles(ParticleTypes.END_ROD, x, y, z, 48, 1.2D, 1.0D, 1.2D, 0.08D);
        level.sendParticles(ParticleTypes.FLASH, x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 64, 1.0D, 0.8D, 1.0D, 0.25D);
    }
}
