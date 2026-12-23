package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;

/**
 * 检查布娃娃碰撞形状的接触判定。
 *
 * <p>贴合不算接触：玩家站在遗体上时，横向移动与脱离接触都必须放行，只有加深穿透才阻挡。
 */
public final class RagdollCollisionShapeTest {
    private RagdollCollisionShapeTest() {}

    /** 玩家碰撞箱 0.6×1.8×0.6，参数为箱体中心。 */
    private static AABB player(double x, double y, double z) {
        return new AABB(x - .3, y - .9, z - .3, x + .3, y + .9, z + .3);
    }

    private static void check(double actual, double expected, String message) {
        if (Math.abs(actual - expected) > 1.0e-4) {
            throw new AssertionError(message + " 实际 " + actual + " 期望 " + expected);
        }
    }

    public static void main(String[] args) {
        VoxelShape flat = RagdollCollisionShape.box(new Vec3(0, 2, 0), new Quaternionf(), 3.5, 3.25, 3.5);
        double top = 2 + 3.25 / 2 + .9;
        check(flat.collide(Direction.Axis.X, player(0, top, 0), .2), .2, "平顶贴合时横向移动");
        check(flat.collide(Direction.Axis.X, player(0, top - .02, 0), .2), .2, "平顶浅沉时横向移动");
        check(flat.collide(Direction.Axis.X, player(6, top, 0), .2), .2, "远离时横向移动");
        check(flat.collide(Direction.Axis.Y, player(0, top - .02, 0), -.2), 0.0, "继续压入顶面");
        check(flat.collide(Direction.Axis.Y, player(0, top - .02, 0), .2), .2, "脱离顶面");

        VoxelShape thin = RagdollCollisionShape.box(Vec3.ZERO, new Quaternionf(), 2, 2, .25);
        check(thin.collide(Direction.Axis.Z, player(0, 0, -.425), .9), 0, "从前方贴面穿越薄盒");
        check(thin.collide(Direction.Axis.Z, player(0, 0, .425), -.9), 0, "从后方贴面穿越薄盒");
        check(thin.collide(Direction.Axis.Z, player(0, 0, -.405), 10), 0, "从浅沉位置穿越薄盒");
        check(thin.collide(Direction.Axis.Z, player(0, 0, -.625), .9), .2, "从分离位置接近薄盒");
        check(thin.collide(Direction.Axis.Z, player(0, 0, .625), -.9), -.2, "从反向接近薄盒");
        check(thin.collide(Direction.Axis.Z, player(0, 0, -.425), -.9), -.9, "脱离薄盒");
        check(thin.collide(Direction.Axis.X, player(-1, 0, -.405), 3), 3, "沿薄盒浅沉平移");

        // 倾斜二十度的躯干：沿上坡直接移动被阻挡，抬高一阶后可通行，下坡直接放行。
        Quaternionf tilt = new Quaternionf().rotationZ((float) Math.toRadians(20));
        VoxelShape sloped = RagdollCollisionShape.box(new Vec3(0, 2, 0), tilt, 3.5, 3.25, 3.5);
        double rest = 4.884;
        check(sloped.collide(Direction.Axis.X, player(.4, rest, 0), .2), 0.0, "斜面直接上坡");
        check(sloped.collide(Direction.Axis.X, player(.4, rest, 0), -.2), -.2, "斜面下坡");
        check(sloped.collide(Direction.Axis.X, player(.4, rest, 0), 10), 0, "从斜面上坡穿越躯干");
        check(sloped.collide(Direction.Axis.Z, player(.4, rest, 0), 3), 3, "沿斜面等高线平移");
        check(sloped.collide(Direction.Axis.X, player(.4, rest + .15, 0), .2), .2, "斜面抬阶上坡");

        VoxelShape capsule = RagdollCollisionShape.capsule(new Vec3(0, 2, 0), new Quaternionf(), .5, 2, 0);
        check(capsule.collide(Direction.Axis.X, player(0, 2 + 1 + .5 + .9, 0), .2), .2, "胶囊顶面贴合横向移动");
        check(capsule.collide(Direction.Axis.Y, player(0, 4.4, 0), -.2), 0, "压入胶囊顶面");
        check(capsule.collide(Direction.Axis.Y, player(0, 4.4, 0), .2), .2, "脱离胶囊顶面");
        check(capsule.collide(Direction.Axis.Y, player(0, 4.6, 0), -1), -.2, "从上方接近胶囊");
        check(capsule.collide(Direction.Axis.Z, player(0, 2, -1), 2), .2, "从前方接近胶囊");
        check(capsule.collide(Direction.Axis.Z, player(0, 2, -.8), 2), 0, "从前方贴面穿越胶囊");
        check(capsule.collide(Direction.Axis.Z, player(0, 2, .8), -2), 0, "从后方贴面穿越胶囊");
        check(capsule.collide(Direction.Axis.Z, player(0, 2, .78), -10), 0, "从浅沉位置穿越胶囊");
        check(capsule.collide(Direction.Axis.X, player(0, 2, .78), .2), .2, "沿胶囊浅沉平移");
        check(capsule.collide(Direction.Axis.Z, player(0, 2, .78), .2), .2, "从浅沉位置脱离胶囊");
        System.out.println("RagdollCollisionShapeTest passed");
    }
}
