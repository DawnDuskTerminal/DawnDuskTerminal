package com.dawnduskterminal.frostfleee.physics;

/** Standalone Java 21 checks; no game or native runtime required. */
public final class CapsuleCollisionTest {
    private static final double S = Math.sqrt(0.5);

    public static void main(String[] args) {
        massAndPose();
        parallelAndCrossing();
        roundedEnds();
        boxEdges();
        rotatedBox();
        terrainAndWake();
        islandContact();
        flatSeam();
        clippedUpward();
        System.out.println("CapsuleCollisionTest passed");
    }

    private static void massAndPose() {
        Body a = new Body().capsule(.5, 2, Math.PI / 4, 4);
        // Three kilograms of cylinder, one kilogram of spherical caps.
        near(.25, a.invMass);
        near(1 / (.375 + .1), a.invIy);
        near(1 / (3 * (.0625 + 1.0 / 3) + .1 + 1 + .375), a.invIx);
        near(a.invIx, a.invIz);
        near(1, a.qw);
        near(0, a.qz);
        a.im = a.invMass;
        a.iix = a.invIx;
        a.iiy = a.invIy;
        a.iiz = a.invIz;
        a.refresh();
        near(1, a.r00);
        near((a.invIx - a.invIy) / 2, a.j01);
        a.applyImpulse(0, 0, 1, 0, 1, 0);
        near(a.j00, a.wx);
        near(a.j01, a.wy);
        near(.5 * (a.vz + a.wx), a.kineticEnergy());
        a.rotation(S, 0, 0, S).position(2, 3, 4);
        a.updateBounds(0);
        near(.5, a.halfHeight());
        near(2 - .5 - S - a.margin, a.minX);
        near(3 + .5 + a.margin, a.maxY);
        near(4 + .5 + S + a.margin, a.maxZ);
        a.capsule(.5, 0, 1, 2);
        near(5, a.invIx);
        near(5, a.invIy);
        a.box(1, 2, 3, 1);
        near(3, a.halfHeight());
    }

    private static void parallelAndCrossing() {
        Body a = new Body().capsule(.2, 2, 0, 1);
        Body b = new Body().capsule(.3, 2, Math.PI, 1).position(.4, .5, 0);
        BoxCollision q = contact(a, b);
        check(q.count() == 2, "parallel support");
        near(-1, q.normalX());
        near(-.5, q.pointAY(0));
        near(1, q.pointAY(1));
        near(.1, q.penetrationDepth(0));
        near(.1, q.penetrationDepth(1));
        b.capsule(.3, 2, .01, 1);
        q = contact(a, b);
        check(q.count() == 2, "slight tilt retains both supports");
        check(q.penetrationDepth(0) > q.penetrationDepth(1), "tilted supports have different depths");
        b.capsule(.3, 2, Math.PI, 1).position(0, 0, 0);
        q = contact(a, b);
        near(0, q.normalY());
        near(.5, q.penetrationDepth(0));
        b.capsule(.3, 2, Math.PI / 2, 1).position(.3, .4, .45);
        q = contact(a, b);
        near(-1, q.normalZ());
        near(0, q.pointAX(0));
        near(.4, q.pointAY(0));
        near(.05, q.penetrationDepth(0));
        b.position(.3, .4, 0);
        q = contact(a, b);
        near(1, Math.abs(q.normalZ()));
        near(.5, q.penetrationDepth(0));
        near(-q.normalZ(), contact(b, a).normalZ());
    }

    private static void roundedEnds() {
        Body a = new Body().capsule(.2, 2, 0, 1);
        Body b = new Body().capsule(.3, 2, -Math.PI / 2, 1).position(1.4, 1.4, 0);
        BoxCollision q = new BoxCollision();
        q.setA(a);
        q.setB(b);
        check(!q.overlaps(0), "rounded caps must miss despite overlapping bounds");
        check(q.collide(.07), "speculative cap contact");
        near(.5 - Math.sqrt(.32), q.penetrationDepth(0));
        near(-S, q.normalX());
        near(-S, q.normalY());
        b.capsule(.1, 0, 0, 1).position(0, 1.25, 0);
        q = contact(a, b);
        near(.05, q.penetrationDepth(0));
        near(-1, q.normalY());
        a.capsule(.2, 0, 0, 1).position(0, 1.25, 0);
        near(.3, contact(a, b).penetrationDepth(0));
    }

    private static void boxEdges() {
        Body a = new Body().capsule(.2, 2, Math.PI / 4, 1);
        BoxCollision q = new BoxCollision();
        q.setB(-.5, -.5, -1, .5, .5, 1);
        q.setA(a.position(.65, .65, 0));
        check(!q.collide(0), "line misses box edge");
        for (double offset : new double[] {.6, .4}) {
            q.setA(a.position(offset, offset, 0));
            check(q.collide(0), "line against box edge");
            near(.2 + (.5 - offset) / S, q.penetrationDepth(0));
            near(S, q.normalX());
            near(S, q.normalY());
            near(.5, q.pointBX(0));
            near(.5, q.pointBY(0));
        }
        q.setA(a.capsule(.2, 0, 0, 1).position(.62, .62, 1.12));
        check(!q.overlaps(0), "sphere misses corner");
        q.setA(a.position(.6, .6, 1.1));
        check(q.collide(0), "sphere against corner");
        near(.2 - Math.sqrt(.03), q.penetrationDepth(0));
        near(1 / Math.sqrt(3), q.normalZ());
        q.setA(a.position(.5000000005, .65, 0));
        check(q.collide(0), "sphere just outside the face footprint still touches its rim");
        near(.05, q.penetrationDepth(0));
        q.setA(a.position(-.4, 0, 0));
        check(q.collide(0), "sphere inside");
        near(-1, q.normalX());
        near(.3, q.penetrationDepth(0));
        check(!q.overlaps(.31) && q.overlaps(.29), "overlap tolerance");
    }

    private static void rotatedBox() {
        Body box = new Body().box(1, .3, 2, 1).rotation(1, 2, 3, 4).position(4, 2, -1);
        V3 up = new V3().set(0, 1, 0).rotate(box.qx, box.qy, box.qz, box.qw);
        Body a = new Body().capsule(.2, 3, Math.PI / 2, 1);
        a.rotation(box.qx, box.qy, box.qz, box.qw).position(4 + .45 * up.x, 2 + .45 * up.y, -1 + .45 * up.z);
        BoxCollision q = contact(a, box), reverse = contact(box, a);
        check(q.count() == 2, "rotated face clips long cylinder");
        near(up.x, q.normalX());
        near(up.y, q.normalY());
        near(up.z, q.normalZ());
        near(-up.x, reverse.normalX());
        for (int i = 0; i < 2; i++) {
            near(.05, q.penetrationDepth(i));
            near(q.pointAX(i), reverse.pointBX(i));
            near(q.pointBY(i), reverse.pointAY(i));
            near(q.pointAZ(i), reverse.pointBZ(i));
        }
        q.setB(a);
        q.setB(-1, -1, -1, 1, 1, 1);
        q.setA(new Body().box(.25, .25, .25, 1).position(0, 1.2, 0));
        check(q.collide(0) && q.count() == 4, "query reused for pure boxes");
        near(.05, q.penetrationDepth(0));
    }

    private static void flatSeam() {
        for (boolean seam : new boolean[] {true, false}) {
            var world = new PhysicsWorld();
            world.gravity = 0;
            world.colliders = (x, y, z, xx, yy, zz, out) -> {
                if (seam) out.add(-1, -1, 0, 1, 0, 1, 0, 0);
                out.add(-1, -1, 1, 1, 0, 2, 0, 0);
            };
            var sphere = new Body()
                    .capsule(.2, 0, 0, 1)
                    .position(0, seam ? .2 : .17, .95)
                    .velocity(0, 0, 10);
            single(world, sphere);
            world.step();
            if (seam) {
                check(
                        Math.abs(sphere.vy) < 1e-9 && Math.abs(sphere.vz - 10) < 1e-9,
                        "flat seam vy=" + sphere.vy + " vz=" + sphere.vz);
            } else {
                check(sphere.vy > 0 && sphere.vz < 10, "exposed rounded contact");
            }
        }
    }

    private static void clippedUpward() {
        var shape = new Body().capsule(.2, 2, Math.PI / 4, 1).position(.45, -.1, 0);
        var q = new BoxCollision();
        q.setA(shape);
        q.setB(-.5, -1, -1, .5, 0, 1);
        check(q.collideUpward(0), "buried diagonal capsule");
        near(.2, Math.abs((q.pointAX(0) - shape.x + q.pointAY(0) - shape.y) * S));
        near(0, q.pointBY(0));
        near(-q.pointAY(0), q.penetrationDepth(0));
    }

    private static void terrainAndWake() {
        PhysicsWorld world = new PhysicsWorld();
        world.colliders = (x, y, z, xx, yy, zz, out) -> out.add(-5, -1, -5, 5, 0, 5, .8, 0);
        Body a = new Body().capsule(.12, 1, Math.PI / 2, 1).position(0, .6, 0).velocity(0, -60, 0);
        Island island = single(world, a);
        world.step();
        check(a.y > .09 && world.contactCount() > 0, "fast capsule crossed floor");
        for (int i = 0; i < 180 && !island.asleep; i++) world.step();
        check(!island.failed && island.asleep && Math.abs(a.y - .12) < .01, "floor support and sleep");
        a.applyImpulse(0, 1, 0, a.x, a.y, a.z);
        check(!island.asleep, "impulse must wake capsule");
        world.step();
        check(a.vy > 0, "upward impulse");

        PhysicsWorld rim = new PhysicsWorld();
        rim.gravity = 0;
        rim.colliders = (x, y, z, xx, yy, zz, out) -> out.add(-1, -1, -1, 1, 0, 1, .8, 0);
        Body sphere = new Body().capsule(.2, 0, 0, 1).position(1.1, .1, 0);
        single(rim, sphere);
        rim.step();
        check(sphere.x > 1.1 && sphere.y > .1, "exposed rim must not turn into a flat floor");
        sphere.position(.99, -.1, 0).velocity(0, 0, 0);
        rim.step();
        check(sphere.y > -.1, "buried capsule exits through the open top");
    }

    private static void islandContact() {
        PhysicsWorld world = new PhysicsWorld();
        world.gravity = 0;
        Body a = new Body().capsule(.25, 1, 0, 1);
        Island sleeper = single(world, a);
        for (int i = 0; i < 40; i++) world.step();
        check(sleeper.asleep, "stationary capsule sleeps");
        Body b = new Body().box(.25, .4, .25, 1).position(.51, 0, 0).velocity(-3, 0, 0);
        single(world, b);
        world.step();
        check(!sleeper.asleep && a.vx < 0, "box impact must wake capsule and transfer momentum");
        near(-3, a.vx + b.vx);

        PhysicsWorld stack = new PhysicsWorld();
        single(stack, new Body().capsule(.2, 2, Math.PI / 2, 1).fixed());
        Body upper = new Body().capsule(.2, 1, Math.PI / 2, 1).position(0, .41, 0);
        Island resting = single(stack, upper);
        for (int i = 0; i < 180 && !resting.asleep; i++) stack.step();
        check(!resting.failed && resting.asleep && Math.abs(upper.y - .4) < .01, "parallel capsule support");
    }

    private static Island single(PhysicsWorld world, Body body) {
        return world.add(new Island(new Body[] {body}, new Joint[0]));
    }

    private static BoxCollision contact(Body a, Body b) {
        BoxCollision q = new BoxCollision();
        q.setA(a);
        q.setB(b);
        check(q.collide(0), "missing contact");
        double x = q.normalX(), y = q.normalY(), z = q.normalZ();
        near(1, x * x + y * y + z * z);
        for (int i = 0; i < q.count(); i++) {
            double depth = q.penetrationDepth(i);
            near(depth * x, q.pointBX(i) - q.pointAX(i));
            near(depth * y, q.pointBY(i) - q.pointAY(i));
            near(depth * z, q.pointBZ(i) - q.pointAZ(i));
        }
        return q;
    }

    private static void near(double expected, double actual) {
        if (!(Math.abs(expected - actual) < 1e-8)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
