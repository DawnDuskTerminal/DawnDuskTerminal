import static org.ode4j.ode.DJoint.PARAM_N.dParamHiStop1;
import static org.ode4j.ode.DJoint.PARAM_N.dParamHiStop2;
import static org.ode4j.ode.DJoint.PARAM_N.dParamLoStop1;
import static org.ode4j.ode.DJoint.PARAM_N.dParamLoStop2;
import static org.ode4j.ode.OdeConstants.dContactApprox1;

import org.ode4j.math.DVector3;
import org.ode4j.ode.DBody;
import org.ode4j.ode.DBox;
import org.ode4j.ode.DContact;
import org.ode4j.ode.DContactBuffer;
import org.ode4j.ode.DContactJoint;
import org.ode4j.ode.DGeom;
import org.ode4j.ode.DHingeJoint;
import org.ode4j.ode.DJointGroup;
import org.ode4j.ode.DMass;
import org.ode4j.ode.DSpace;
import org.ode4j.ode.DUniversalJoint;
import org.ode4j.ode.DWorld;
import org.ode4j.ode.OdeHelper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** 独立验证刚体接触与关节约束，不模拟 Minecraft 的实体或区块生命周期。 */
public final class RagdollPhysicsProbe {
    private static final int HZ = 60;
    private static final int MAX_CONTACTS = 8;
    private static final int FLOOR = -1;
    private static final int STEP = -2;
    private static final double STEP_TOP = 0.5;
    private static final double STEP_EDGE = -0.5;
    private static final int BENCHMARK_DOLLS = 8;
    private static final int BENCHMARK_STEPS = 120;

    private RagdollPhysicsProbe() {}

    public static void main(String[] args) {
        OdeHelper.initODE2(0);
        try {
            checkStair();
            double push = checkPile(false);
            double baseline = checkPile(true);
            require(push - baseline > 0.02, "尸体间碰撞未造成可测的水平位移：" + push + "，对照：" + baseline);
            System.out.printf(Locale.ROOT, "三具尸体通过堆叠检查；底部躯干位移 %.3f 格，对照 %.3f 格%n", push, baseline);
            benchmark();
        } finally {
            OdeHelper.closeODE();
        }
    }

    private static void checkStair() {
        try (Scene scene = new Scene()) {
            DBody torso = scene.addDoll(0, 0.23, 1.15, 0.0, -2.7);
            int touched = 0;
            for (int i = 0; i < 5 * HZ; i++) {
                scene.step();
                if (touched == 0 && scene.touchedTerrain == 2) {
                    touched = 2;
                } else if (touched == 2 && (scene.touchedTerrain & 1) != 0) {
                    touched = 3;
                }
            }
            require(
                    touched == 3
                            && torso.getPosition().get0() < STEP_EDGE
                            && torso.getPosition().get1() < STEP_TOP,
                    "布娃娃未从高台接触并滚落至下层：" + torso.getPosition() + "，接触标志：" + touched);
            System.out.println("布娃娃先后接触高台与下层地面");
        }
    }

    // 对照保留相同的投放顺序，但不创建跨尸体接触约束。
    private static double checkPile(boolean ignoreOtherDolls) {
        try (Scene scene = new Scene()) {
            scene.ignoreOtherDolls = ignoreOtherDolls;
            DBody bottom = scene.addDoll(0, 0.8, 0.96, 0.0, 0.0);
            scene.advance(3 * HZ);
            DVector3 start = new DVector3(bottom.getPosition());
            scene.addDoll(1, 0.86, 1.32, 0.0, -0.16);
            scene.advance(HZ);
            scene.addDoll(2, 0.92, 1.43, 0.0, 0.0);
            scene.advance(7 * HZ);
            List<DVector3> settled = scene.bodies.stream()
                    .map(body -> new DVector3(body.getPosition()))
                    .toList();
            int supportedFrames = 0;
            double maxDrift = 0.0;
            double maxDepth = 0.0;
            for (int i = 0; i < HZ; i++) {
                scene.step();
                if ((scene.supports[1] & 1) != 0 && (scene.supports[2] & 2) != 0 && scene.onStep) {
                    supportedFrames++;
                }
                for (int j = 0; j < settled.size(); j++) {
                    maxDrift = Math.max(
                            maxDrift,
                            settled.get(j).distance(scene.bodies.get(j).getPosition()));
                }
                maxDepth = Math.max(maxDepth, scene.maxDepth);
            }
            if (!ignoreOtherDolls) {
                require(
                        supportedFrames >= 55 && maxDrift < 0.04 && maxDepth < 0.02,
                        "阶梯上的三层支撑未稳定：支撑帧=" + supportedFrames + "，最大漂移=" + maxDrift + "，最大穿透=" + maxDepth);
                System.out.printf(
                        Locale.ROOT,
                        "最终一秒：支撑 %d/%d 帧，最大漂移 %.3f 格，最大穿透 %.3f 格%n",
                        supportedFrames,
                        HZ,
                        maxDrift,
                        maxDepth);
            }
            return Math.hypot(
                    bottom.getPosition().get0() - start.get0(),
                    bottom.getPosition().get2() - start.get2());
        }
    }

    private static void benchmark() {
        for (int i = 0; i < 4; i++) {
            benchmarkScene(null, 0);
        }
        long[] times = new long[6 * BENCHMARK_STEPS];
        int pairs = 0;
        for (int i = 0; i < 6; i++) {
            pairs += benchmarkScene(times, i * BENCHMARK_STEPS);
        }
        require(pairs > 0, "性能场景未检测到跨尸体接触");
        Arrays.sort(times);
        System.out.printf(
                Locale.ROOT,
                "%d 具尸体（80 个刚体），%d 步：P50 %.3f ms，P95 %.3f ms，最大 %.3f ms；跨尸体接触对 %d%n",
                BENCHMARK_DOLLS,
                times.length,
                times[times.length / 2] / 1e6,
                times[times.length * 95 / 100] / 1e6,
                times[times.length - 1] / 1e6,
                pairs);
    }

    private static int benchmarkScene(long[] times, int offset) {
        try (Scene scene = new Scene()) {
            for (int i = 0; i < BENCHMARK_DOLLS; i++) {
                scene.addDoll(i, 0.65 + (i % 2) * 0.12, 0.91 + (i % 4) * 0.48, i < 4 ? -1.1 : 1.1, -0.15);
            }
            int pairs = 0;
            for (int i = 0; i < BENCHMARK_STEPS; i++) {
                long start = System.nanoTime();
                scene.step();
                if (times != null) {
                    times[offset + i] = System.nanoTime() - start;
                }
                pairs += scene.interDollPairs;
            }
            return pairs;
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static final class Scene implements AutoCloseable {
        private final DWorld world = OdeHelper.createWorld();
        private final DSpace space = OdeHelper.createHashSpace();
        private final DJointGroup contacts = OdeHelper.createJointGroup();
        private final DContactBuffer buffer = new DContactBuffer(MAX_CONTACTS);
        private final DGeom.DNearCallback collide = this::collide;
        private final int[] supports = new int[BENCHMARK_DOLLS];
        private final List<DBody> bodies = new ArrayList<>();
        private boolean ignoreOtherDolls;
        private boolean onStep;
        private int touchedTerrain;
        private int interDollPairs;
        private double maxDepth;

        Scene() {
            world.setGravity(0.0, -9.81, 0.0);
            world.setQuickStepNumIterations(48);
            world.setCFM(1e-5);
            world.setDamping(0.015, 0.04);
            world.setContactMaxCorrectingVel(1.5);
            box(FLOOR, 0.0, -0.5, 12.0, 1.0);
            box(STEP, STEP_EDGE + 2.0, STEP_TOP / 2.0, 4.0, STEP_TOP);
        }

        private void box(int tag, double x, double y, double width, double height) {
            DBox box = OdeHelper.createBox(space, width, height, 10.0);
            box.setPosition(x, y, 0.0);
            box.setData(tag);
        }

        DBody addDoll(int tag, double x, double y, double z, double vx) {
            DMass torsoMass = OdeHelper.createMass();
            torsoMass.setBoxTotal(4.0, 0.37, 0.27, 0.55);
            DBody torso = body(tag, x, y, z, vx, torsoMass, OdeHelper.createBox(space, 0.37, 0.27, 0.55));
            DBody head = capsule(tag, x, y, z + 0.45, 0.13, 0.10, 0.8, vx);
            joint(torso, head, x, y, z + 0.33);
            for (int side : new int[] {-1, 1}) {
                double armX = x + side * 0.27;
                DBody arm = capsule(tag, armX, y, z + 0.08, 0.072, 0.18, 0.6, vx);
                DBody forearm = capsule(tag, armX, y, z - 0.18, 0.06, 0.17, 0.45, vx);
                joint(torso, arm, x + side * 0.20, y, z + 0.21);
                hinge(arm, forearm, armX, y, z - 0.05, -0.12, 1.7);
                double legX = x + side * 0.11;
                DBody thigh = capsule(tag, legX, y, z - 0.40, 0.09, 0.20, 1.1, vx);
                DBody shin = capsule(tag, legX, y, z - 0.71, 0.075, 0.24, 0.8, vx);
                joint(torso, thigh, legX, y, z - 0.25);
                hinge(thigh, shin, legX, y, z - 0.55, -1.7, 0.12);
            }
            return torso;
        }

        private DBody capsule(
                int tag, double x, double y, double z, double radius, double length, double kg, double vx) {
            DMass mass = OdeHelper.createMass();
            mass.setCapsuleTotal(kg, 3, radius, length);
            return body(tag, x, y, z, vx, mass, OdeHelper.createCapsule(space, radius, length));
        }

        private DBody body(int tag, double x, double y, double z, double vx, DMass mass, DGeom geom) {
            DBody body = OdeHelper.createBody(world);
            body.setMass(mass);
            body.setPosition(x, y, z);
            body.setLinearVel(vx, 0.0, 0.0);
            geom.setBody(body);
            geom.setData(tag);
            bodies.add(body);
            return body;
        }

        private void joint(DBody first, DBody second, double x, double y, double z) {
            DUniversalJoint joint = OdeHelper.createUniversalJoint(world);
            joint.attach(first, second);
            joint.setAnchor(x, y, z);
            joint.setAxis1(1.0, 0.0, 0.0);
            joint.setAxis2(0.0, 1.0, 0.0);
            joint.setParam(dParamLoStop1, -0.85);
            joint.setParam(dParamHiStop1, 0.85);
            joint.setParam(dParamLoStop2, -0.45);
            joint.setParam(dParamHiStop2, 0.45);
        }

        private void hinge(DBody first, DBody second, double x, double y, double z, double low, double high) {
            DHingeJoint joint = OdeHelper.createHingeJoint(world);
            joint.attach(first, second);
            joint.setAnchor(x, y, z);
            joint.setAxis(1.0, 0.0, 0.0);
            joint.setParamLoStop(low);
            joint.setParamHiStop(high);
        }

        private void collide(Object unused, DGeom first, DGeom second) {
            DBody a = first.getBody();
            DBody b = second.getBody();
            int tagA = (int) first.getData();
            int tagB = (int) second.getData();
            boolean interDoll = a != null && b != null && tagA != tagB;
            if ((a == null && b == null)
                    || (interDoll && ignoreOtherDolls)
                    || (a != null
                            && b != null
                            && !interDoll
                            && OdeHelper.areConnectedExcluding(a, b, DContactJoint.class))) {
                return;
            }
            int count = OdeHelper.collide(first, second, MAX_CONTACTS, buffer.getGeomBuffer());
            if (count > 0 && interDoll) {
                interDollPairs++;
            }
            for (int i = 0; i < count; i++) {
                DContact contact = buffer.get(i);
                contact.surface.mode = dContactApprox1;
                contact.surface.mu = 0.85;
                double up = contact.geom.normal.get1();
                if (interDoll && Math.abs(up) > 0.55) {
                    int above = up > 0.0 ? tagA : tagB;
                    int below = up > 0.0 ? tagB : tagA;
                    supports[above] |= 1 << below;
                }
                if (a == null || b == null) {
                    int terrain = a == null ? tagA : tagB;
                    touchedTerrain |= terrain == STEP ? 2 : 1;
                    onStep |= terrain == STEP && (a == null ? tagB : tagA) == 0 && Math.abs(up) > 0.55;
                }
                maxDepth = Math.max(maxDepth, contact.geom.depth);
                OdeHelper.createContactJoint(world, contacts, contact).attach(a, b);
            }
        }

        void step() {
            Arrays.fill(supports, 0);
            touchedTerrain = 0;
            onStep = false;
            interDollPairs = 0;
            maxDepth = 0.0;
            space.collide(null, collide);
            require(world.quickStep(1.0 / HZ), "刚体求解步骤失败");
            contacts.empty();
        }

        void advance(int steps) {
            for (int i = 0; i < steps; i++) {
                step();
            }
        }

        @Override
        public void close() {
            contacts.destroy();
            space.destroy();
            world.destroy();
        }
    }
}
