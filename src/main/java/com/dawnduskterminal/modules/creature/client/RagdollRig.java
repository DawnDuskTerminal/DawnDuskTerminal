package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.modules.creature.entity.RagdollBackend.Kind;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 人形拓扑改编自 Frostfleee 的 TestRagdolls.humanoid，授权见 META-INF/licenses/frostfleee-physics.txt。 */
final class RagdollRig {
    static final class Body {
        final int index;
        final Vec3 bind, half;
        final double mass;
        final Quaterniond local = new Quaterniond(), rotation = new Quaterniond();
        final Vector3d velocity = new Vector3d(), spin = new Vector3d();
        double x, y, z;
        Vec3 position;

        Body(int index, Vec3 bind, Vec3 half, double mass) {
            this.index = index;
            this.bind = bind;
            this.half = half;
            this.mass = mass;
            x = bind.x;
            y = bind.y;
            z = bind.z;
        }
    }

    static final class Joint {
        final Body a, b;
        final Vec3 anchor, axis, reference;
        final boolean hinge;
        double lo, hi, swing1Lo, swing1Hi, swing2Lo, swing2Hi, damping;

        private Joint(Body a, Body b, Vec3 anchor, Vec3 axis, Vec3 reference, boolean hinge) {
            this.a = a;
            this.b = b;
            this.anchor = anchor;
            this.axis = axis;
            this.reference = reference;
            this.hinge = hinge;
        }

        static Joint ball(
                Body a,
                Body b,
                double x,
                double y,
                double z,
                double tx,
                double ty,
                double tz,
                double rx,
                double ry,
                double rz) {
            return new Joint(a, b, new Vec3(x, y, z), new Vec3(tx, ty, tz), new Vec3(rx, ry, rz), false);
        }

        static Joint hinge(Body a, Body b, double x, double y, double z) {
            return new Joint(a, b, new Vec3(x, y, z), new Vec3(1, 0, 0), new Vec3(0, 1, 0), true);
        }

        Joint swing(double min1, double max1, double min2, double max2) {
            swing1Lo = min1;
            swing1Hi = max1;
            swing2Lo = min2;
            swing2Hi = max2;
            return this;
        }

        Joint twist(double min, double max) {
            lo = min;
            hi = max;
            return this;
        }

        Joint damping(double value) {
            damping = value;
            return this;
        }
    }

    final List<Body> parts = new ArrayList<>();
    final List<Joint> joints = new ArrayList<>();
    final Map<String, Integer> names = new HashMap<>();
    private final java.util.Set<Long> embedded = new java.util.HashSet<>();
    final double scale;
    boolean floating, carrier;

    RagdollRig floating() {
        floating = true;
        return this;
    }

    private RagdollRig(double scale) {
        this.scale = scale;
    }

    private Body part(String name, double x, double y, double z, double w, double h, double d, double mass) {
        names.put(name, parts.size());
        Body b = new Body(parts.size(), new Vec3(x, y, z).scale(scale), new Vec3(w, h, d).scale(scale), mass);
        parts.add(b);
        return b;
    }

    /** 绑定姿态下允许互相嵌入的段对，与服务端 {@code RagdollSkeleton#embedded} 的声明一致。 */
    boolean embedded(int a, int b) {
        return embedded.contains(pairKey(a, b));
    }

    private void embed(String a, String... others) {
        int first = names.get(a);
        for (String other : others) {
            embedded.add(pairKey(first, names.get(other)));
        }
    }

    private static long pairKey(int a, int b) {
        return a <= b ? (long) a << 32 | b : (long) b << 32 | a;
    }

    private Joint ball(Body a, Body b, double x, double y, double z, boolean up) {
        Joint joint = Joint.ball(a, b, x * scale, y * scale, z * scale, 0, up ? 1 : -1, 0, 1, 0, 0);
        joints.add(joint);
        return joint;
    }

    static RagdollRig forMob(Mob mob) {
        Kind kind = Kind.of(mob);
        if (kind == null) throw new IllegalArgumentException("Unsupported local mob: " + mob.getType());
        double height = mob.getBbHeight();
        return switch (kind) {
            case GHAST_ELITE, GHAST_FRUITY -> ghast(kind == Kind.GHAST_ELITE, height);
            case GHAYELLIUPITER -> carrier(height);
            case GHASBIGAIL -> drone(height);
            case GHASLIME, GHASLIME_HATCHLING -> slime(mob.getBbWidth(), kind == Kind.GHASLIME_HATCHLING);
            case FOREST_RANGER -> humanoid(height, true, true);
            case GOBLIN_KNIGHT -> goblinKnight();
            case TOWER_GHAST, TEST_GHAST_592 -> humanoid(height, true, true).floating();
            case LIVING_ARMOR, VIRTUAL_IMAGE, ZOMBIE, LOYAL_ZOMBIE -> humanoid(height, false, false);
        };
    }

    /** 服务端将肩部外展角烘焙到胶囊轴中，本地盒体则在初始化关节之后旋转。 */
    static RagdollRig goblinKnight() {
        var skeleton = RagdollSkeleton.GOBLIN_KNIGHT;
        var rig = new RagdollRig(1);
        var torso = skeleton.bone(Segment.TORSO);
        var box = (RagdollSkeleton.Box) torso.shape();
        rig.part("body", torso.x(), torso.y(), torso.z(), box.width() / 2, box.height() / 2, box.depth() / 2, 30);
        for (var link : skeleton.joints()) {
            var bone = skeleton.bone(link.child());
            var capsule = (RagdollSkeleton.Capsule) bone.shape();
            Body parent = rig.parts.get(skeleton.index(link.parent()));
            var anchor = new Vector3d(link.x() - parent.x, link.y() - parent.y, link.z() - parent.z);
            parent.local.transformInverse(anchor);
            anchor.add(parent.bind.x, parent.bind.y, parent.bind.z);
            var center = new Vector3d(bone.x() - link.x(), bone.y() - link.y(), bone.z() - link.z())
                    .rotateZ(-capsule.roll())
                    .add(anchor);
            String name = link.child() == Segment.HEAD ? "head" : bone.bone().toLowerCase(Locale.ROOT);
            double radius = capsule.radius();
            boolean hinge = link.kind() == RagdollSkeleton.JointKind.HINGE;
            double mass = link.child() == Segment.HEAD ? 8 : bone.limb() ? (hinge ? 4 : 5) : (hinge ? 7 : 9);
            Body child =
                    rig.part(name, center.x, center.y, center.z, radius, radius + capsule.length() / 2, radius, mass);
            child.x = bone.x();
            child.y = bone.y();
            child.z = bone.z();
            child.local.rotationZ(capsule.roll());
            if (hinge) {
                rig.joints.add(Joint.hinge(parent, child, anchor.x, anchor.y, anchor.z)
                        .twist(bone.limb() ? -1.55 : 0, bone.limb() ? 0 : 1.55)
                        .damping(3));
            } else if (link.child() == Segment.HEAD) {
                rig.ball(parent, child, anchor.x, anchor.y, anchor.z, true)
                        .swing(-.85, .85, -.52, .52)
                        .twist(-1.2, 1.2)
                        .damping(4);
            } else if (bone.limb()) {
                rig.ball(parent, child, anchor.x, anchor.y, anchor.z, false)
                        .swing(-2.45, 2.45, -2.45, 2.45)
                        .twist(-1, 1)
                        .damping(3);
            } else {
                rig.ball(parent, child, anchor.x, anchor.y, anchor.z, false)
                        .swing(-2.09, .35, -.79, .79)
                        .twist(-.52, .52)
                        .damping(3);
            }
        }
        return rig;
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
                rig.joints.add(Joint.hinge(arm, fore, ax * rig.scale, (shoulder - 2 * ah) * rig.scale, 0)
                        .twist(-1.55, 0)
                        .damping(3));
            }
            Body leg = rig.part(side + "leg", lx, hips - lh, 0, .102, lh, .106, segmented ? 9 : 16);
            rig.ball(torso, leg, lx, hips, 0, false)
                    .swing(-2.09, .35, -.79, .79)
                    .twist(-.52, .52)
                    .damping(3);
            if (segmented) {
                Body shin = rig.part(side + "lowerleg", lx, lh, 0, .091, lh, .094, 7);
                rig.joints.add(Joint.hinge(leg, shin, lx * rig.scale, 2 * lh * rig.scale, 0)
                        .twist(0, 1.55)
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
                    part.local.set(0, 0, Math.sin(angle * .5), Math.cos(angle * .5));
                }
            }
        }
        return rig;
    }

    static RagdollRig slime(double width, boolean hatchling) {
        RagdollRig rig = new RagdollRig(width);
        rig.part("head", 0, .5, 0, .5, .5, .5, hatchling ? 1 : 8 * width * width * width);
        return hatchling ? rig.floating() : rig;
    }

    static RagdollRig carrier(double height) {
        RagdollRig rig = new RagdollRig(height / 7);
        rig.carrier = true;
        Body head = rig.part("head", 0, 3.5, 0, 4, 3.5, 4, 600);
        for (String suffix : List.of("fl", "fr", "bl", "br")) {
            int x = suffix.endsWith("l") ? -1 : 1;
            int z = suffix.startsWith("f") ? -1 : 1;
            rig.segments(head, "arm" + suffix, 3 * x, 0, 3 * z, .5, 6, 56, 44, 44);
        }
        // 主躯干按模型两节合并为一段，与 RagdollSkeleton 一致；四腿根部原本就插在主躯干内。
        Body trunk = rig.part("trunk2", 0, -3.25, 0, 1.75, 3.25, 1.75, 21);
        rig.ball(head, trunk, 0, 0, 0, false)
                .swing(-1.3, 1.3, -1.3, 1.3)
                .twist(-.6, .6)
                .damping(3);
        Body stem = rig.segments(trunk, "trunk3", 0, -3.25, 0, .75, 9, 64);
        rig.segments(stem, "legfl", -1, -3.25, -1, .5, 6, 44, 44, 44, 44);
        rig.segments(stem, "legfr", 1, -3.25, -1, .5, 6, 48, 48, 48, 48);
        rig.segments(stem, "legbl", -1, -3.25, 1, .5, 6, 52, 52, 56, 52);
        rig.segments(stem, "legbr", 1, -3.25, 1, .5, 6, 60, 60, 60, 60);
        rig.segments(stem, "legm", 0, -7.25, 0, .5, 6, 60, 60, 60, 60);
        // 四腿根部与中柱本就在主躯干与外筒的模型体积内，绑定姿态下必然重叠。
        String[] roots = {"legfl", "legfl2", "legfr", "legfr2", "legbl", "legbl2", "legbr", "legbr2"};
        rig.embed("trunk2", "trunk3");
        rig.embed("trunk2", roots);
        rig.embed("trunk3", roots);
        return rig.floating();
    }

    private Body segments(
            Body parent, String base, double x, double y, double z, double radius, double mass, int... lengths) {
        for (int i = 0; i < lengths.length; i++) {
            double half = lengths[i] / 32.0;
            Body part = part(i == 0 ? base : base + (i + 1), x, y - half, z, radius, half, radius, mass);
            ball(parent, part, x, y, z, false)
                    .swing(-1.3, 1.3, -1.3, 1.3)
                    .twist(-.6, .6)
                    .damping(3);
            parent = part;
            y -= 2 * half;
        }
        return parent;
    }

    static RagdollRig drone(double height) {
        RagdollRig rig = new RagdollRig(height / 2.5);
        Body head = rig.part("body", 0, 1.25, 0, 1.25, 1.25, 1.25, 32);
        rig.ribbons(
                head,
                3.75,
                7.75,
                12.5,
                new Vec3(-14.5, 1, -14.5),
                new Vec3(13.5, 1, -13.5),
                new Vec3(-12.5, 1, 6.5),
                new Vec3(12.5, 1, 6.5),
                new Vec3(0, -1.5, 9.5),
                new Vec3(0, -1.5, -15));
        return rig.floating();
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
                rig.chain(head, base, 0, new Vec3(x, 0, z), .92, 3, 3);
            }
        } else {
            rig.ribbons(
                    head,
                    .13 * 16,
                    5.25,
                    7.5,
                    new Vec3(-7.5, 0, -8.5),
                    new Vec3(7.5, 0, -7.5),
                    new Vec3(-8.5, 0, 3.5),
                    new Vec3(8.5, 0, 3.5),
                    new Vec3(0, -1.5, 5.5),
                    new Vec3(0, -1.5, -9));
        }
        return rig.floating();
    }

    // 带状肢体的枢轴和长度按模型像素给出，横轴已经反向，骨骼编号跳过每组的第三个编号。
    private void ribbons(Body head, double radius, double rootLength, double length, Vec3... pivots) {
        for (int i = 0; i < pivots.length; i++) {
            chain(head, "ribbon", 4 * i + 1, pivots[i].scale(1.0 / 16), radius / 16, rootLength / 16, length / 16);
        }
    }

    private void chain(
            Body parent, String base, int first, Vec3 anchor, double w, double rootLength, double childLength) {
        boolean ribbon = first > 0;
        double x = anchor.x, y = anchor.y, z = anchor.z;
        for (int n = 0; n < 3; n++) {
            double length = n == 0 ? rootLength : childLength;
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

    private Vec3 origin;
    private final Quaterniond facing = new Quaterniond();

    // 绑定姿态包含模型的肩部外展角。Body.bind 仅用于建立关节，不能直接用作世界姿态。
    boolean restoreBind() {
        boolean changed = false;
        for (Body b : parts) {
            Vector3d p = facing.transform(new Vector3d(b.x, b.y, b.z));
            Vec3 position = origin.add(p.x, p.y, p.z);
            Quaterniond rotation = facing.mul(b.local, new Quaterniond());
            changed |= !position.equals(b.position) || !rotation.equals(b.rotation);
            b.position = position;
            b.rotation.set(rotation);
        }
        return changed;
    }

    void spawn(Vec3 origin, Vec3 velocity, float yaw) {
        this.origin = origin;
        Quaterniond q = facing.rotationY(Math.toRadians(180 - yaw));
        restoreBind();
        Vec3 away = velocity.horizontalDistanceSqr() > .0001
                ? new Vec3(velocity.x, 0, velocity.z).normalize()
                : Vec3.directionFromRotation(0, yaw + 24);
        double spin = floating
                ? Math.min(.9, .35 + velocity.horizontalDistance())
                : Math.min(6, 2.6 + velocity.horizontalDistance() * 4);
        for (Body b : parts) {
            b.velocity.set(20 * velocity.x, 20 * velocity.y, 20 * velocity.z);
            b.spin.set(away.z * spin, 0, -away.x * spin);
        }
        // 上下部位受到等大反向冲量，提供翻倒力矩且不改变质心的击退速度。
        if (!floating && names.containsKey("leftleg")) {
            Body torso = parts.getFirst();
            double impulse = 26 * scale;
            torso.velocity.add(away.x * impulse * (1 / torso.mass), 0, away.z * impulse * (1 / torso.mass));
            for (String side : List.of("left", "right")) {
                Body arm = parts.get(names.get(side + "arm"));
                Vector3d roll = q.transform(new Vector3d(0, 0, side.equals("left") ? -4 : 4));
                arm.spin.add(roll);
                Vector3d outward = q.transform(new Vector3d(side.equals("left") ? -1.9 : 1.9, 0, 0));
                Body hand = parts.get(names.getOrDefault(side + "forearm", names.get(side + "arm")));
                hand.velocity.add(outward);
                Body foot = parts.get(names.getOrDefault(side + "lowerleg", names.get(side + "leg")));
                foot.velocity.add(
                        -away.x * impulse * .5 * (1 / foot.mass), 0, -away.z * impulse * .5 * (1 / foot.mass));
            }
        }
    }
}
