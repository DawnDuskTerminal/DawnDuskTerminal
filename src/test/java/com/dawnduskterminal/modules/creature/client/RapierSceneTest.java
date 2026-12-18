package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend.Kind;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import com.dawnduskterminal.modules.creature.entity.RapierMotherTest;
import com.dawnduskterminal.modules.creature.entity.RapierSolverTest;
import com.google.gson.JsonParser;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class RapierSceneTest {
    private static final Path CACHE = Path.of("native-cache");

    public static void main(String[] args) throws IOException {
        var engine = RagdollBackend.RAPIER;
        check(engine.requireRoute(Mode.CLIENT, Kind.FOREST_RANGER, true) == Mode.CLIENT, "client route");
        check(engine.requireRoute(Mode.OFF, null, false) == Mode.OFF, "disabled");
        reject(
                () -> RagdollBackend.FROSTFLEEE.requireRoute(Mode.SERVER, Kind.STRING_SMALL, false),
                "missing server skeleton");
        check(RagdollBackend.JOLT.requireRoute(Mode.SERVER, Kind.FOREST_RANGER, true) == Mode.SERVER, "server route");
        reject(
                () -> RagdollBackend.JOLT.requireRoute(Mode.SERVER, Kind.STRING_SMALL, false),
                "missing server skeleton");
        check(engine.requireRoute(Mode.SERVER, Kind.FOREST_RANGER, true) == Mode.SERVER, "Rapier server route");
        check(
                RagdollBackend.FROSTFLEEE.requireRoute(Mode.SERVER, Kind.FOREST_RANGER, true) == Mode.SERVER,
                "Frostfleee server route");
        reject(
                () -> RagdollBackend.FROSTFLEEE.requireRoute(Mode.SERVER, Kind.FOREST_RANGER, false),
                "missing server skeleton");
        check(engine.requireRoute(Mode.CLIENT, Kind.STRING_LARGE, true) == Mode.CLIENT, "large ring route");
        reject(() -> engine.requireRoute(Mode.SERVER, Kind.LOYAL_ZOMBIE, false), "LOYAL_ZOMBIE");
        platform("Windows 11", "amd64", "/native/windows-x86_64/ddt_rapier.dll");
        platform("Linux", "x86_64", "/native/linux-x86_64/libddt_rapier.so");
        platform("Linux", "aarch64", "/native/linux-aarch64/libddt_rapier.so");
        platform("Mac OS X", "amd64", "/native/macos-x86_64/libddt_rapier.dylib");
        platform("Darwin", "arm64", "/native/macos-aarch64/libddt_rapier.dylib");
        reject(() -> engine.checkPlatform("Windows 11", "aarch64"), "Unsupported Rapier");
        reject(() -> engine.checkPlatform("Linux", "i386"), "Unsupported Rapier");
        reject(() -> engine.checkPlatform("Mac OS X", "ppc64"), "Unsupported Rapier");
        reject(() -> engine.checkPlatform("FreeBSD", "amd64"), "Unsupported Rapier");
        reject(() -> RapierNative.verifyAbi(104), "ABI");
        reject(() -> RapierNative.verifyAbi(108), "ABI");
        reject(() -> RapierNative.verifyAbi(208), "ABI");
        try {
            RapierNative.verifiedBytes("/absent-rapier.so");
            throw new AssertionError("missing library accepted");
        } catch (IOException expected) {
            check(expected.getMessage().contains("Missing Rapier"), expected.toString());
        }
        check(
                DeathRagdoll.conflicts("physicsmod")
                        && DeathRagdoll.conflicts("physics_mod")
                        && DeathRagdoll.conflicts("custom_ragdoll")
                        && !DeathRagdoll.conflicts("dawnduskterminal"),
                "compatibility");
        System.out.println("Routes, missing library, ABI, unsupported platforms and mod conflicts verified");
        droneAnchors();
        floatingLaunch();
        for (var backend : RagdollBackend.values()) {
            collision(backend);
            slimes(backend);
        }
        edgeCollisions(0);
        edgeCollisions(29_999_000.173);
        separateQueries();
        for (double x : new double[] {0, 1_000_000.173, 29_999_000.173}) run(x);
        long world = RapierNative.open();
        double[] part = {0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 0};
        for (double invalid : new double[] {-1, Double.NaN, Double.POSITIVE_INFINITY}) {
            reject(() -> RapierNative.create(world, part, new double[0], invalid, .9, 1.4, true), "gravity or drag");
            reject(() -> RapierNative.create(world, part, new double[0], .09, invalid, 1.4, true), "gravity or drag");
            reject(() -> RapierNative.create(world, part, new double[0], .09, .9, invalid, true), "gravity or drag");
        }
        reject(() -> RapierNative.create(world, new double[17], new double[0], 1, 0, 0, true), "stride");
        part[17] = 2;
        reject(() -> RapierNative.create(world, part, new double[0], 1, 0, 0, true), "rig");
        part[17] = 1;
        long rig = RapierNative.create(world, part, new double[0], 1, 0, 0, true);
        reject(() -> RapierNative.place(world, rig, 0, new double[7]), "pose");
        reject(() -> RapierNative.read(world, rig, new double[12]), "output size");
        reject(() -> RapierNative.velocity(world, rig, -1, new double[6]), "part");
        reject(() -> RapierNative.install(world, new double[6]), "terrain");
        reject(() -> RapierNative.impulse(world, rig, 0, new double[] {0, 0, 0, Double.NaN, 0, 0}, false), "nonfinite");
        java.util.concurrent.CompletableFuture.runAsync(
                        () -> reject(() -> RapierNative.advance(world), "invalid Rapier world"))
                .join();
        RapierNative.remove(world, rig);
        reject(() -> RapierNative.wake(world, rig), "invalid Rapier rig");
        RapierNative.close(world);
        RapierSolverTest.run(CACHE);
        mother();
        motherIsolation();
        reject(() -> RapierNative.step(world, new double[0]), "invalid Rapier world");
        System.out.println("Released world rejected; no stale native handles");
    }

    private static void platform(String os, String arch, String expected) throws IOException {
        RagdollBackend.RAPIER.checkPlatform(os, arch);
        check(RagdollBackend.rapierLibrary(os, arch).equals(expected), expected);
        byte[] bytes = RapierNative.verifiedBytes(expected);
        if (!expected.endsWith(".dll")) return;
        Path cache = Files.createTempDirectory(Files.createDirectories(CACHE), "dll-test-");
        Path file = RapierNative.extract(cache, expected, bytes);
        check(file.equals(RapierNative.extract(cache, expected, bytes)), "reused DLL");
        for (int delta : new int[] {-1, 0, 1}) {
            byte[] changed = Arrays.copyOf(bytes, bytes.length + delta);
            if (delta == 0) changed[changed.length - 1] ^= 1;
            Files.write(file, changed);
            try {
                RapierNative.extract(cache, expected, bytes);
                throw new AssertionError("modified DLL accepted: " + delta);
            } catch (IOException expectedFailure) {
                check(expectedFailure.getMessage().contains("cache mismatch"), expectedFailure.toString());
            }
            check(Arrays.equals(changed, Files.readAllBytes(file)), "rejected DLL altered: " + delta);
        }
        System.out.println("DLL cache reuse and rejection without replacement verified: short, changed, trailing byte");
    }

    private static void droneAnchors() throws IOException {
        var rig = RagdollRig.drone(2.5);
        var head = rig.parts.getFirst();
        check(head.half.equals(new Vec3(1.25, 1.25, 1.25)) && head.mass == 32, "drone head");
        String asset = "/assets/dawnduskterminal/geo/ghasbigail.geo.json";
        try (var stream = RapierSceneTest.class.getResourceAsStream(asset)) {
            if (stream == null) throw new IOException(asset);
            var model = JsonParser.parseString(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
            var bones = model.getAsJsonObject()
                    .getAsJsonArray("minecraft:geometry")
                    .get(0)
                    .getAsJsonObject()
                    .getAsJsonArray("bones");
            int count = 0;
            for (var bone : bones) {
                var data = bone.getAsJsonObject();
                String name = data.get("name").getAsString().replace("_", "");
                if (!name.startsWith("ribbon")) continue;
                var pivot = data.getAsJsonArray("pivot");
                var anchor = new Vec3(
                        -pivot.get(0).getAsDouble() / 16,
                        pivot.get(1).getAsDouble() / 16,
                        pivot.get(2).getAsDouble() / 16);
                var part = rig.parts.get(rig.names.get(name));
                var joint = rig.joints.get(part.index - 1);
                check(joint.b == part && joint.anchor.distanceTo(anchor) < 1e-8, "drone anchor: " + name);
                check(part.half.x == 3.75 / 16 && part.half.z == 3.75 / 16 && part.mass == .3, name);
                count++;
            }
            check(count == 18, "drone ribbons: " + count);
        }
    }

    private static void floatingLaunch() {
        for (var rig : List.of(
                RagdollRig.ghast(true, 8),
                RagdollRig.ghast(false, 1.5),
                RagdollRig.carrier(7),
                RagdollRig.drone(2.5),
                RagdollRig.humanoid(1.8, true, true).floating(),
                RagdollRig.slime(.5, true))) {
            check(rig.floating, "missing floating flag");
            rig.spawn(Vec3.ZERO, new Vec3(.75, .25, 0), 180);
            for (var part : rig.parts) {
                check(part.velocity.distance(15, 5, 0) < 1e-8, "extra floating impulse");
                check(part.spin.distance(0, 0, -.9) < 1e-8, "floating spin limit");
            }
        }
    }

    private static void mother() {
        var ground = new AABB(-16, 99, -16, 17, 100, 17);
        boolean[] floor = {true};
        var rig = RagdollRig.carrier(7);
        rig.spawn(new Vec3(.5, 124, .5), new Vec3(.1, 0, 0), 45);
        try (var scene = new RapierScene(
                        (bounds, out) -> {
                            if (!floor[0] || !bounds.intersects(ground)) return;
                            for (int z = -16; z <= 16; z++) {
                                for (int x = -16; x <= 16; x++) {
                                    var block = new AABB(x, 99, z, x + 1, 100, z + 1);
                                    if (bounds.intersects(block)) out.accept(block);
                                }
                            }
                        },
                        CACHE);
                var pose = scene.add(rig)) {
            int sleep = 0;
            double peak = 0;
            for (int tick = 1; tick <= 200; tick++) {
                scene.step();
                peak = Math.max(peak, RapierMotherTest.limitRatio(pose));
                if (tick == 20) {
                    var root = pose.position(0);
                    check(root.x > 1.5 && root.y > 127 && root.y < 127.5, "mother launch or slow fall " + root);
                }
                if (pose.sleeping() && sleep == 0) sleep = tick;
            }
            double bottom = Double.POSITIVE_INFINITY;
            for (var part : rig.parts) {
                var up = pose.rotation(part.index)
                        .invert()
                        .transform(new Vector3f(0, 1, 0))
                        .absolute();
                double radius = up.x * part.half.x + up.y * part.half.y + up.z * part.half.z;
                bottom = Math.min(bottom, pose.position(part.index).y - radius);
            }
            System.out.printf("Rapier local mother: sleep=%d bottom=%.8f peak=%.8f%n", sleep, bottom, peak);
            check(!pose.failed() && pose.sleeping() && Math.abs(bottom - 100) < .02 && peak <= 1, "local mother rest");
            floor[0] = false;
            double height = pose.position(0).y;
            for (int i = 0; i < 26; i++) {
                scene.step();
                check(!pose.sleeping() && RapierMotherTest.limitRatio(pose) <= 1, "local mother drop");
            }
            check(!pose.sleeping() && height - pose.position(0).y > .5, "local mother support removal");
        }
    }

    private static void motherIsolation() {
        var drone = RagdollRig.drone(2.5);
        drone.spawn(Vec3.ZERO, new Vec3(.1, 0, 0), 45);
        var mother = RagdollRig.carrier(7);
        mother.spawn(new Vec3(40, 0, 0), Vec3.ZERO, 45);
        var scaled = RagdollRig.carrier(5.25);
        scaled.spawn(new Vec3(-40, 0, 0), Vec3.ZERO, 45);
        try (var shared = new RapierScene((bounds, out) -> {}, CACHE);
                var control = new RapierScene((bounds, out) -> {}, CACHE);
                var left = shared.add(scaled);
                var right = shared.add(mother);
                var together = shared.add(drone);
                var alone = control.add(drone)) {
            for (int tick = 0; tick < 12; tick++) {
                if (tick == 6) left.close();
                shared.step();
                control.step();
                for (var part : drone.parts) {
                    int i = part.index;
                    check(
                            together.position(i).distanceTo(alone.position(i)) < 1e-9
                                    && together.rotation(i).equals(alone.rotation(i)),
                            "disconnected drone changed with mother");
                }
            }
            check(!right.failed(), "remaining mother invalid after removal");
        }
    }

    private static void slimes(RagdollBackend engine) {
        var adult = RagdollRig.slime(2, false);
        var young = RagdollRig.slime(.75, true);
        for (var rig : List.of(adult, young)) {
            check(rig.parts.size() == 1 && rig.joints.isEmpty() && rig.names.get("head") == 0, "slime topology");
        }
        check(!adult.floating && adult.parts.getFirst().mass == 64, "adult mass");
        check(young.floating && young.parts.getFirst().mass == 1, "hatchling mass");
        double x = 29_999_000.173;
        var ground = new AABB(x - 20, -1, -x - 20, x + 20, 0, -x + 20);
        adult.spawn(new Vec3(x, 20, -x - 4), new Vec3(.1, 0, 0), 180);
        young.spawn(new Vec3(x, 20, -x + 4), new Vec3(.1, 0, 0), 180);
        try (var scene = LocalRagdollScene.open(engine, (bounds, out) -> out.accept(ground), CACHE);
                var normal = scene.add(adult);
                var flying = scene.add(young)) {
            for (int i = 0; i < 20; i++) scene.step();
            double ratio = (20.375 - flying.position(0).y) / (21 - normal.position(0).y);
            double dx = flying.position(0).x - x;
            double angle = flying.rotation(0).angle();
            // 将一秒内的位移与转角同连续阻尼解比较，容差覆盖各后端的离散积分误差。
            double travel = (1 - Math.exp(-.9)) / .9;
            check(Math.abs(ratio - 2 * .09 * (1 - travel) / .9) < .005, engine + " gravity ratio " + ratio);
            check(Math.abs(dx - 2 * travel) < .03, engine + " linear drag " + dx);
            check(Math.abs(angle - .45 * (1 - Math.exp(-1.4)) / 1.4) < .007, engine + " angular drag " + angle);
            for (int i = 20; i < 600 && !(normal.sleeping() && flying.sleeping()); i++) scene.step();
            checkSlimeGround(normal, 1);
            checkSlimeGround(flying, .375);
        }
    }

    private static void checkSlimeGround(LocalRagdollScene.LocalPose pose, double half) {
        var up = pose.rotation(0).invert().transform(new Vector3f(0, 1, 0)).absolute();
        double bottom = pose.position(0).y - half * (up.x + up.y + up.z);
        check(!pose.failed() && Math.abs(bottom) < .02, "slime grounding: " + bottom);
    }

    private static RagdollRig incoming(int side) {
        var rig = RagdollRig.humanoid(1.8, true, true);
        rig.spawn(new Vec3(side * .75, 3, 0), Vec3.ZERO, 180);
        for (var part : rig.parts) {
            part.velocity.set(-side * 2, 0, 0);
            part.spin.zero();
        }
        return rig;
    }

    private static void collision(RagdollBackend engine) {
        try (var scene = LocalRagdollScene.open(engine, (box, out) -> {}, CACHE);
                var control = LocalRagdollScene.open(engine, (box, out) -> {}, CACHE);
                var left = scene.add(incoming(-1));
                var right = scene.add(incoming(1));
                var alone = control.add(incoming(-1))) {
            for (int i = 0; i < 9; i++) {
                scene.step();
                control.step();
            }
            double gap = right.position(0).x - left.position(0).x;
            System.out.printf(
                    "%s shared-world torso gap=%.6f separate-world free x=%.6f%n", engine, gap, alone.position(0).x);
            check(gap > .2 && alone.position(0).x > .05, "inter-corpse collision or world isolation: " + engine);
        }
    }

    private static void edgeCollisions(double x) {
        var origin = new Vec3(x, 0, -x);
        var ghast = RagdollRig.ghast(true, 8);
        ghast.spawn(origin, Vec3.ZERO, 180);
        var wall = new AABB(11.6, 1, -1, 12.6, 5, 1).move(origin);
        edgeCollision(RagdollBackend.RAPIER, ghast, ghast.names.get("righttentacle3"), wall, new Vec3(1, 0, 0));
        var down = new Vec3(0, -1, 0);
        var platform = new AABB(-.5, -10.1, -.5, .5, -9.1, .5).move(origin);
        edgeCollision(RagdollBackend.RAPIER, ghast, ghast.names.get("legm3"), platform, down);
        for (var rig : List.of(RagdollRig.carrier(7), RagdollRig.drone(2.5))) {
            rig.spawn(origin, Vec3.ZERO, 180);
            var tip = rig.parts.getLast();
            var floor = new AABB(-.5, -1.1, -.5, .5, -.1, .5).move(tip.position.subtract(0, tip.half.y, 0));
            for (var backend : List.of(RagdollBackend.FROSTFLEEE, RagdollBackend.RAPIER)) {
                edgeCollision(backend, rig, tip.index, floor, down);
            }
        }
        var support = new AABB(-.5, -1.1, -.5, .5, -.1, .5).move(origin);
        for (boolean large : new boolean[] {false, true}) {
            var ring = RagdollRig.string(large, 1.15F);
            ring.spawn(origin, Vec3.ZERO, 135);
            edgeCollision(RagdollBackend.RAPIER, ring, ring.parts.size() / 2, support, down);
        }
    }

    private static void edgeCollision(
            RagdollBackend backend, RagdollRig rig, int index, AABB obstacle, Vec3 direction) {
        for (var part : rig.parts) {
            part.velocity.set(2 * direction.x, 2 * direction.y, 2 * direction.z);
            part.spin.zero();
        }
        LocalRagdollScene.Terrain terrain = (bounds, out) -> {
            if (bounds.intersects(obstacle)) out.accept(obstacle);
        };
        try (var scene = LocalRagdollScene.open(backend, terrain, CACHE);
                var control = LocalRagdollScene.open(backend, (bounds, out) -> {}, CACHE);
                var blocked = scene.add(rig);
                var free = control.add(rig)) {
            var start = free.position(index);
            for (int i = 0; i < 4; i++) {
                scene.step();
                control.step();
            }
            double hit = blocked.position(index).subtract(start).dot(direction);
            double travel = free.position(index).subtract(start).dot(direction);
            System.out.printf("%s edge %s blocked=%.6f free=%.6f%n", backend, start, hit, travel);
            check(hit < .2 && travel > .35, "edge collision at " + start);
        }
    }

    private static void separateQueries() {
        double x = 29_999_000.173;
        var near = RagdollRig.string(false, 1);
        near.spawn(Vec3.ZERO, Vec3.ZERO, 180);
        var far = RagdollRig.ghast(true, 8);
        far.spawn(new Vec3(x, 0, -x), new Vec3(.2, 0, 0), 135);
        var tip = far.parts.get(far.names.get("righttentacle3"));
        var queries = new ArrayList<AABB>();
        try (var scene = LocalRagdollScene.open(RagdollBackend.RAPIER, (bounds, out) -> queries.add(bounds), CACHE);
                var ring = scene.add(near);
                var ghast = scene.add(far)) {
            for (int i = 0; i < 3; i++) {
                // 试放按分段查询，逐刻采集则须按遗体查询，并使用步进前的实际姿态。
                queries.clear();
                var center = ring.position(0);
                var axis = ghast.rotation(tip.index)
                        .invert()
                        .transform(new Vector3f(1, 0, 0))
                        .absolute();
                double radius = axis.x * tip.half.x + axis.y * tip.half.y + axis.z * tip.half.z;
                double edge = ghast.position(tip.index).x + radius;
                scene.step();
                check(queries.size() == 2 && queries.getFirst().contains(center), "terrain queries: " + queries);
                check(queries.getFirst().maxX < 20 && queries.getLast().minX > x - 20, "merged terrain: " + queries);
                check(Math.abs(queries.getLast().maxX - edge - 3) < 1e-5, "rotated tip: " + queries);
            }
        }
    }

    private static void run(double x) {
        var ground = new AABB(x - 20, -1, -x - 20, x + 20, 0, -x + 20);
        boolean[] floor = {true};
        try (var scene = LocalRagdollScene.open(
                RagdollBackend.RAPIER,
                (box, out) -> {
                    if (floor[0] && box.intersects(ground)) out.accept(ground);
                },
                CACHE)) {
            var rig = RagdollRig.humanoid(1.8, true, true);
            var body = new DeathRagdoll(scene, rig, 1.8, 73, new Vec3(x, 2, -x), new Vec3(.08, .03, -.02));
            check(!scene.empty() && rig.parts.size() == 10 && rig.joints.size() == 9, "missing rig");
            double error = 0;
            for (var part : rig.parts)
                error = Math.max(error, body.pose.position(part.index).distanceTo(part.position));
            check(error < 1e-8, "first pose error " + error);
            int contact = -1, sleep = -1;
            double bottom = 0;
            for (int tick = 1; tick <= 240; tick++) {
                body.snapshot();
                scene.step();
                bottom = Double.POSITIVE_INFINITY;
                for (var part : rig.parts) {
                    var p = body.pose.position(part.index);
                    var q = body.pose.rotation(part.index);
                    check(Double.isFinite(p.lengthSqr()) && Math.abs(q.lengthSquared() - 1) < 1e-5, "invalid pose");
                    var y = q.invert().transform(new Vector3f(0, 1, 0)).absolute();
                    bottom = Math.min(bottom, p.y - y.x * part.half.x - y.y * part.half.y - y.z * part.half.z);
                }
                if (contact < 0 && bottom <= .003) contact = tick;
                if (body.pose.sleeping() && sleep < 0) sleep = tick;
                if (tick == 30) {
                    try (var bad = LocalRagdollScene.open(
                            RagdollBackend.RAPIER, (box, out) -> out.accept(new AABB(0, 0, 0, 0, 0, 0)), CACHE)) {
                        new DeathRagdoll(bad, RagdollRig.humanoid(1.8, true, true), 1.8, 0, Vec3.ZERO, Vec3.ZERO);
                        reject(bad::step, "invalid Rapier terrain");
                    }
                }
            }
            System.out.printf(
                    "Rapier f64 x=%.3f firstError=%.10f contact=%d sleep=%d bottom=%.6f%n",
                    x, error, contact, sleep, bottom);
            check(
                    contact > 0 && sleep >= contact && sleep - contact <= 200 && body.pose.sleeping(),
                    "ground and sleep");
            check(Math.abs(bottom) < .02, "rest penetration " + bottom);
            var atRest = body.center();
            floor[0] = false;
            for (int i = 0; i < 12; i++) scene.step();
            check(!body.pose.sleeping() && body.center().y < atRest.y - 1, "support removal");
            body.pose.close();
            check(scene.empty(), "rig leaked");
            System.out.println("Terrain removal, failed-world isolation and rig cleanup verified");
        }
    }

    private static void reject(Runnable action, String expected) {
        try {
            action.run();
            throw new AssertionError("accepted: " + expected);
        } catch (IllegalStateException failure) {
            check(failure.getMessage().contains(expected), failure.toString());
        }
    }

    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }
}
