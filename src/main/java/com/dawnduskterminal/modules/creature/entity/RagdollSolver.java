package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.List;

/** 一个世界的同步求解边界。位置以格为单位，时间以秒为单位，旋转不含碰撞形状的局部偏置。 */
public interface RagdollSolver extends RagdollScene {
    /** 服务端每次推进一个 1/60 秒的子步。 */
    void step();

    Rig create(RagdollSkeleton skeleton, Vec3 center, Quaternionf facing, Vec3 velocity, Vec3 spin);

    /** 返回移除此地形盒的操作。增加或移除支撑时唤醒附近的刚体。 */
    Runnable terrain(AABB box);

    /** 法向由查询盒指向分段，速度为分段在接触点的世界速度。 */
    record Contact(Rig rig, int part, Vec3 point, Vec3 normal, Vec3 velocity) {}

    List<Contact> contacts(AABB box);

    /** 接触法向由当前尸体指向障碍物。另一具尸体与地形盒恰有一项非空。 */
    record Obstacle(Rig other, AABB terrain, Vec3 normal, double depth) {}

    interface Rig extends Pose {
        void place(int index, Vec3 center, Quaternionf rotation);

        /**
         * 保存地形逃逸试探前的完整刚体状态。不支持快照的求解器返回 null，由调用方按原方式恢复位置。
         */
        default Object snapshot() {
            return null;
        }

        /**
         * 恢复由 snapshot 返回的状态，并丢弃与变化后地形不符的接触缓存。
         */
        default void restore(Object state) {}

        /** 在分段质心施加有限冲量，追随目标速度。 */
        void pull(int index, Vec3 desired, double maxDelta);

        /** 分段当前的线速度，单位为格每秒；不支持速度查询的求解器返回零。 */
        default Vec3 velocity(int index) {
            return Vec3.ZERO;
        }

        /** 设置该刚体全部分段的接触摩擦系数；默认实现不改变任何状态。 */
        default void setFriction(double friction) {}

        void addVelocity(int index, Vec3 linear, Vec3 angular);

        default void push(Contact contact, double speed) {
            push(contact, speed, 1);
        }

        void push(Contact contact, double speed, double share);

        void wake();

        void load(Contact contact, double weight);

        boolean clearPlacement();

        boolean canRestore();

        double overlap(boolean corpses);

        default boolean hasCorpseContact() {
            return overlap(true) > 0;
        }

        List<Obstacle> obstacles();

        AABB bounds();
    }
}
