import com.dawnduskterminal.modules.creature.entity.FrostfleeeSolver;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.entity.RagdollSolver;
import com.dawnduskterminal.modules.creature.entity.RagdollSolver.Obstacle;
import com.dawnduskterminal.modules.creature.entity.RagdollSolver.Rig;
import com.dawnduskterminal.modules.creature.entity.RapierSolver;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/** 直接检查正式服务端求解器，不模拟 Minecraft 的实体或区块生命周期。 */
public final class RagdollPhysicsProbe {
    private static final int HZ = 60;
    private static final RagdollSkeleton RANGER = RagdollSkeleton.FOREST_RANGER;
    private static final AABB FLOOR = new AABB(-6, -1, -5, 6, 0, 5);
    private static final AABB STEP = new AABB(-0.5, 0, -5, 3.5, 0.5, 5);
    private static final int BENCHMARK_DOLLS = 8;
    private static final int BENCHMARK_STEPS = 120;
    private final RagdollBackend backend;

    private RagdollPhysicsProbe(RagdollBackend backend) {
        this.backend = backend;
    }

    public static void main(String[] args) {
        if (args.length != 1) throw new IllegalArgumentException("每次探测须指定一个引擎。");
        var backend = Arrays.stream(RagdollBackend.values())
                .filter(candidate -> candidate.id().equals(args[0]))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("未知的探测引擎：" + args[0]));
        var failures = new ArrayList<AssertionError>();
        var probe = new RagdollPhysicsProbe(backend);
        probe.check(failures, "站立与撤地", probe::checkStanding);
        probe.check(failures, "阶梯", probe::checkStair);
        probe.check(failures, "三层支撑", probe::checkPile);
        probe.check(failures, "跨尸位移对照", probe::checkImpact);
        probe.check(failures, "耗时与跨尸接触", probe::benchmark);
        if (!failures.isEmpty()) {
            var error = new AssertionError("未通过的场景数：" + failures.size());
            failures.forEach(error::addSuppressed);
            throw error;
        }
    }

    private void check(List<AssertionError> failures, String name, Runnable scenario) {
        try {
            scenario.run();
        } catch (AssertionError | RuntimeException | LinkageError failure) {
            failures.add(new AssertionError(backend.id() + "：" + name, failure));
        }
    }

    private RagdollSolver open() {
        var solver = backend.openServer(Path.of("."));
        boolean matches = switch (backend) {
            case JOLT ->
                solver.getClass().getName().equals("com.dawnduskterminal.modules.creature.jolt.isolated.JoltWorld");
            case RAPIER -> solver.getClass() == RapierSolver.class;
            case FROSTFLEEE -> solver.getClass() == FrostfleeeSolver.class;
        };
        if (!matches) {
            solver.close();
            throw new AssertionError("求解器与指定引擎不符：" + solver.getClass());
        }
        return solver;
    }

    private void checkStanding() {
        try (var solver = open()) {
            var remove = solver.terrain(FLOOR);
            var origin = new Vec3(0, 2, 0);
            try (var rig =
                    solver.create(RANGER, origin, new Quaternionf(), Vec3.ZERO, new Vec3(RANGER.fallSpin(), 0, 0))) {
                require(rig.clearPlacement(), "站立初姿重叠。");
                for (int i = 0; i < RANGER.size(); i++) {
                    var bone = RANGER.bone(i);
                    require(rig.position(i).distanceTo(origin.add(bone.x(), bone.y(), bone.z())) < 1e-8, "初姿偏移：" + i);
                }
                int contact = -1, sleep = -1;
                for (int tick = 0; tick < 240; tick++) {
                    advance(solver, 3);
                    double bottom = rig.bounds().minY;
                    if (contact < 0 && bottom <= 0.003) contact = tick;
                    if (sleep < 0 && rig.sleeping()) sleep = tick;
                    if (sleep >= 0) {
                        require(rig.sleeping() && contact >= 0 && Math.abs(bottom) < 0.02, "休眠时未接地或意外唤醒。");
                        require(rig.overlap(false) < 0.02, "休眠时地形穿透超限。");
                    }
                }
                require(sleep >= 0 && sleep - contact <= 200, "未在接地后 200 刻内休眠。");
                remove.run();
                advance(solver, 18);
                require(!rig.sleeping() && rig.bounds().minY < -0.25, "撤地后六刻内未唤醒并下落。");
            }
            require(solver.contacts(FLOOR.inflate(5)).isEmpty(), "释放后仍有遗体参与碰撞。");
            System.out.println(backend.id() + "：站立初姿、接地休眠、撤地唤醒与释放通过。求解器："
                    + solver.getClass().getName());
        }
    }

    private static void terrain(RagdollSolver solver) {
        solver.terrain(FLOOR);
        solver.terrain(STEP);
    }

    // 正式骨架的原点在脚底。将站姿转为平卧，以躯干中心指定投放位置。
    private static Rig drop(RagdollSolver solver, double x, double y, double z, double vx) {
        var origin = new Vec3(x, y, z - RANGER.bone(RANGER.root()).y());
        var facing = new Quaternionf().rotationX((float) (Math.PI / 2));
        var rig = solver.create(RANGER, origin, facing, new Vec3(vx, 0, 0), Vec3.ZERO);
        require(rig.clearPlacement() && rig.overlap(true) == 0 && rig.overlap(false) == 0, "投放初姿重叠：" + origin);
        return rig;
    }

    private void checkStair() {
        try (var solver = open()) {
            terrain(solver);
            // 保留高台内的起点。平卧时头部半径为 0.14 格，预留 0.03 格间隙，避免重力差异导致越过高台。
            var rig = drop(solver, 0.23, 0.67, 0, -7);
            boolean step = false, floor = false;
            for (int i = 0; i < 5 * HZ; i++) {
                solver.step();
                var hits = rig.obstacles();
                if (hits.stream().anyMatch(hit -> FLOOR.equals(hit.terrain()) && hit.depth() > 0)) {
                    require(step, "遗体未先接触高台顶面。");
                    floor = true;
                }
                for (var hit : hits) {
                    if (STEP.equals(hit.terrain()) && hit.depth() > 0 && hit.normal().y < -0.55) step = true;
                }
            }
            var torso = rig.position(RANGER.root());
            require(floor && torso.x < STEP.minX && torso.y < STEP.maxY, "未从高台滚落至下层：" + torso + "，高台接触：" + step);
            System.out.println(backend.id() + "：布娃娃先后接触高台与下层地面。");
        }
    }

    private void checkImpact() {
        double baseline = impactDisplacement(1);
        double pair = impactDisplacement(2);
        double triple = impactDisplacement(3);
        System.out.printf(
                Locale.ROOT, "%s：底层躯干水平位移（格）：单具 %.5f，双具 %.5f，三具 %.5f%n", backend.id(), baseline, pair, triple);
        require(pair - baseline > 0.02 && triple - baseline > 0.02, "跨尸体碰撞造成的底层躯干水平位移增量未超过 0.02 格。");
    }

    // 正式接口不关闭跨尸体碰撞。对照场景只省去上层，底层初姿、采样起点与总步数相同。
    private double impactDisplacement(int count) {
        try (var solver = open()) {
            terrain(solver);
            var bottom = drop(solver, 0.8, 0.96, 0, 0);
            advance(solver, 3 * HZ);
            Vec3 start = bottom.position(RANGER.root());
            // 从侧面入射，避免把垂直堆叠中的微小滑移当作冲量传递。
            if (count >= 2) drop(solver, -0.05, 0.77, 0, 6);
            boolean hit = advanceCheckingContact(solver, bottom, HZ);
            require(hit == (count >= 2), "首秒底层跨尸体接触与投放数量不符：" + count);
            if (count == 3) {
                var top = drop(solver, 0.92, 1.43, 0, 0);
                require(advanceCheckingContact(solver, top, 8 * HZ), "第三具遗体未参与接触。");
            } else {
                advance(solver, 8 * HZ);
            }
            var delta = bottom.position(RANGER.root()).subtract(start);
            return Math.hypot(delta.x, delta.z);
        }
    }

    private static boolean advanceCheckingContact(RagdollSolver solver, Rig rig, int steps) {
        boolean hit = false;
        for (int i = 0; i < steps; i++) {
            solver.step();
            if (!hit) hit = rig.hasCorpseContact();
        }
        return hit;
    }

    private void checkPile() {
        try (var solver = open()) {
            terrain(solver);
            var bottom = drop(solver, 0.8, 0.96, 0, 0);
            advance(solver, 3 * HZ);
            var middle = drop(solver, 0.86, 1.32, 0, -0.16);
            advance(solver, HZ);
            var top = drop(solver, 0.92, 1.43, 0, 0);
            advance(solver, 7 * HZ);
            checkSupport(solver, List.of(bottom, middle, top));
        }
    }

    private void checkSupport(RagdollSolver solver, List<Rig> rigs) {
        var settled = new Vec3[rigs.size()][RANGER.size()];
        for (int i = 0; i < rigs.size(); i++) {
            for (int j = 0; j < RANGER.size(); j++) settled[i][j] = rigs.get(i).position(j);
        }
        int supportedFrames = 0;
        double maxDrift = 0, maxDepth = 0;
        for (int frame = 0; frame < HZ; frame++) {
            solver.step();
            boolean supported = true;
            for (int i = 0; i < rigs.size(); i++) {
                Rig rig = rigs.get(i);
                boolean layer = false;
                for (Obstacle hit : rig.obstacles()) {
                    maxDepth = Math.max(maxDepth, hit.depth());
                    // 法向由本具遗体指向障碍物。只有向下的接触才表示下一层提供支撑。
                    if (hit.depth() > 0 && hit.normal().y < -0.55) {
                        layer |= i == 0 ? STEP.equals(hit.terrain()) : hit.other() == rigs.get(i - 1);
                    }
                }
                supported &= layer;
                for (int j = 0; j < RANGER.size(); j++) {
                    maxDrift = Math.max(maxDrift, settled[i][j].distanceTo(rig.position(j)));
                }
                if (frame == HZ - 1) require(rig.canRestore(), "最终检查帧自身穿透超限：" + i);
            }
            if (supported) supportedFrames++;
        }
        System.out.printf(
                Locale.ROOT,
                "%s：最终一秒支撑 %d/%d 帧，最大漂移 %.5f 格，最大外部穿透 %.5f 格%n",
                backend.id(),
                supportedFrames,
                HZ,
                maxDrift,
                maxDepth);
        require(supportedFrames >= 55 && maxDrift < 0.04 && maxDepth < 0.02, "阶梯上的三层支撑未稳定。");
    }

    private static void advance(RagdollSolver solver, int steps) {
        for (int i = 0; i < steps; i++) solver.step();
    }

    private void benchmark() {
        for (int i = 0; i < 4; i++) benchmarkScene(null, 0);
        long[] times = new long[6 * BENCHMARK_STEPS];
        int pairFrames = 0;
        for (int i = 0; i < 6; i++) pairFrames += benchmarkScene(times, i * BENCHMARK_STEPS);
        require(pairFrames > 0, "计时场景未观测到跨尸体接触。");
        Arrays.sort(times);
        System.out.printf(
                Locale.ROOT,
                "%s：%d 具尸体（%d 个刚体），%d 步：P50 %.3f ms，P95 %.3f ms，最大 %.3f ms；跨尸体接触 %d 对帧%n",
                backend.id(),
                BENCHMARK_DOLLS,
                BENCHMARK_DOLLS * RANGER.size(),
                times.length,
                times[times.length / 2] / 1e6,
                times[times.length * 95 / 100] / 1e6,
                times[times.length - 1] / 1e6,
                pairFrames);
    }

    private int benchmarkScene(long[] times, int offset) {
        try (var solver = open()) {
            terrain(solver);
            var rigs = new ArrayList<Rig>();
            for (int i = 0; i < BENCHMARK_DOLLS; i++) {
                rigs.add(drop(solver, 0.65 + (i % 2) * 0.12, 0.91 + (i % 4) * 0.48, i < 4 ? -1.1 : 1.1, -0.15));
            }
            int pairFrames = 0;
            for (int i = 0; i < BENCHMARK_STEPS; i++) {
                long start = System.nanoTime();
                solver.step();
                if (times != null) times[offset + i] = System.nanoTime() - start;
                pairFrames += contactPairs(rigs);
            }
            return pairFrames;
        }
    }

    // 在计时区间外查询正穿透。每步内同一无向遗体对只计一次，不代表求解器内部的约束数。
    private static int contactPairs(List<Rig> rigs) {
        record Pair(int first, int second) {}
        var pairs = new HashSet<Pair>();
        for (int i = 0; i < rigs.size(); i++) {
            for (var hit : rigs.get(i).obstacles()) {
                if (hit.other() == null || !(hit.depth() > 0)) continue;
                int j = rigs.indexOf(hit.other());
                require(j >= 0 && j != i, "接触对象不属于其他遗体。");
                pairs.add(new Pair(Math.min(i, j), Math.max(i, j)));
            }
        }
        return pairs.size();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
