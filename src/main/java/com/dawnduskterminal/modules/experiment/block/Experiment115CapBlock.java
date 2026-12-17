package com.dawnduskterminal.modules.experiment.block;

import com.dawnduskterminal.modules.creature.entity.FriendlyFaction;
import com.dawnduskterminal.modules.experiment.content.Experiment115Pillar;
import com.dawnduskterminal.modules.experiment.entity.Experiment115Shot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import twilightforest.block.Experiment115Block;

import java.util.ArrayList;
import java.util.Comparator;

public final class Experiment115CapBlock extends Experiment115Block {
    public Experiment115CapBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(BITES_TAKEN, 0));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!level.isClientSide) level.scheduleTick(pos, this, 10);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Vec3 start = Vec3.atCenterOf(pos);
        var targets = level.getEntitiesOfClass(
                LivingEntity.class,
                new AABB(pos).inflate(8),
                e -> e.isAlive()
                        && (e instanceof Player || FriendlyFaction.isMember(e))
                        && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(e)
                        && e.isAttackable()
                        && e.getBoundingBox().getCenter().distanceToSqr(start) <= 64);
        targets.sort(Comparator.comparingDouble(e -> e.distanceToSqr(start)));
        for (var target : targets) {
            var shot = new Experiment115Shot(Experiment115Pillar.SHOT.get(), level);
            shot.setPos(start);
            Vec3 velocity =
                    aim(level, pos, shot, target.getBoundingBox().getCenter().subtract(start));
            if (velocity == null) continue;
            shot.setDeltaMovement(velocity);
            shot.setRegenerating(state.getValue(REGENERATE));
            if (!level.addFreshEntity(shot)) break;
            level.removeBlock(pos, false);
            level.playSound(null, pos, SoundEvents.WOOL_BREAK, SoundSource.HOSTILE, 1, 1);
            return;
        }
        level.scheduleTick(pos, this, 10);
    }

    /**
     * 目标仰角。
     *
     * <p>旧实现把初速钉在每刻 0.518 格，再取最短的可行飞行刻数，仰角因此随距离塌下去：
     * 三格只有八度，六格二十一度，看上去就是一条直射；八格处速度预算刚好用尽，
     * 目标中心只要高于柱顶中心就再也解不出来，柱顶始终不发射。
     * 现在反过来钉住仰角、由距离决定初速，各距离的弹道都是同一条四十二度的抛物线。
     */
    private static final double ELEVATION_DEGREES = 42;

    /** 初速上限：八格、目标中心高出柱顶一格时约需每刻 0.55 格，留出余量。 */
    private static final double MAX_SPEED = 0.6;

    /** 逐刻试算的上限：四十二度抛射八格以内的目标至多约需二十六刻。 */
    private static final int MAX_FLIGHT_TICKS = 30;

    /** 一档试算：飞行刻数、初速，以及相对目标仰角的偏差。 */
    private record Launch(int ticks, Vec3 velocity, double error) {}

    // 按投掷实体每刻先移动、再减速和下落的顺序逐档试算，
    // 取仰角最接近四十二度、且整条弹道无遮挡的一档。
    private static Vec3 aim(ServerLevel level, BlockPos pos, Experiment115Shot shot, Vec3 delta) {
        double horizontal = delta.horizontalDistance();
        if (horizontal < 1.0E-6) return null;
        var launches = new ArrayList<Launch>();
        double travel = 0, drop = 0;
        for (int t = 1; t <= MAX_FLIGHT_TICKS; t++) {
            drop += Experiment115Shot.GRAVITY * travel;
            travel = 1 + 0.99 * travel;
            Vec3 velocity = delta.add(0, drop, 0).scale(1 / travel);
            if (velocity.length() > MAX_SPEED) continue;
            double error = Math.abs(elevation(delta.y + drop, horizontal) - ELEVATION_DEGREES);
            launches.add(new Launch(t, velocity, error));
        }
        launches.sort(Comparator.comparingDouble(Launch::error));
        for (var launch : launches) {
            if (clear(level, pos, shot, launch.ticks(), launch.velocity())) return launch.velocity();
        }
        return null;
    }

    // 初速的仰角：上升量与水平距离之比，与每刻的衰减无关。
    private static double elevation(double rise, double horizontal) {
        return Math.toDegrees(Math.atan2(rise, horizontal));
    }

    // 逐段检查遮挡，起点所在的那一格不算。
    private static boolean clear(ServerLevel level, BlockPos pos, Experiment115Shot shot, int ticks, Vec3 velocity) {
        Vec3 point = shot.position(), step = velocity;
        for (int i = 0; i < ticks; i++) {
            Vec3 next = point.add(step);
            if (!BlockPos.containing(next).equals(pos)) {
                Vec3 from = point;
                if (BlockPos.containing(point).equals(pos)) {
                    var exit = new AABB(pos).clip(next, point);
                    if (exit.isPresent()) from = exit.get().add(step.normalize().scale(0.0001));
                }
                if (level.clip(new ClipContext(from, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shot))
                                .getType()
                        != HitResult.Type.MISS) {
                    return false;
                }
            }
            point = next;
            step = step.scale(0.99).add(0, -Experiment115Shot.GRAVITY, 0);
        }
        return true;
    }
}
