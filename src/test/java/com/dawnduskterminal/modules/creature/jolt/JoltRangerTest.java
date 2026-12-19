package com.dawnduskterminal.modules.creature.jolt;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.Bone;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.Joint;
import com.dawnduskterminal.modules.creature.entity.RagdollSolver.Rig;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** 直接使用服务端求解器，误差由分段姿态独立重建，不使用同步静止标志。 */
public final class JoltRangerTest {
    private static final RagdollSkeleton RANGER = RagdollSkeleton.FOREST_RANGER;
    private static final int COUNT = 8;
    private static final int TICKS = 300;
    private static final int REMOVE = 240;
    private final RagdollSkeleton skeleton;
    private final double[] anchors;
    private final double[] limits;
    private final double[][] bottoms = new double[TICKS][COUNT];
    private final List<List<Segment>> floorHits = new ArrayList<>();

    private JoltRangerTest(RagdollSkeleton skeleton) {
        this.skeleton = skeleton;
        anchors = new double[COUNT * TICKS * skeleton.joints().size()];
        limits = new double[anchors.length];
    }

    private int samples;
    private double penetration;
    private double drift;
    private double initialError;
    private int sleepTicks;

    public static void main(String[] args) {
        var failures = new ArrayList<AssertionError>();
        for (var skeleton : List.of(
                RANGER,
                RagdollSkeleton.LIVING_ARMOR,
                RagdollSkeleton.GHAST_ELITE,
                RagdollSkeleton.GHAST_FRUITY,
                RagdollSkeleton.VIRTUAL_IMAGE,
                RagdollSkeleton.STRING_SMALL,
                RagdollSkeleton.STRING_LARGE)) {
            for (double offset : new double[] {0, 1_000_000.173, 29_999_000.173}) {
                System.out.println("Jolt checking " + skeleton.id() + " at " + offset);
                try {
                    new JoltRangerTest(skeleton).check(offset);
                } catch (AssertionError error) {
                    System.err.println("FAILED " + skeleton.id() + " x=" + offset + ": " + error);
                    failures.add(error);
                }
            }
        }
        checkContacts();
        checkCorpseContact(0);
        checkCorpseContact(29_999_000.173);
        checkPushAgainstWall();
        JoltSkeletonTest.check();
        JoltTerrainTest.check();
        if (!failures.isEmpty()) {
            AssertionError summary = new AssertionError("骨架检查失败组数：" + failures.size());
            failures.forEach(summary::addSuppressed);
            throw summary;
        }
    }

    private static void checkContacts() {
        double x = 29_999_000.173;
        Vec3 origin = new Vec3(x, 2, -x);
        try (var world = JoltRuntime.openWorld(Path.of("cache"));
                var still = world.create(RANGER, origin, new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
            var remove = world.terrain(AABB.ofSize(origin.add(0, 1.2, 0), 1, 1, 1));
            require(!still.clearPlacement() && still.overlap(false) > 0.02, "试放未识别地形穿透");
            remove.run();
            require(still.clearPlacement(), "移除方块后仍有残留碰撞");
            try (var moving =
                    world.create(RANGER, origin.add(-1.2, 0, 0), new Quaternionf(), new Vec3(4, 0, 0), Vec3.ZERO)) {
                require(moving.clearPlacement(), "初始位置不应重叠");
                for (int i = 0; i < 24; i++) world.step();
                require(still.position(0).x > x + 0.05, "两具自由落体尸体之间未传递水平动量");
            }
            Vec3 head = still.position(1);
            var query = AABB.ofSize(head.add(-0.18, 0, 0), 0.20, 0.20, 0.20);
            var hit = world.contacts(query).stream()
                    .filter(c -> c.rig() == still && c.part() == 1)
                    .findFirst()
                    .orElseThrow();
            require(hit.normal().x > 0 && hit.point().distanceTo(head) < 0.25, "远端推压接触点或法向错误");
            double before = hit.velocity().dot(hit.normal());
            still.push(hit, before + 1);
            var after = world.contacts(query).stream()
                    .filter(c -> c.rig() == still && c.part() == 1)
                    .findFirst()
                    .orElseThrow();
            require(after.velocity().dot(hit.normal()) > before + 0.9, "推压冲量未作用于接触分段");
            System.out.println("Jolt ranger: terrain placement, corpse collision and actor impulse passed");
        }
    }

    private static void checkCorpseContact(double x) {
        var origin = new Vec3(x, 2, -x);
        var upright = new Quaternionf();
        int head = RANGER.index(Segment.HEAD);
        var shape = (RagdollSkeleton.Capsule) RANGER.bone(head).shape();
        double diameter = 2 * shape.radius();
        try (var world = JoltRuntime.openWorld(Path.of("cache"));
                var target = world.create(RANGER, origin, upright, Vec3.ZERO, Vec3.ZERO);
                var source = world.create(RANGER, origin.add(6, 0, 0), upright, Vec3.ZERO, Vec3.ZERO)) {
            require(!source.hasCorpseContact(), "分离的遗体不应标记互撞。");
            // 两个头部远离其余分段。在同一子步内移动及旋转，根段始终分离。
            var center = origin.add(0, 4, 0);
            target.place(head, center, upright);
            source.place(head, center.add(diameter, 0, 0), upright);
            require(source.hasCorpseContact() == (source.overlap(true) > 0), "相切时应沿用原穿透判据。");
            source.place(head, center.add(diameter - 0.0001, 0, 0), upright);
            require(source.overlap(true) > 0 && source.hasCorpseContact(), "未识别头部的微小穿透。");
            var extended = center.add(diameter + shape.length() / 4, 0, 0);
            source.place(head, extended, upright);
            require(!source.hasCorpseContact(), "移开后不应沿用旧接触。");
            source.place(head, extended, new Quaternionf().rotationZ((float) Math.PI / 2));
            require(source.overlap(true) > 0 && source.hasCorpseContact(), "未识别旋转后外伸的头部。");
            require(target.hasCorpseContact(), "反向查询未识别已移动的目标分段。");

            source.place(head, origin.add(6, 4, 0), upright);
            int shin = RANGER.index(Segment.LEFT_SHIN);
            var leg = (RagdollSkeleton.Capsule) RANGER.bone(shin).shape();
            var tip = center.add(shape.radius() + leg.radius() + leg.length() / 2 - 0.0001, 0, 0);
            source.place(shin, tip, upright);
            require(!source.hasCorpseContact() && source.overlap(true) == 0, "旋转前小腿应与头部分离。");
            source.place(shin, tip, new Quaternionf().rotationZ((float) Math.PI / 2));
            double depth = source.overlap(true);
            require(depth > 0 && depth < 0.0002 && source.hasCorpseContact(), "旋转后小腿浅穿未按正深度标记：" + depth);
            require(target.overlap(true) > 0 && target.hasCorpseContact(), "反向查询未识别小腿浅穿。");
        }
    }

    private static void checkPushAgainstWall() {
        Vec3 origin = new Vec3(29_999_000.173, 2, -29_999_000.173);
        try (var world = JoltRuntime.openWorld(Path.of("cache"));
                var rig = world.create(RANGER, origin, new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
            int shin = RANGER.index(Segment.LEFT_SHIN);
            Vec3 center = rig.position(shin);
            double radius = ((RagdollSkeleton.Capsule) RANGER.bone(shin).shape()).radius();
            // 小腿与墙面尚有间隙，偏心撞击在一个子步内即可跨越该间隙。
            double wall = center.x - radius - 0.005;
            world.terrain(new AABB(wall - 1, center.y - 0.2, center.z - 1, wall, center.y + 0.2, center.z + 1));
            var box = AABB.ofSize(center.add(radius, 0.12, 0), 0.06, 0.05, 0.05);
            var hit = world.contacts(box).stream()
                    .filter(c -> c.part() == shin)
                    .findFirst()
                    .orElseThrow();
            require(hit.normal().x < -0.99 && rig.overlap(false) == 0, "推压前小腿应与运动盒接触，与墙面分离。");
            rig.push(hit, 2.8);
            var after = world.contacts(box).stream()
                    .filter(c -> c.part() == shin)
                    .findFirst()
                    .orElseThrow();
            double speed = after.velocity().dot(hit.normal());
            require(speed > 0 && speed < 2.8, "墙前应保留向间隙内运动的非零冲量，实际点速度：" + speed);
            require(rig.obstacles().isEmpty(), "推压预测间隙不得成为真实支撑。");
            world.step();
            require(rig.position(shin).x < center.x && rig.overlap(false) < 0.04, "小腿未受推移动或穿墙。");
            System.out.println("Jolt wall push: speed=" + speed + " depth=" + rig.overlap(false));
        }
    }

    private void check(double offset) {
        try (var world = JoltRuntime.openWorld(Path.of("cache"))) {
            int spacing = skeleton == RagdollSkeleton.GHAST_ELITE ? 36 : skeleton.ring() ? 16 : 6;
            int height =
                    skeleton == RagdollSkeleton.GHAST_ELITE ? 10 : skeleton == RagdollSkeleton.GHAST_FRUITY ? 4 : 1;
            var floor =
                    new AABB(offset - spacing, -1, -offset - spacing, offset + COUNT * spacing, 0, -offset + spacing);
            var remove = world.terrain(floor);
            List<Rig> rigs = new ArrayList<>();
            for (int i = 0; i < COUNT; i++) {
                Vec3 origin = new Vec3(offset + i * spacing, height, -offset);
                Quaternionf facing = new Quaternionf().rotationY(i * 0.71f);
                Vector3f tilt = new Vector3f(skeleton.fallSpin(), 0, 0).rotate(facing);
                var rig = world.create(
                        skeleton, origin, facing, new Vec3(i * 0.08, 0, 0), new Vec3(tilt.x, tilt.y, tilt.z));
                rigs.add(rig);
                for (int k = 0; k < skeleton.size(); k++) {
                    Bone bone = skeleton.bone(k);
                    Vector3f p = new Vector3f(bone.x(), bone.y(), bone.z()).rotate(facing);
                    initialError = Math.max(
                            initialError, rig.position(k).subtract(origin).distanceTo(new Vec3(p.x, p.y, p.z)));
                }
                require(rig.clearPlacement(), "无障碍位置遭到拒绝");
            }
            var obstructed =
                    world.create(skeleton, new Vec3(offset, height, -offset), new Quaternionf(), Vec3.ZERO, Vec3.ZERO);
            require(!obstructed.clearPlacement() && obstructed.overlap(true) > 0.02, "尸体间的试放碰撞未生效");
            obstructed.close();
            int[] grounded = new int[COUNT];
            Arrays.fill(grounded, -1);
            Vec3[][] rest = new Vec3[COUNT][];
            for (int tick = 0; tick < TICKS; tick++) {
                if (tick == REMOVE) remove.run();
                for (int substep = 0; substep < 3; substep++) {
                    world.step();
                    if (tick >= REMOVE) continue;
                    // 恶果在远端第 207 个子步曾因预测接触法向反转而穿过地面，随后又弹回原处。
                    for (Rig rig : rigs) {
                        if (rig.position(skeleton.root()).y < 0) {
                            throw new AssertionError("躯干穿过地面，子步：" + (3 * tick + substep + 1));
                        }
                    }
                }
                // 地面盒查询仅返回实际重叠的分段，与下方 3 毫米的首次接地判据分开记录。
                for (int i = 0; i < COUNT; i++) floorHits.add(new ArrayList<>());
                if (tick < REMOVE) {
                    for (var hit : world.contacts(floor)) {
                        floorHits.get(tick * COUNT + rigs.indexOf(hit.rig())).add(skeleton.segment(hit.part()));
                    }
                }
                for (int i = 0; i < COUNT; i++) {
                    Rig rig = rigs.get(i);
                    measure(rig);
                    double bottom = rig.bounds().minY;
                    bottoms[tick][i] = bottom;
                    if (tick >= REMOVE) {
                        if (tick == REMOVE + 5) {
                            require(
                                    !rig.sleeping() && bottom < (skeleton.floating() ? -0.02 : -0.25),
                                    "撤地后未下落：" + bottom);
                        }
                        // 缓降体在六刻内仅下落约 0.037 格，另在第十八刻核对原有的四分之一格位移。
                        if (skeleton.floating() && tick == REMOVE + 17)
                            require(bottom < -0.25 && !rig.sleeping(), "撤地后缓降位移不足：" + bottom);
                        continue;
                    }
                    if (grounded[i] < 0 && bottom <= 0.003) grounded[i] = tick;
                    if (rest[i] == null && rig.sleeping()) {
                        require(grounded[i] >= 0 && Math.abs(bottom) < 0.02, "休眠时未接地");
                        sleepTicks = Math.max(sleepTicks, tick - grounded[i]);
                        rest[i] = new Vec3[skeleton.size()];
                        for (int k = 0; k < skeleton.size(); k++) rest[i][k] = rig.position(k);
                    }
                    if (rest[i] != null) {
                        require(rig.sleeping(), "支撑未变时意外唤醒");
                        penetration = Math.max(penetration, Math.max(-bottom, rig.overlap(false)));
                        for (int k = 0; k < skeleton.size(); k++)
                            drift = Math.max(drift, rest[i][k].distanceTo(rig.position(k)));
                    }
                    if (tick == REMOVE - 1) require(rest[i] != null, "撤地前未休眠：" + i);
                }
            }
            rigs.forEach(Rig::close);
            require(samples == anchors.length, "样本不完整");
            reportLimitPeak(offset, grounded);
            Arrays.sort(anchors);
            Arrays.sort(limits);
            int p99 = (int) Math.ceil(samples * 0.99) - 1;
            System.out.printf(
                    Locale.ROOT,
                    "Jolt %s x=%.3f n=%d ticks=%d samples=%d initial=%.12fm anchorP99=%.4fmm limitP99=%.4fdeg peak=%.4fmm/%.4fdeg sleep=%d penetration=%.4fmm drift=%.4fmm fell=%d%n",
                    skeleton.id(),
                    offset,
                    COUNT,
                    TICKS,
                    samples,
                    initialError,
                    anchors[p99],
                    limits[p99],
                    anchors[samples - 1],
                    limits[samples - 1],
                    sleepTicks,
                    penetration * 1000,
                    drift * 1000,
                    COUNT);
            require(initialError < 1e-8, "远端首帧坐标已量化");
            require(anchors[p99] <= 20 && limits[p99] <= 5, "关节误差超限");
            require(sleepTicks <= 200 && penetration < 0.02 && drift < 0.04, "休眠指标超限");
        }
    }

    private void reportLimitPeak(double offset, int[] grounded) {
        int peak = 0;
        for (int i = 1; i < samples; i++) {
            if (limits[i] > limits[peak]) peak = i;
        }
        int joints = skeleton.joints().size();
        int rig = peak / joints % COUNT;
        int peakTick = peak / joints / COUNT;
        Joint joint = skeleton.joints().get(peak % joints);
        System.out.printf(
                Locale.ROOT,
                "JOLT_LIMIT_PEAK skeleton=%s x=%.3f rig=%d joint=%s->%s contact=%d tick=%d excess=%.4fdeg%n",
                skeleton.id(),
                offset,
                rig,
                joint.parent(),
                joint.child(),
                grounded[rig],
                peakTick,
                limits[peak]);
        // 飘带末端先着地，峰值所在的关节可能在数刻后才与地面重叠。
        int first = Math.max(0, Math.min(grounded[rig], peakTick) - 1);
        int last = Math.min(TICKS - 1, Math.max(grounded[rig], peakTick) + 1);
        for (int tick = first; tick <= last; tick++) {
            int frame = tick * COUNT + rig;
            System.out.printf(
                    Locale.ROOT,
                    "JOLT_LIMIT_FRAME tick=%d excess=%.4fdeg bottom=%.4fmm floorOverlap=%s%n",
                    tick,
                    limits[frame * joints + peak % joints],
                    bottoms[tick][rig] * 1000,
                    floorHits.get(frame));
        }
    }

    private void measure(Rig rig) {
        for (Joint joint : skeleton.joints()) {
            int a = skeleton.index(joint.parent()), b = skeleton.index(joint.child());
            anchors[samples] = 1000 * anchor(rig, joint, a).distanceTo(anchor(rig, joint, b));
            Quaternionf relative = rig.rotation(a).invert().mul(rig.rotation(b));
            if (joint.kind() == RagdollSkeleton.JointKind.RING) {
                var parent = skeleton.bone(a);
                var child = skeleton.bone(b);
                float angle = (float) Math.atan2(child.y() - parent.y(), child.x() - parent.x());
                var axis = new Quaternionf().rotationZ(angle).rotateX((float) Math.PI / 2);
                var local = new Quaternionf(axis).invert().mul(relative).mul(axis);
                if (local.w < 0) local.mul(-1);
                var twist = new Quaternionf(local.x, 0, 0, local.w).normalize();
                var swing = local.div(twist, new Quaternionf());
                double twistError = Math.abs(2 * Math.atan2(twist.x, twist.w)) - joint.limit1();
                double swingError =
                        2 * Math.atan2(Math.max(Math.abs(swing.y), Math.abs(swing.z)), swing.w) - joint.limit2();
                limits[samples++] = Math.toDegrees(Math.max(0, Math.max(twistError, swingError)));
                continue;
            }
            Quaternionf basis = switch (joint.axes()) {
                case X_THEN_Y -> new Quaternionf();
                case X_THEN_Z -> new Quaternionf().rotationX((float) Math.PI / 2);
                case Z_THEN_Y -> new Quaternionf().rotationY((float) -Math.PI / 2);
                default -> throw new AssertionError(joint.axes());
            };
            Vector3f angles =
                    new Quaternionf(basis).invert().mul(relative).mul(basis).getEulerAnglesXYZ(new Vector3f());
            double error;
            if (joint.kind() == RagdollSkeleton.JointKind.HINGE) {
                error = Math.max(Math.abs(angles.y), Math.max(joint.limit1() + angles.x, -angles.x - joint.limit2()));
            } else {
                error = Math.max(Math.abs(angles.x) - joint.limit1(), Math.abs(angles.y) - joint.limit2());
            }
            limits[samples++] = Math.toDegrees(Math.max(error, Math.abs(angles.z)));
        }
    }

    private Vec3 anchor(Rig rig, Joint joint, int i) {
        Bone bone = skeleton.bone(i);
        Vector3f delta =
                new Vector3f(joint.x() - bone.x(), joint.y() - bone.y(), joint.z() - bone.z()).rotate(rig.rotation(i));
        return rig.position(i).add(delta.x, delta.y, delta.z);
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
