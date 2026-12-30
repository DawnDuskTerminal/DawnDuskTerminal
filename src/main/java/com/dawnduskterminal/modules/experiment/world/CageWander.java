package com.dawnduskterminal.modules.experiment.world;

import com.dawnduskterminal.modules.creature.entity.GhastKin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** 铁笼只影响自由游荡选点。保留原始随机位移的尺度和散布，不向运动速度叠加牵引力。 */
public final class CageWander {
    static final int RANGE = 24;

    // 只记录自由游荡下达的航点。返航、跟随或攻击接管移动控制器后，不再干预该航段。
    private static final Map<Ghast, Flight> FLIGHTS = new WeakHashMap<>();

    private CageWander() {}

    private static double gap(double min, double max, double otherMin, double otherMax) {
        return Math.max(0, Math.max(otherMin - max, min - otherMax));
    }

    private static double distance(AABB a, AABB b) {
        return Math.sqrt(Mth.lengthSquared(
                gap(a.minX, a.maxX, b.minX, b.maxX),
                gap(a.minY, a.maxY, b.minY, b.maxY),
                gap(a.minZ, a.maxZ, b.minZ, b.maxZ)));
    }

    /** 多笼按距离加权抽取，是否引导只按最近的有效笼体判定一次。 */
    @Nullable
    private static Experiment010Cages.Cage chooseCage(Mob mob) {
        // 恶魂锁定玩家后仍可自由游荡。仅在游荡目标内调用此方法，蓄力期间保留原定航向。
        if (mob instanceof Ghast ghast ? ghast.isCharging() : mob.getTarget() != null) return null;
        if (!(mob.level() instanceof ServerLevel level) || !GhastKin.isGhastFamily(mob)) {
            return null;
        }
        AABB box = mob.getBoundingBox();
        double closest = RANGE;
        double total = 0;
        Experiment010Cages.Cage chosen = null;
        for (var cage : Experiment010Cages.near(level, mob.blockPosition())) {
            if (!cage.fits(box)) continue;
            if (cage.holds(box)) return null;
            double d = distance(box, cage.outside());
            if (d > RANGE) continue;
            closest = Math.min(closest, d);
            double weight = 1 / (1 + d);
            total += weight;
            if (chosen == null || mob.getRandom().nextDouble() * total < weight) chosen = cage;
        }
        if (chosen == null || mob.getRandom().nextDouble() >= Mth.lerp(closest / RANGE, 0.85, 0.10)) return null;
        return chosen;
    }

    private static double extent(Vec3 delta) {
        return Math.max(Math.abs(delta.x), Math.max(Math.abs(delta.y), Math.abs(delta.z)));
    }

    public static Vec3 bias(Mob mob, Vec3 original, boolean horizontal) {
        var cage = chooseCage(mob);
        if (cage == null) return original;
        Vec3 offset = original.subtract(mob.position());
        if (offset.lengthSqr() < 1.0E-8) return original;

        // 让原有的随机航向参与选点。散布随距离扩大，狭小的笼体也不会将远处的航线收束到笼心。
        AABB box = mob.getBoundingBox();
        AABB room = cage.outside();
        Vec3 toward = room.getCenter().subtract(box.getCenter());
        Vec3 drift = mob.getDeltaMovement();
        if (horizontal) {
            toward = new Vec3(toward.x, 0, toward.z);
            drift = new Vec3(drift.x, 0, drift.z);
        }
        if (toward.lengthSqr() < 1.0E-8) return original;
        double distance = distance(box, room);
        double random = mob.getRandom().nextDouble();
        double spread = 0.04 + (0.44 + distance * 0.035) * random * random;
        Vec3 scatter = toward.normalize()
                .add(offset.normalize().scale(spread))
                .add(drift.scale(Math.min(0.5, 0.2 / Math.max(0.01, drift.length()))));
        if (scatter.lengthSqr() < 1.0E-8) return original;
        // 仅改变朝向，保留本次游荡抽到的最大轴向偏移，终点仍可能停在笼前或越过远壁。
        return mob.position().add(scatter.scale(extent(offset) / extent(scatter)));
    }

    public static Vec3 flightGoal(Ghast ghast, Vec3 original) {
        var goal = bias(ghast, original, false);
        if (ghast.level() instanceof ServerLevel level
                && !Experiment010Cages.near(level, ghast.blockPosition()).isEmpty()) {
            FLIGHTS.put(ghast, new Flight(goal));
        } else {
            FLIGHTS.remove(ghast);
        }
        return goal;
    }

    /** 入笼后按可用空间缩短游荡航段，在接近目标时逐渐减速，避免持续向远侧笼壁施加推力。 */
    public static boolean driftInside(Ghast ghast) {
        Flight flight = FLIGHTS.get(ghast);
        if (flight == null) return false;
        var control = ghast.getMoveControl();
        if (!control.hasWanted()
                || control.getWantedX() != flight.goal.x
                || control.getWantedY() != flight.goal.y
                || control.getWantedZ() != flight.goal.z) {
            FLIGHTS.remove(ghast);
            return false;
        }
        if (!(ghast.level() instanceof ServerLevel level) || ghast.isCharging()) return false;
        AABB box = ghast.getBoundingBox();
        for (var cage : Experiment010Cages.near(level, ghast.blockPosition())) {
            if (!cage.fits(box) || !cage.holds(box)) continue;
            AABB room = cage.outside().deflate(box.getXsize() / 2, box.getYsize() / 2, box.getZsize() / 2);
            if (flight.destination == null || ghast.tickCount >= flight.until || !room.contains(flight.destination)) {
                var random = ghast.getRandom();
                flight.destination = room.getCenter()
                        .add(
                                (random.nextDouble() - 0.5) * room.getXsize() * 0.84,
                                (random.nextDouble() - 0.5) * room.getYsize() * 0.84,
                                (random.nextDouble() - 0.5) * room.getZsize() * 0.84);
                flight.until = ghast.tickCount + 22 + random.nextInt(31);
            }
            Vec3 offset = flight.destination.subtract(box.getCenter());
            Vec3 velocity = ghast.getDeltaMovement();
            Vec3 desired = offset.scale(Math.min(0.075, 0.22 / Math.max(offset.length(), 0.01)));
            ghast.setDeltaMovement(velocity.lerp(desired, 0.18));
            return true;
        }
        return false;
    }

    private static final class Flight {
        final Vec3 goal;

        @Nullable
        Vec3 destination;

        int until;

        Flight(Vec3 goal) {
            this.goal = goal;
        }
    }

    public static float jumpAngle(Mob mob, float original) {
        Vec3 heading = Vec3.directionFromRotation(0, original);
        Vec3 originalPoint = mob.position().add(heading);
        Vec3 result = bias(mob, originalPoint, true);
        if (result == originalPoint) return original;
        Vec3 changed = result.subtract(mob.position());
        return (float) Math.toDegrees(Math.atan2(-changed.x, changed.z));
    }

    /** 若直线能够进入笼内，预检只需到完整进入的那一步。实际目标点与方块碰撞均保持原样。 */
    public static int flightSteps(Mob mob, Vec3 direction, int steps) {
        if (!(mob.level() instanceof ServerLevel level) || steps <= 1) return steps;
        AABB box = mob.getBoundingBox();
        for (var cage : Experiment010Cages.near(level, mob.blockPosition())) {
            if (!cage.fits(box) || cage.holds(box)) continue;
            var allowed = cage.outside().deflate(box.getXsize() / 2, box.getYsize() / 2, box.getZsize() / 2);
            var start = box.getCenter();
            var entry = allowed.clip(start, start.add(direction.scale(steps))).orElse(null);
            if (entry != null && level.noCollision(mob, box.move(entry.subtract(start)))) {
                steps = Math.min(steps, Mth.ceil(start.distanceTo(entry)));
            }
        }
        return steps;
    }
}
