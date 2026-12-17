package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.frostfleee.physics.Body;
import com.dawnduskterminal.frostfleee.physics.Island;
import com.dawnduskterminal.frostfleee.physics.Joint;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 人形拓扑改编自 Frostfleee 的 TestRagdolls.humanoid，授权见 META-INF/licenses/frostfleee-physics.txt。 */
final class RagdollRig {
    final List<Body> parts = new ArrayList<>();
    final List<Joint> joints = new ArrayList<>();
    final Map<String, Integer> names = new HashMap<>();
    final double scale;

    boolean floating;

    RagdollRig floating() {
        floating = true;
        for (Body part : parts) {
            part.gravityScale = .09;
            part.linearDrag = .9;
            part.angularDrag = 1.4;
        }
        return this;
    }

    private RagdollRig(double scale) {
        this.scale = scale;
    }

    private Body part(String name, double x, double y, double z, double w, double h, double d, double mass) {
        names.put(name, parts.size());
        Body b = new Body().box(w * scale, h * scale, d * scale, mass).position(x * scale, y * scale, z * scale);
        parts.add(b);
        return b;
    }

    private Joint ball(Body a, Body b, double x, double y, double z, boolean up) {
        Joint joint = Joint.ball(a, b, x * scale, y * scale, z * scale, 0, up ? 1 : -1, 0, 1, 0, 0);
        joints.add(joint);
        return joint;
    }

    static RagdollRig humanoid(double height, boolean ranger, boolean segmented) {
        RagdollRig rig = new RagdollRig(height / 1.8);
        // 游侠以模型枢轴乘 0.7/16 换算，其他人形采用原版人形比例。
        double hips = ranger ? .902 : .675, neck = ranger ? 1.488 : 1.35, shoulder = ranger ? 1.438 : 1.24;
        Body torso = rig.part("body", 0, (hips + neck) / 2, 0, ranger ? .145 : .221, (neck - hips) / 2, .118, 30);
        Body head = rig.part("head", 0, neck + .18, 0, .202, .18, .195, 8);
        rig.ball(torso, head, 0, neck, 0, true)
                .swing(-.85, .85, -.52, .52)
                .twist(-1.2, 1.2)
                .damping(4);
        for (int s : new int[] {-1, 1}) {
            String side = s < 0 ? "left" : "right";
            double ax = s * (ranger ? .146 : .327), lx = s * (ranger ? .129 : .112);
            double armLength = ranger ? .56 : .65;
            double ah = armLength / (segmented ? 4 : 2), lh = hips / (segmented ? 4 : 2);
            Body arm = rig.part(side + "arm", ax, shoulder - ah, 0, .083, ah, .085, segmented ? 5 : 9);
            rig.ball(torso, arm, ax, shoulder, 0, false)
                    .swing(-2.45, 2.45, -2.45, 2.45)
                    .twist(-1, 1)
                    .damping(3);
            if (segmented) {
                Body fore = rig.part(side + "forearm", ax, shoulder - 3 * ah, 0, .078, ah, .078, 4);
                rig.joints.add(Joint.hinge(arm, fore, ax * rig.scale, (shoulder - 2 * ah) * rig.scale, 0, 1, 0, 0)
                        .limits(-1.55, 0)
                        .damping(3));
            }
            Body leg = rig.part(side + "leg", lx, hips - lh, 0, .102, lh, .106, segmented ? 9 : 16);
            rig.ball(torso, leg, lx, hips, 0, false)
                    .swing(-2.09, .35, -.79, .79)
                    .twist(-.52, .52)
                    .damping(3);
            if (segmented) {
                Body shin = rig.part(side + "lowerleg", lx, lh, 0, .091, lh, .094, 7);
                rig.joints.add(Joint.hinge(leg, shin, lx * rig.scale, 2 * lh * rig.scale, 0, 1, 0, 0)
                        .limits(0, 1.55)
                        .damping(3));
            }
        }
        if (ranger) {
            // 模型双臂各向外展开 20 度，子段绕同一肩部枢轴旋转。
            for (int side : new int[] {-1, 1}) {
                String prefix = side < 0 ? "left" : "right";
                double angle = Math.toRadians(side * 20);
                for (String suffix : List.of("arm", "forearm")) {
                    Body part = rig.parts.get(rig.names.get(prefix + suffix));
                    double dy = part.y - shoulder * rig.scale;
                    part.x -= Math.sin(angle) * dy;
                    part.y = shoulder * rig.scale + Math.cos(angle) * dy;
                    part.rotation(0, 0, Math.sin(angle * .5), Math.cos(angle * .5));
                }
            }
        }
        return rig;
    }

    boolean ring;

    static RagdollRig string(boolean large, double size) {
        RagdollRig rig = new RagdollRig(size);
        rig.ring = true;
        int count = large ? 12 : 8;
        double radius = large ? 2.5 : 1;
        double half = large ? .25 : .125;
        for (int i = 0; i < count; i++) {
            double a = i * Math.PI * 2 / count;
            rig.part(
                    "segiment" + (i + 1),
                    radius * Math.sin(a),
                    radius + half + radius * Math.cos(a),
                    0,
                    half,
                    half,
                    half,
                    1);
        }
        for (int i = 0; i < count; i++) {
            Body a = rig.parts.get(i), b = rig.parts.get((i + 1) % count);
            double x = (b.x - a.x), y = (b.y - a.y), length = Math.hypot(x, y);
            rig.joints.add(Joint.ball(a, b, (a.x + b.x) / 2, (a.y + b.y) / 2, 0, x / length, y / length, 0, 0, 0, 1)
                    .swing(-.62, .62, -.62, .62)
                    .twist(-.4, .4)
                    .damping(2));
        }
        return rig;
    }

    static RagdollRig carrier(double height) {
        RagdollRig rig = new RagdollRig(height / 7);
        Body head = rig.part("head", 0, 3.5, 0, 4, 3.5, 4, 600);
        for (String suffix : List.of("fl", "fr", "bl", "br")) {
            int x = suffix.endsWith("l") ? -1 : 1;
            int z = suffix.startsWith("f") ? -1 : 1;
            rig.segments(head, "arm" + suffix, 3 * x, 0, 3 * z, .5, 56, 44, 44);
        }
        Body trunk = rig.segments(head, "trunk2", 0, 0, 0, 1.75, 52);
        Body stem = rig.segments(trunk, "trunk3", 0, -3.25, 0, .75, 64);
        rig.segments(stem, "legfl", -1, -3.25, -1, .5, 44, 44, 44, 44);
        rig.segments(stem, "legfr", 1, -3.25, -1, .5, 48, 48, 48, 48);
        rig.segments(stem, "legbl", -1, -3.25, 1, .5, 52, 52, 56, 52);
        rig.segments(stem, "legbr", 1, -3.25, 1, .5, 60, 60, 60, 60);
        rig.segments(stem, "legm", 0, -7.25, 0, .5, 60, 60, 60, 60);
        return rig.floating();
    }

    private Body segments(Body parent, String base, double x, double y, double z, double radius, int... lengths) {
        for (int i = 0; i < lengths.length; i++) {
            double half = lengths[i] / 32.0;
            Body part = part(i == 0 ? base : base + (i + 1), x, y - half, z, radius, half, radius, 12 * radius);
            ball(parent, part, x, y, z, false)
                    .swing(-1.3, 1.3, -1.3, 1.3)
                    .twist(-.6, .6)
                    .damping(3);
            parent = part;
            y -= 2 * half;
        }
        return parent;
    }

    static RagdollRig ghast(boolean elite, double height) {
        RagdollRig rig = new RagdollRig(height / (elite ? 8 : 1.5));
        double h = elite ? 4 : .75;
        Body head = rig.part("body", 0, h, 0, h, h, h, elite ? 600 : 32);
        if (elite) {
            for (int side : new int[] {-1, 1}) {
                Body parent = head;
                for (int n = 0; n < 3; n++) {
                    double x = side * (4 + 2.5 * n);
                    Body child = rig.part(
                            (side < 0 ? "left" : "right") + "tentacle" + (n == 0 ? "" : n + 1),
                            x + side * 1.25,
                            3,
                            0,
                            1.24,
                            .95,
                            .95,
                            15);
                    rig.joints.add(Joint.ball(parent, child, x * rig.scale, 3 * rig.scale, 0, side, 0, 0, 0, 1, 0)
                            .swing(-1.3, 1.3, -1.3, 1.3)
                            .twist(-.6, .6)
                            .damping(4));
                    parent = child;
                }
            }
            for (String base : List.of("legm", "legfl", "legfr", "legbl", "legbr")) {
                double x = base.endsWith("l") ? -2.25 : base.endsWith("r") ? 2.25 : 0;
                double z = base.contains("f") ? -2.25 : base.contains("b") ? 2.25 : 0;
                rig.chain(head, x, z, 0, base, 0);
            }
        } else {
            rig.chain(head, -7.5 / 16, -8.5 / 16, 0, "ribbon", 1);
            rig.chain(head, 7.5 / 16, -7.5 / 16, 0, "ribbon", 5);
            rig.chain(head, -8.5 / 16, 3.5 / 16, 0, "ribbon", 9);
            rig.chain(head, 8.5 / 16, 3.5 / 16, 0, "ribbon", 13);
            rig.chain(head, 0, 5.5 / 16, -1.5 / 16, "ribbon", 17);
            rig.chain(head, 0, -9.0 / 16, -1.5 / 16, "ribbon", 21);
        }
        return rig.floating();
    }

    private void chain(Body parent, double x, double z, double y, String base, int first) {
        boolean ribbon = first > 0;
        for (int n = 0; n < 3; n++) {
            double length = ribbon ? (n == 0 ? 5.25 : 7.5) / 16 : 3;
            double w = ribbon ? .13 : .92;
            String name = ribbon ? base + (first + (n == 2 ? 3 : n)) : base + (n == 0 ? "" : n + 1);
            Body part = part(name, x, y - length / 2, z, w, length / 2, w, ribbon ? .3 : 12);
            ball(parent, part, x, y, z, false)
                    .swing(-1.4, 1.4, -1.4, 1.4)
                    .twist(-.6, .6)
                    .damping(2);
            parent = part;
            y -= length;
        }
    }

    Island spawn(Vec3 origin, Vec3 velocity, float yaw) {
        Island island = new Island(parts.toArray(Body[]::new), joints.toArray(Joint[]::new));
        island.ignoreOverlaps();
        Quaterniond q = new Quaterniond().rotationY(Math.toRadians(180 - yaw));
        Vec3 away = velocity.horizontalDistanceSqr() > .0001
                ? new Vec3(velocity.x, 0, velocity.z).normalize()
                : Vec3.directionFromRotation(0, yaw + 24);
        double spin = floating
                ? Math.min(.9, .35 + velocity.horizontalDistance())
                : Math.min(6, 2.6 + velocity.horizontalDistance() * 4);
        for (Body b : parts) {
            Vector3d p = q.transform(new Vector3d(b.x, b.y, b.z));
            Quaterniond initial = q.mul(new Quaterniond(b.qx, b.qy, b.qz, b.qw), new Quaterniond());
            b.position(origin.x + p.x, origin.y + p.y, origin.z + p.z)
                    .rotation(initial.x, initial.y, initial.z, initial.w)
                    .velocity(20 * velocity.x, 20 * velocity.y, 20 * velocity.z)
                    .spin(away.z * spin, 0, -away.x * spin);
        }
        // 上下部位受到等大反向冲量，提供翻倒力矩且不改变质心的击退速度。
        if (!floating && names.containsKey("leftleg")) {
            Body torso = parts.getFirst();
            double impulse = 26 * scale;
            torso.applyImpulse(away.x * impulse, 0, away.z * impulse, torso.x, torso.y, torso.z);
            for (String side : List.of("left", "right")) {
                Body arm = parts.get(names.get(side + "arm"));
                Vector3d roll = q.transform(new Vector3d(0, 0, side.equals("left") ? -4 : 4));
                arm.wx += roll.x;
                arm.wz += roll.z;
                Vector3d outward = q.transform(new Vector3d(side.equals("left") ? -1.9 : 1.9, 0, 0));
                Body hand = parts.get(names.getOrDefault(side + "forearm", names.get(side + "arm")));
                hand.vx += outward.x;
                hand.vz += outward.z;
                Body foot = parts.get(names.getOrDefault(side + "lowerleg", names.get(side + "leg")));
                foot.applyImpulse(-away.x * impulse * .5, 0, -away.z * impulse * .5, foot.x, foot.y, foot.z);
            }
        }
        return island;
    }
}
