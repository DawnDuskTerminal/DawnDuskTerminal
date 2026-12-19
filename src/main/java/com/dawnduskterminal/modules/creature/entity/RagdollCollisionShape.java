package com.dawnduskterminal.modules.creature.entity;

import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

/**
 * 把一段布娃娃碰撞形状（定向盒或胶囊）接到原版移动碰撞接口上。
 *
 * <p>原版只理解轴对齐体素；本类保留形状的真实朝向，并只覆盖 {@link #collide} 与
 * {@link #getCoords}，因此实体移动和台阶判定走真实形状，而不是整具包围盒。
 * 胶囊沿轴线离散为球列，球面间距按半径控制，近似误差小于 2 厘米。
 */
public final class RagdollCollisionShape extends VoxelShape {
    private static final double EPS = 1.0e-7;

    private final Vec3 min;
    private final Vec3 max;
    private final OrientedBox box;
    private final Sphere[] spheres;

    private record OrientedBox(Vec3 center, Vector3f[] axes, double[] half) {}

    private record Sphere(Vec3 center, double radius) {}

    private RagdollCollisionShape(Vec3 min, Vec3 max, OrientedBox box, Sphere[] spheres) {
        super(BitSetDiscreteVoxelShape.withFilledBounds(1, 1, 1, 0, 0, 0, 1, 1, 1));
        this.min = min;
        this.max = max;
        this.box = box;
        this.spheres = spheres;
    }

    public static VoxelShape box(Vec3 center, Quaternionfc rotation, double width, double height, double depth) {
        Vector3f[] axes = axes(rotation, 0);
        double[] half = {width / 2, height / 2, depth / 2};
        Vec3[] corners = corners(center, axes, half);
        AABB bounds = enclosing(corners);
        return new RagdollCollisionShape(
                bounds.getMinPosition(), bounds.getMaxPosition(), new OrientedBox(center, axes, half), null);
    }

    public static VoxelShape capsule(Vec3 center, Quaternionfc rotation, double radius, double length, double roll) {
        Vector3f axis =
                new Vector3f(0, 1, 0).rotateZ((float) roll).rotate(rotation).normalize();
        Vec3 direction = new Vec3(axis.x(), axis.y(), axis.z());
        Vec3 first = center.add(direction.scale(-length / 2));
        Vec3 second = center.add(direction.scale(length / 2));
        int count = Math.clamp((int) Math.ceil(length / Math.max(0.04, radius * 0.35)) + 1, 3, 9);
        Sphere[] spheres = new Sphere[count];
        for (int i = 0; i < count; i++) {
            double t = count == 1 ? 0.5 : (double) i / (count - 1);
            spheres[i] = new Sphere(first.lerp(second, t), radius);
        }
        double minX = Math.min(first.x, second.x) - radius;
        double minY = Math.min(first.y, second.y) - radius;
        double minZ = Math.min(first.z, second.z) - radius;
        double maxX = Math.max(first.x, second.x) + radius;
        double maxY = Math.max(first.y, second.y) + radius;
        double maxZ = Math.max(first.z, second.z) + radius;
        return new RagdollCollisionShape(new Vec3(minX, minY, minZ), new Vec3(maxX, maxY, maxZ), null, spheres);
    }

    public AABB bounds() {
        return new AABB(min.x, min.y, min.z, max.x, max.y, max.z);
    }

    private static Vector3f[] axes(Quaternionfc rotation, float roll) {
        return new Vector3f[] {
            new Vector3f(1, 0, 0).rotateZ(roll).rotate(rotation).normalize(),
            new Vector3f(0, 1, 0).rotateZ(roll).rotate(rotation).normalize(),
            new Vector3f(0, 0, 1).rotateZ(roll).rotate(rotation).normalize()
        };
    }

    private static Vec3[] corners(Vec3 center, Vector3f[] axes, double[] half) {
        Vec3[] corners = new Vec3[8];
        int index = 0;
        for (int sx : new int[] {-1, 1}) {
            for (int sy : new int[] {-1, 1}) {
                for (int sz : new int[] {-1, 1}) {
                    double x = sx * half[0], y = sy * half[1], z = sz * half[2];
                    corners[index++] = center.add(
                            axes[0].x() * x + axes[1].x() * y + axes[2].x() * z,
                            axes[0].y() * x + axes[1].y() * y + axes[2].y() * z,
                            axes[0].z() * x + axes[1].z() * y + axes[2].z() * z);
                }
            }
        }
        return corners;
    }

    private static AABB enclosing(Vec3[] points) {
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        for (Vec3 point : points) {
            minX = Math.min(minX, point.x);
            minY = Math.min(minY, point.y);
            minZ = Math.min(minZ, point.z);
            maxX = Math.max(maxX, point.x);
            maxY = Math.max(maxY, point.y);
            maxZ = Math.max(maxZ, point.z);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    @Override
    public DoubleList getCoords(Direction.Axis axis) {
        double low = switch (axis) {
            case X -> min.x;
            case Y -> min.y;
            case Z -> min.z;
        };
        double high = switch (axis) {
            case X -> max.x;
            case Y -> max.y;
            case Z -> max.z;
        };
        return DoubleArrayList.wrap(new double[] {low, high});
    }

    @Override
    public double collide(Direction.Axis axis, AABB box, double distance) {
        if (Math.abs(distance) < EPS) {
            return 0.0;
        }
        double allowed = distance;
        if (this.box != null) {
            allowed = closer(allowed, collideOrientedBox(this.box, box, axis, distance));
        }
        if (spheres != null) {
            for (Sphere sphere : spheres) {
                allowed = closer(allowed, collideSphere(sphere, box, axis, distance));
                if (Math.abs(allowed) < EPS) return 0.0;
            }
        }
        return allowed;
    }

    private static double closer(double current, double candidate) {
        return Math.abs(candidate) < Math.abs(current) ? candidate : current;
    }

    private static double[] center(AABB box) {
        return new double[] {box.getCenter().x, box.getCenter().y, box.getCenter().z};
    }

    private static double[] half(AABB box) {
        return new double[] {box.getXsize() / 2, box.getYsize() / 2, box.getZsize() / 2};
    }

    private static int axisIndex(Direction.Axis axis) {
        return axis == Direction.Axis.X ? 0 : axis == Direction.Axis.Y ? 1 : 2;
    }

    private static double collideOrientedBox(OrientedBox shape, AABB box, Direction.Axis axis, double distance) {
        double[] c0 = center(box);
        double[] e = half(box);
        double[] cB = {shape.center.x, shape.center.y, shape.center.z};
        double[][] axes = new double[15][];
        int count = 0;
        for (int i = 0; i < 3; i++) {
            double[] world = new double[3];
            world[i] = 1;
            axes[count++] = world;
        }
        for (Vector3f axisVector : shape.axes) {
            axes[count++] = new double[] {axisVector.x(), axisVector.y(), axisVector.z()};
        }
        for (int i = 0; i < 3; i++) {
            for (Vector3f axisVector : shape.axes) {
                double[] world = axes[i];
                double ux = axisVector.x(), uy = axisVector.y(), uz = axisVector.z();
                double[] cross = {
                    world[1] * uz - world[2] * uy, world[2] * ux - world[0] * uz, world[0] * uy - world[1] * ux
                };
                double length = Math.sqrt(cross[0] * cross[0] + cross[1] * cross[1] + cross[2] * cross[2]);
                if (length > 1.0e-9) {
                    cross[0] /= length;
                    cross[1] /= length;
                    cross[2] /= length;
                    axes[count++] = cross;
                }
            }
        }
        int moveAxis = axisIndex(axis);
        double lo = Double.NEGATIVE_INFINITY;
        double hi = Double.POSITIVE_INFINITY;
        double[] u0 = {shape.axes[0].x(), shape.axes[0].y(), shape.axes[0].z()};
        double[] u1 = {shape.axes[1].x(), shape.axes[1].y(), shape.axes[1].z()};
        double[] u2 = {shape.axes[2].x(), shape.axes[2].y(), shape.axes[2].z()};
        for (int index = 0; index < count; index++) {
            double[] n = axes[index];
            double rA = Math.abs(n[0]) * e[0] + Math.abs(n[1]) * e[1] + Math.abs(n[2]) * e[2];
            double rB = Math.abs(dot(n, u0)) * shape.half[0]
                    + Math.abs(dot(n, u1)) * shape.half[1]
                    + Math.abs(dot(n, u2)) * shape.half[2];
            double radius = rA + rB;
            double d0 = n[0] * (c0[0] - cB[0]) + n[1] * (c0[1] - cB[1]) + n[2] * (c0[2] - cB[2]);
            double k = n[moveAxis] * distance;
            if (Math.abs(k) < 1.0e-12) {
                if (Math.abs(d0) >= radius - EPS) {
                    return distance;
                }
            } else {
                double t1 = (-radius - d0) / k;
                double t2 = (radius - d0) / k;
                lo = Math.max(lo, Math.min(t1, t2));
                hi = Math.min(hi, Math.max(t1, t2));
                if (lo > hi + EPS) {
                    return distance;
                }
            }
        }
        return clipInterval(lo, hi, distance, c0, cB, moveAxis);
    }

    private static double collideSphere(Sphere sphere, AABB box, Direction.Axis axis, double distance) {
        double[] c0 = center(box);
        double[] e = half(box);
        double[] cS = {sphere.center.x, sphere.center.y, sphere.center.z};
        int moveAxis = axisIndex(axis);
        double perpendicular = 0;
        for (int i = 0; i < 3; i++) {
            if (i == moveAxis) continue;
            double gap = Math.max(0, Math.abs(cS[i] - c0[i]) - e[i]);
            perpendicular += gap * gap;
        }
        double radius = sphere.radius;
        if (perpendicular >= radius * radius) {
            return distance;
        }
        double slice = Math.sqrt(radius * radius - perpendicular);
        double limit = e[moveAxis] + slice;
        double low = cS[moveAxis] - limit;
        double high = cS[moveAxis] + limit;
        double t1 = (low - c0[moveAxis]) / distance;
        double t2 = (high - c0[moveAxis]) / distance;
        double lo = Math.min(t1, t2);
        double hi = Math.max(t1, t2);
        double[] centerDifference = new double[3];
        centerDifference[moveAxis] = c0[moveAxis] - cS[moveAxis];
        return clipInterval(lo, hi, distance, c0, cS, moveAxis);
    }

    private static double clipInterval(
            double lo, double hi, double distance, double[] c0, double[] target, int moveAxis) {
        if (hi < -EPS) {
            return distance;
        }
        if (lo > 1.0 + EPS) {
            return distance;
        }
        if (hi <= EPS) {
            return distance;
        }
        if (lo > EPS) {
            return distance * Math.min(1.0, lo);
        }
        if (lo < -EPS) {
            double separation = (c0[moveAxis] - target[moveAxis]) * distance;
            if (separation > 0 && hi <= 1.0 + EPS) {
                return distance;
            }
        }
        return 0.0;
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }
}
