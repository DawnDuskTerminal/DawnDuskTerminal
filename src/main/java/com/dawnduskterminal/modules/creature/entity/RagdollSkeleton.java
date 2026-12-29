package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.content.GoblinKnight;
import com.dawnduskterminal.modules.creature.content.TestGhast592;
import com.dawnduskterminal.modules.creature.content.TowerGhast;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.ysm.GoblinKnightYsm;
import net.minecraft.world.entity.monster.Slime;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 一种布娃娃体型的骨架：每段的锚点、碰撞形状与质量，以及段之间的关节。
 *
 * <p>段数由本表决定，不再固定为十段：同步、求解、渲染与到期移除都按骨架给出的段数遍历。
 * 新增体型即新增一张常量表，不复制物理求解；不同体型的尸体在同一空间内互碰，走的是同一套代码。
 *
 * <p>锚点取该体型站立姿势下的段中心，单位为格，纵向以脚底为 0。
 * 数值必须与 {@code client/} 下对应渲染模型的骨点对齐，否则布娃娃的段与画出来的部件会错位。
 */
public final class RagdollSkeleton {
    public static final double FLOATING_GRAVITY_SCALE = .5;
    public static final double FLOATING_LINEAR_DRAG = .9;
    public static final double FLOATING_ANGULAR_DRAG = 1.4;

    /** 玩家拖动或推挤时承担有效负载的质量容量，单位为千克。 */
    public static final double LOAD_CAPACITY = 20.0;

    /** 玩家推挤时的速度系数下限，避免被大型遗体粘死。 */
    public static final double PUSH_FACTOR_FLOOR = 0.35;

    /** 其余段质量折算进有效负载的比例。 */
    private static final double OTHER_SEGMENT_SHARE = 0.35;

    private static final double FLOATING_DENSITY = 0.01;
    private static final double SOLID_DENSITY = 1.0;

    /** 单段的碰撞形状与质量。躯干用盒，四肢与头用胶囊。 */
    public sealed interface Shape permits Box, Capsule {
        double mass();
    }

    /** 盒：质量为整段总质量，三个尺寸为全长，不是半长。 */
    public record Box(double mass, double width, double height, double depth) implements Shape {}

    /**
     * 胶囊：质量为整段总质量，{@code length} 为两端球心之间的距离，
     * 因此整段长度为 {@code length + 2 * radius}；{@code roll} 为绕纵轴的预置角。
     */
    public record Capsule(double mass, double radius, double length, double roll) implements Shape {}

    /**
     * 一段：所属部位、在对应模型里的骨名、站立姿势下的中心与形状。
     *
     * <p>{@code limb} 为真的段是自躯干伸出的摆动肢：贴地时允许沿切向微滑，所属关节限制相对角速度。
     */
    public record Bone(Segment segment, String bone, float x, float y, float z, Shape shape, boolean limb) {}

    public enum JointKind {
        /** 单轴铰链，两端限位分别取 {@code limit1} 与 {@code limit2}。 */
        HINGE,
        /** 万向节，第一轴限位取 ±{@code limit1}，第二轴限位取 ±{@code limit2}。 */
        UNIVERSAL,
        /** 下垂分段绕纵轴扭转，两个横向摆动轴共用限位。 */
        BALL
    }

    /** 万向节的两个轴，取站立姿势下的世界坐标，实现时按尸体朝向旋转。两轴必须互相垂直。 */
    public enum JointAxes {
        /** 沿 X 再沿 Y，用于沿 Y 下垂的人形肢体。 */
        X_THEN_Y(1, 0, 0, 0, 1, 0),
        /** 沿 X 再沿 Z，用于竖直肢体的前后与左右摆动。 */
        X_THEN_Z(1, 0, 0, 0, 0, 1),
        /** 沿 Y 再沿 Z，用于沿 X 伸出的触手：先水平摆动，再上下摆动。 */
        Y_THEN_Z(0, 1, 0, 0, 0, 1),
        /** 沿 Z 再沿 Y：触手先上下摆动，再水平摆动。 */
        Z_THEN_Y(0, 0, 1, 0, 1, 0);
        final float firstX, firstY, firstZ, secondX, secondY, secondZ;

        JointAxes(float firstX, float firstY, float firstZ, float secondX, float secondY, float secondZ) {
            this.firstX = firstX;
            this.firstY = firstY;
            this.firstZ = firstZ;
            this.secondX = secondX;
            this.secondY = secondY;
            this.secondZ = secondZ;
        }
    }

    /** 关节：锚点取站立姿势下的关节位置，单位为格。 */
    public record Joint(
            Segment parent,
            Segment child,
            float x,
            float y,
            float z,
            JointKind kind,
            JointAxes axes,
            double limit1,
            double limit2) {}

    /** 骨架提供线性阻尼与角阻尼参数，具体用途由求解器决定。 */
    public record Damping(double linear, double angular) {}

    /** 每刻收集地形的窗口：以根为中心的水平半径与上下格数。 */
    public record TerrainWindow(int radius, int below, int above) {}

    private static final Damping NO_DAMPING = new Damping(0, 0);

    private static final Damping GHAST_DAMPING = new Damping(0, 4.0);

    private static final Damping FRUITY_DAMPING = new Damping(2.0, 20.0);

    /** 森林游侠：十段骨架，数值与 P0-A 起沿用的实现逐项相同。 */
    public static final RagdollSkeleton FOREST_RANGER = new RagdollSkeleton(
            "forest_ranger",
            new TerrainWindow(2, 3, 2),
            new TerrainWindow(2, 1, 3),
            NO_DAMPING,
            true,
            false,
            List.of(
                    new Bone(Segment.TORSO, "", 0, 1.17F, 0, new Box(4.0, 0.37, 0.55, 0.27), false),
                    new Bone(Segment.HEAD, "AllHead", 0, 1.69F, 0, new Capsule(0.8, 0.14, 0.11, 0), false),
                    new Bone(
                            Segment.LEFT_ARM, "LeftArm", -0.215F, 1.30F, 0, new Capsule(0.6, 0.075, 0.16, -0.35), true),
                    new Bone(
                            Segment.LEFT_FOREARM,
                            "LeftForeArm",
                            -0.32F,
                            1.02F,
                            0,
                            new Capsule(0.45, 0.065, 0.16, -0.35),
                            true),
                    new Bone(
                            Segment.RIGHT_ARM, "RightArm", 0.215F, 1.30F, 0, new Capsule(0.6, 0.075, 0.16, 0.35), true),
                    new Bone(
                            Segment.RIGHT_FOREARM,
                            "RightForeArm",
                            0.32F,
                            1.02F,
                            0,
                            new Capsule(0.45, 0.065, 0.16, 0.35),
                            true),
                    new Bone(Segment.LEFT_THIGH, "LeftLeg", -0.127F, 0.67F, 0, new Capsule(1.1, 0.087, 0.28, 0), false),
                    new Bone(
                            Segment.LEFT_SHIN,
                            "LeftLowerLeg",
                            -0.12F,
                            0.22F,
                            0,
                            new Capsule(0.8, 0.075, 0.28, 0),
                            false),
                    new Bone(
                            Segment.RIGHT_THIGH, "RightLeg", 0.127F, 0.67F, 0, new Capsule(1.1, 0.087, 0.28, 0), false),
                    new Bone(
                            Segment.RIGHT_SHIN,
                            "RightLowerLeg",
                            0.12F,
                            0.22F,
                            0,
                            new Capsule(0.8, 0.075, 0.28, 0),
                            false)),
            List.of(
                    new Joint(
                            Segment.TORSO,
                            Segment.HEAD,
                            0,
                            1.49F,
                            0,
                            JointKind.UNIVERSAL,
                            JointAxes.X_THEN_Y,
                            0.85,
                            0.45),
                    new Joint(
                            Segment.TORSO,
                            Segment.LEFT_ARM,
                            -0.15F,
                            1.44F,
                            0,
                            JointKind.UNIVERSAL,
                            JointAxes.X_THEN_Y,
                            0.85,
                            0.45),
                    new Joint(
                            Segment.TORSO,
                            Segment.RIGHT_ARM,
                            0.15F,
                            1.44F,
                            0,
                            JointKind.UNIVERSAL,
                            JointAxes.X_THEN_Y,
                            0.85,
                            0.45),
                    new Joint(
                            Segment.LEFT_ARM,
                            Segment.LEFT_FOREARM,
                            -0.26F,
                            1.17F,
                            0,
                            JointKind.HINGE,
                            JointAxes.X_THEN_Y,
                            -1.7,
                            0.08),
                    new Joint(
                            Segment.RIGHT_ARM,
                            Segment.RIGHT_FOREARM,
                            0.26F,
                            1.17F,
                            0,
                            JointKind.HINGE,
                            JointAxes.X_THEN_Y,
                            -1.7,
                            0.08),
                    new Joint(
                            Segment.TORSO,
                            Segment.LEFT_THIGH,
                            -0.129F,
                            0.90F,
                            0,
                            JointKind.UNIVERSAL,
                            JointAxes.X_THEN_Y,
                            0.85,
                            0.45),
                    new Joint(
                            Segment.TORSO,
                            Segment.RIGHT_THIGH,
                            0.129F,
                            0.90F,
                            0,
                            JointKind.UNIVERSAL,
                            JointAxes.X_THEN_Y,
                            0.85,
                            0.45),
                    new Joint(
                            Segment.LEFT_THIGH,
                            Segment.LEFT_SHIN,
                            -0.122F,
                            0.44F,
                            0,
                            JointKind.HINGE,
                            JointAxes.X_THEN_Y,
                            -0.08,
                            1.7),
                    new Joint(
                            Segment.RIGHT_THIGH,
                            Segment.RIGHT_SHIN,
                            0.122F,
                            0.44F,
                            0,
                            JointKind.HINGE,
                            JointAxes.X_THEN_Y,
                            -0.08,
                            1.7)));

    /**
     * 活体盔甲：玩家尺寸的人形，四肢按 12 像素折半，骨骼与护甲模型的骨点重合。
     *
     * <p>与森林游侠的差别即本体型存在的理由：身高 2.0 格对 1.75 格，肩宽 0.625 格对 0.43 格，
     * 整具质量 14.9 对 9.9，重心更高，躺倒后躯干与地面之间留有更大的空隙。
     * 关节限位沿用游侠的取值，不在体型的差异之外另造一套摆动范围。
     *
     * <h2>四肢半径取 0.085 的由来</h2>
     * 人形骨架里上臂与大腿只隔 0.19 格（两段各在 ±0.3125 与 ±0.119）。胶囊半径 0.125 时两段半径之和
     * 超过该间距，手臂与腿在绑定姿势下就互相压住；两者没有关节相连，于是形成永不消退的多点接触。
     * 实测 6 个投放点中有 3 至 4 具尸体在 650 刻内始终无法进入物理休眠，而森林游侠同一组投放点全部在
     * 49 刻内休眠。改为 0.085 后半径之和小于间距，16 次投放（两个落高、多组朝向）全部在 47 至 107 刻内休眠。
     * 前臂还须避开非相邻的躯干，其轴心至躯干侧面的间隙为 0.3125 − 0.25 = 0.0625 格。
     */
    public static final RagdollSkeleton LIVING_ARMOR = new RagdollSkeleton(
            "living_armor",
            new TerrainWindow(2, 3, 2),
            new TerrainWindow(2, 1, 3),
            NO_DAMPING,
            true,
            false,
            List.of(
                    new Bone(Segment.TORSO, "body", 0, 1.126F, 0, new Box(6.0, 0.50, 0.75, 0.25), false),
                    new Bone(Segment.HEAD, "head", 0, 1.751F, 0, new Capsule(1.6, 0.20, 0.18, 0), false),
                    new Bone(Segment.LEFT_ARM, "leftArm", -0.3125F, 1.188F, 0, new Capsule(0.6, 0.085, 0.18, 0), true),
                    new Bone(
                            Segment.LEFT_FOREARM,
                            "leftForeArm",
                            -0.3125F,
                            0.814F,
                            0,
                            new Capsule(0.45, 0.0625, 0.18, 0),
                            true),
                    new Bone(Segment.RIGHT_ARM, "rightArm", 0.3125F, 1.188F, 0, new Capsule(0.6, 0.085, 0.18, 0), true),
                    new Bone(
                            Segment.RIGHT_FOREARM,
                            "rightForeArm",
                            0.3125F,
                            0.814F,
                            0,
                            new Capsule(0.45, 0.0625, 0.18, 0),
                            true),
                    new Bone(
                            Segment.LEFT_THIGH,
                            "leftLeg",
                            -0.119F,
                            0.5635F,
                            0,
                            new Capsule(1.5, 0.085, 0.18, 0),
                            false),
                    new Bone(
                            Segment.LEFT_SHIN,
                            "leftShin",
                            -0.119F,
                            0.1885F,
                            0,
                            new Capsule(1.1, 0.085, 0.18, 0),
                            false),
                    new Bone(
                            Segment.RIGHT_THIGH,
                            "rightLeg",
                            0.119F,
                            0.5635F,
                            0,
                            new Capsule(1.5, 0.085, 0.18, 0),
                            false),
                    new Bone(
                            Segment.RIGHT_SHIN,
                            "rightShin",
                            0.119F,
                            0.1885F,
                            0,
                            new Capsule(1.1, 0.085, 0.18, 0),
                            false)),
            List.of(
                    new Joint(
                            Segment.TORSO,
                            Segment.HEAD,
                            0,
                            1.501F,
                            0,
                            JointKind.UNIVERSAL,
                            JointAxes.X_THEN_Y,
                            0.85,
                            0.45),
                    new Joint(
                            Segment.TORSO,
                            Segment.LEFT_ARM,
                            -0.3125F,
                            1.376F,
                            0,
                            JointKind.UNIVERSAL,
                            JointAxes.X_THEN_Y,
                            0.85,
                            0.45),
                    new Joint(
                            Segment.TORSO,
                            Segment.RIGHT_ARM,
                            0.3125F,
                            1.376F,
                            0,
                            JointKind.UNIVERSAL,
                            JointAxes.X_THEN_Y,
                            0.85,
                            0.45),
                    new Joint(
                            Segment.LEFT_ARM,
                            Segment.LEFT_FOREARM,
                            -0.3125F,
                            1.001F,
                            0,
                            JointKind.HINGE,
                            JointAxes.X_THEN_Y,
                            -1.7,
                            0.08),
                    new Joint(
                            Segment.RIGHT_ARM,
                            Segment.RIGHT_FOREARM,
                            0.3125F,
                            1.001F,
                            0,
                            JointKind.HINGE,
                            JointAxes.X_THEN_Y,
                            -1.7,
                            0.08),
                    new Joint(
                            Segment.TORSO,
                            Segment.LEFT_THIGH,
                            -0.119F,
                            0.751F,
                            0,
                            JointKind.UNIVERSAL,
                            JointAxes.X_THEN_Y,
                            0.85,
                            0.45),
                    new Joint(
                            Segment.TORSO,
                            Segment.RIGHT_THIGH,
                            0.119F,
                            0.751F,
                            0,
                            JointKind.UNIVERSAL,
                            JointAxes.X_THEN_Y,
                            0.85,
                            0.45),
                    new Joint(
                            Segment.LEFT_THIGH,
                            Segment.LEFT_SHIN,
                            -0.119F,
                            0.376F,
                            0,
                            JointKind.HINGE,
                            JointAxes.X_THEN_Y,
                            -0.08,
                            1.7),
                    new Joint(
                            Segment.RIGHT_THIGH,
                            Segment.RIGHT_SHIN,
                            0.119F,
                            0.376F,
                            0,
                            JointKind.HINGE,
                            JointAxes.X_THEN_Y,
                            -0.08,
                            1.7)));

    /**
     * 大恶魂的非人形骨架分为二十二段，骨点取自 {@code GhastEliteYsm} 的默认几何，每格为 16 像素。
     *
     * <p>躯干取 {@code thehead} 的主立方体（y 0..128 像素），即 8 格见方的盒，中心在脚底上方 4 格。
     * 下方的裙板（y −48..0 像素）与腿根重叠，参与碰撞会与第二、第三节腿形成永不消退的自碰撞，
     * 因此不进入碰撞形状。两条触手沿 ±X 水平伸出，各三段；五条腿自躯干底面垂下，各三段。
     * 触手与腿都是摆动肢，在关节处限制摆动幅度，落地后随地形分段弯折。
     *
     * <p>质量约为躯干 40 千克、两条触手各 3 千克、五条腿各 3.6 千克，整具 64 千克。
     * 体型跨度约 23 格，因此地形收集窗口远大于人形骨架，见 {@link #terrain()}。
     */
    /** 沿用现有触手碰撞胶囊，分段中心与铰链排在 X 轴上。 */
    private static final Capsule TENTACLE_1 = new Capsule(0.8, 1.0, 0.75, 0);

    private static final Capsule TENTACLE_2 = new Capsule(0.6, 0.98, 0.725, 0);

    private static final Capsule TENTACLE_3 = new Capsule(0.4, 0.96, 0.75, 0);

    public static final RagdollSkeleton GHAST_ELITE = new RagdollSkeleton(
            "ghast_elite",
            new TerrainWindow(12, 14, 9),
            new TerrainWindow(12, 14, 9),
            GHAST_DAMPING,
            false,
            true,
            List.of(
                    new Bone(Segment.BODY, "thehead", 0, 4.0F, 0, new Box(6.0, 8.0, 8.0, 8.0), false),
                    new Bone(Segment.LEFT_TENTACLE_1, "lefttentacle", -5.125F, 3.0F, 0, TENTACLE_1, true),
                    new Bone(Segment.LEFT_TENTACLE_2, "lefttentacle2", -7.625F, 3.0F, 0, TENTACLE_2, true),
                    new Bone(Segment.LEFT_TENTACLE_3, "lefttentacle3", -10.125F, 2.95F, 0, TENTACLE_3, true),
                    new Bone(Segment.RIGHT_TENTACLE_1, "righttentacle", 5.125F, 3.0F, 0, TENTACLE_1, true),
                    new Bone(Segment.RIGHT_TENTACLE_2, "righttentacle2", 7.625F, 3.0F, 0, TENTACLE_2, true),
                    new Bone(Segment.RIGHT_TENTACLE_3, "righttentacle3", 10.125F, 2.95F, 0, TENTACLE_3, true),
                    leg(Segment.LEG_MIDDLE_1, "leg_M", 0, 0, 1),
                    leg(Segment.LEG_MIDDLE_2, "leg_M_2", 0, 0, 2),
                    leg(Segment.LEG_MIDDLE_3, "leg_M_3", 0, 0, 3),
                    leg(Segment.LEG_FRONT_LEFT_1, "leg_F_L", 2.25F, -2.25F, 1),
                    leg(Segment.LEG_FRONT_LEFT_2, "leg_F_L_2", 2.25F, -2.25F, 2),
                    leg(Segment.LEG_FRONT_LEFT_3, "leg_F_L_3", 2.25F, -2.25F, 3),
                    leg(Segment.LEG_FRONT_RIGHT_1, "leg_F_R", -2.25F, -2.25F, 1),
                    leg(Segment.LEG_FRONT_RIGHT_2, "leg_F_R_2", -2.25F, -2.25F, 2),
                    leg(Segment.LEG_FRONT_RIGHT_3, "leg_F_R_3", -2.25F, -2.25F, 3),
                    leg(Segment.LEG_BACK_LEFT_1, "leg_B_L", 2.25F, 2.25F, 1),
                    leg(Segment.LEG_BACK_LEFT_2, "leg_B_L_2", 2.25F, 2.25F, 2),
                    leg(Segment.LEG_BACK_LEFT_3, "leg_B_L_3", 2.25F, 2.25F, 3),
                    leg(Segment.LEG_BACK_RIGHT_1, "leg_B_R", -2.25F, 2.25F, 1),
                    leg(Segment.LEG_BACK_RIGHT_2, "leg_B_R_2", -2.25F, 2.25F, 2),
                    leg(Segment.LEG_BACK_RIGHT_3, "leg_B_R_3", -2.25F, 2.25F, 3)),
            List.of(
                    tentacle(Segment.BODY, Segment.LEFT_TENTACLE_1, 4.0F),
                    tentacle(Segment.LEFT_TENTACLE_1, Segment.LEFT_TENTACLE_2, 6.5F),
                    tentacle(Segment.LEFT_TENTACLE_2, Segment.LEFT_TENTACLE_3, 9.0F),
                    tentacle(Segment.BODY, Segment.RIGHT_TENTACLE_1, -4.0F),
                    tentacle(Segment.RIGHT_TENTACLE_1, Segment.RIGHT_TENTACLE_2, -6.5F),
                    tentacle(Segment.RIGHT_TENTACLE_2, Segment.RIGHT_TENTACLE_3, -9.0F),
                    legJoint(Segment.BODY, Segment.LEG_MIDDLE_1, 0, 0, 0),
                    legJoint(Segment.LEG_MIDDLE_1, Segment.LEG_MIDDLE_2, 0, -3, 0),
                    legJoint(Segment.LEG_MIDDLE_2, Segment.LEG_MIDDLE_3, 0, -6, 0),
                    legJoint(Segment.BODY, Segment.LEG_FRONT_LEFT_1, 2.25F, 0, -2.25F),
                    legJoint(Segment.LEG_FRONT_LEFT_1, Segment.LEG_FRONT_LEFT_2, 2.25F, -3, -2.25F),
                    legJoint(Segment.LEG_FRONT_LEFT_2, Segment.LEG_FRONT_LEFT_3, 2.25F, -6, -2.25F),
                    legJoint(Segment.BODY, Segment.LEG_FRONT_RIGHT_1, -2.25F, 0, -2.25F),
                    legJoint(Segment.LEG_FRONT_RIGHT_1, Segment.LEG_FRONT_RIGHT_2, -2.25F, -3, -2.25F),
                    legJoint(Segment.LEG_FRONT_RIGHT_2, Segment.LEG_FRONT_RIGHT_3, -2.25F, -6, -2.25F),
                    legJoint(Segment.BODY, Segment.LEG_BACK_LEFT_1, 2.25F, 0, 2.25F),
                    legJoint(Segment.LEG_BACK_LEFT_1, Segment.LEG_BACK_LEFT_2, 2.25F, -3, 2.25F),
                    legJoint(Segment.LEG_BACK_LEFT_2, Segment.LEG_BACK_LEFT_3, 2.25F, -6, 2.25F),
                    legJoint(Segment.BODY, Segment.LEG_BACK_RIGHT_1, -2.25F, 0, 2.25F),
                    legJoint(Segment.LEG_BACK_RIGHT_1, Segment.LEG_BACK_RIGHT_2, -2.25F, -3, 2.25F),
                    legJoint(Segment.LEG_BACK_RIGHT_2, Segment.LEG_BACK_RIGHT_3, -2.25F, -6, 2.25F)));

    /** 腿每段取模型立方体的边长，中心在所属枢轴下方 1.375 格。 */
    private static Bone leg(Segment segment, String bone, float x, float z, int level) {
        x = -x; // GeoBuilder 将原始骨点的 X 轴取反。
        return switch (level) {
            case 1 -> new Bone(segment, bone, x, -1.375F, z, new Capsule(0.9, 1.0, 1.25, 0), true);
            case 2 -> new Bone(segment, bone, x, -4.375F, z, new Capsule(0.6, 0.98, 1.25, 0), true);
            default -> new Bone(segment, bone, x, -7.375F, z, new Capsule(0.4, 0.96, 1.25, 0), true);
        };
    }

    private static Joint tentacle(Segment parent, Segment child, float x) {
        return new Joint(parent, child, -x, 3.0F, 0, JointKind.HINGE, JointAxes.Z_THEN_Y, -1.5, 1.5);
    }

    private static Joint legJoint(Segment parent, Segment child, float x, float y, float z) {
        return new Joint(parent, child, -x, y, z, JointKind.HINGE, JointAxes.X_THEN_Y, -1.5, 1.5);
    }

    /**
     * 恶果的十九段骨架采用 {@code GhastFruityYsm} 默认几何的骨点与客户端 {@code RagdollRig.ghast(false, 1.5)} 的节长。
     *
     * <p>主体取 {@code Root_spin_M} 的 24 像素立方体，即 1.5 格见方、中心在脚底上方 0.75 格，质量 32 千克。
     * 下方六组飘带各三段：首段长 5.25 像素、后两段各长 7.5 像素，宽厚同取 0.26 格，每段质量 0.3 千克。
     * 锚点取几何骨点，按 GeoBuilder 的约定将 X 轴取反，y 从组锚点向下累计；
     * 第五、六组在模型里低 1.5 像素，照几何保留。几何中脚底以下另有一块裙摆，不参与碰撞。
     *
     * <p>每条飘带与主体之间、相邻两段之间各一个万向节，两轴摆动限位均取 ±1.4 弧度，
     * 与客户端 {@code RagdollRig} 的 {@code swing(-1.4, 1.4, -1.4, 1.4)} 对应。
     * 飘带均为摆动肢，骨架不参与自身碰撞。
     */
    public static final RagdollSkeleton GHAST_FRUITY = new RagdollSkeleton(
            "ghast_fruity",
            new TerrainWindow(2, 3, 2),
            new TerrainWindow(2, 3, 3),
            FRUITY_DAMPING,
            false,
            true,
            List.of(
                    new Bone(Segment.BODY, "Root_spin_M", 0, 0.75F, 0, new Box(32.0, 1.5, 1.5, 1.5), false),
                    ribbon(Segment.RIBBON_1, "ribbon_1", 0.46875F, -0.1640625F, -0.53125F, 0.328125F),
                    ribbon(Segment.RIBBON_2, "ribbon_2", 0.46875F, -0.5625F, -0.53125F, 0.46875F),
                    ribbon(Segment.RIBBON_4, "ribbon_4", 0.46875F, -1.03125F, -0.53125F, 0.46875F),
                    ribbon(Segment.RIBBON_5, "ribbon_5", -0.46875F, -0.1640625F, -0.46875F, 0.328125F),
                    ribbon(Segment.RIBBON_6, "ribbon_6", -0.46875F, -0.5625F, -0.46875F, 0.46875F),
                    ribbon(Segment.RIBBON_8, "ribbon_8", -0.46875F, -1.03125F, -0.46875F, 0.46875F),
                    ribbon(Segment.RIBBON_9, "ribbon_9", 0.53125F, -0.1640625F, 0.21875F, 0.328125F),
                    ribbon(Segment.RIBBON_10, "ribbon_10", 0.53125F, -0.5625F, 0.21875F, 0.46875F),
                    ribbon(Segment.RIBBON_12, "ribbon_12", 0.53125F, -1.03125F, 0.21875F, 0.46875F),
                    ribbon(Segment.RIBBON_13, "ribbon_13", -0.53125F, -0.1640625F, 0.21875F, 0.328125F),
                    ribbon(Segment.RIBBON_14, "ribbon_14", -0.53125F, -0.5625F, 0.21875F, 0.46875F),
                    ribbon(Segment.RIBBON_16, "ribbon_16", -0.53125F, -1.03125F, 0.21875F, 0.46875F),
                    ribbon(Segment.RIBBON_17, "ribbon_17", 0, -0.2578125F, 0.34375F, 0.328125F),
                    ribbon(Segment.RIBBON_18, "ribbon_18", 0, -0.65625F, 0.34375F, 0.46875F),
                    ribbon(Segment.RIBBON_20, "ribbon_20", 0, -1.125F, 0.34375F, 0.46875F),
                    ribbon(Segment.RIBBON_21, "ribbon_21", 0, -0.2578125F, -0.5625F, 0.328125F),
                    ribbon(Segment.RIBBON_22, "ribbon_22", 0, -0.65625F, -0.5625F, 0.46875F),
                    ribbon(Segment.RIBBON_24, "ribbon_24", 0, -1.125F, -0.5625F, 0.46875F)),
            List.of(
                    ribbonJoint(Segment.BODY, Segment.RIBBON_1, 0.46875F, 0, -0.53125F),
                    ribbonJoint(Segment.RIBBON_1, Segment.RIBBON_2, 0.46875F, -0.328125F, -0.53125F),
                    ribbonJoint(Segment.RIBBON_2, Segment.RIBBON_4, 0.46875F, -0.796875F, -0.53125F),
                    ribbonJoint(Segment.BODY, Segment.RIBBON_5, -0.46875F, 0, -0.46875F),
                    ribbonJoint(Segment.RIBBON_5, Segment.RIBBON_6, -0.46875F, -0.328125F, -0.46875F),
                    ribbonJoint(Segment.RIBBON_6, Segment.RIBBON_8, -0.46875F, -0.796875F, -0.46875F),
                    ribbonJoint(Segment.BODY, Segment.RIBBON_9, 0.53125F, 0, 0.21875F),
                    ribbonJoint(Segment.RIBBON_9, Segment.RIBBON_10, 0.53125F, -0.328125F, 0.21875F),
                    ribbonJoint(Segment.RIBBON_10, Segment.RIBBON_12, 0.53125F, -0.796875F, 0.21875F),
                    ribbonJoint(Segment.BODY, Segment.RIBBON_13, -0.53125F, 0, 0.21875F),
                    ribbonJoint(Segment.RIBBON_13, Segment.RIBBON_14, -0.53125F, -0.328125F, 0.21875F),
                    ribbonJoint(Segment.RIBBON_14, Segment.RIBBON_16, -0.53125F, -0.796875F, 0.21875F),
                    ribbonJoint(Segment.BODY, Segment.RIBBON_17, 0, -0.09375F, 0.34375F),
                    ribbonJoint(Segment.RIBBON_17, Segment.RIBBON_18, 0, -0.421875F, 0.34375F),
                    ribbonJoint(Segment.RIBBON_18, Segment.RIBBON_20, 0, -0.890625F, 0.34375F),
                    ribbonJoint(Segment.BODY, Segment.RIBBON_21, 0, -0.09375F, -0.5625F),
                    ribbonJoint(Segment.RIBBON_21, Segment.RIBBON_22, 0, -0.421875F, -0.5625F),
                    ribbonJoint(Segment.RIBBON_22, Segment.RIBBON_24, 0, -0.890625F, -0.5625F)));

    /** 飘带单段：直径 0.26 格、整段长按客户端 rig，质量 0.3 千克，允许贴地滑动。 */
    private static Bone ribbon(Segment segment, String bone, float x, float y, float z, float length) {
        double radius = 0.13;
        return new Bone(segment, bone, -x, y, z, new Capsule(0.3, radius, length - 2 * radius, 0), true);
    }

    /** 飘带关节：竖直下垂，沿 X 与 Z 两轴各摆动 ±1.4 弧度。 */
    private static Joint ribbonJoint(Segment parent, Segment child, float x, float y, float z) {
        return new Joint(parent, child, -x, y, z, JointKind.UNIVERSAL, JointAxes.X_THEN_Z, 1.4, 1.4);
    }

    public static final RagdollSkeleton GHAYELLIUPITER = carrier();
    public static final RagdollSkeleton GHASBIGAIL = drone();

    /** 母体采用原件骨名。坐标已按 GeoBuilder 的约定反转 X 轴，节长以像素计。 */
    private static RagdollSkeleton carrier() {
        List<Bone> bones = new ArrayList<>();
        List<Joint> joints = new ArrayList<>();
        bones.add(new Bone(Segment.HEAD, "head", 0, 3.5F, 0, new Box(600, 8, 7, 8), false));
        for (String suffix : List.of("F_L", "F_R", "B_L", "B_R")) {
            int x = suffix.endsWith("L") ? -3 : 3;
            int z = suffix.startsWith("F") ? -3 : 3;
            carrierChain(bones, joints, Segment.HEAD, "arm_" + suffix, x, 0, z, 0.5F, 6, 56, 44, 44);
        }
        // 主躯干按模型两节合并为一段，碰撞盒与模型逐面重合；四腿根部原本就插在主躯干内，
        // 由 Island.ignoreOverlaps 记下初始重叠深度，不因此拆开。
        Segment trunk = new Segment("trunk2");
        bones.add(new Bone(trunk, "trunk2", 0, -3.25F, 0, new Box(21, 3.5, 6.5, 3.5), true));
        joints.add(new Joint(Segment.HEAD, trunk, 0, 0, 0, JointKind.BALL, JointAxes.Y_THEN_Z, 0.6, 1.3));
        Segment stem = carrierChain(bones, joints, trunk, "trunk3", 0, -3.25F, 0, 0.75F, 9, 64);
        carrierChain(bones, joints, stem, "leg_F_L", -1, -3.25F, -1, 0.5F, 6, 44, 44, 44, 44);
        carrierChain(bones, joints, stem, "leg_F_R", 1, -3.25F, -1, 0.5F, 6, 48, 48, 48, 48);
        carrierChain(bones, joints, stem, "leg_B_L", -1, -3.25F, 1, 0.5F, 6, 52, 52, 56, 52);
        carrierChain(bones, joints, stem, "leg_B_R", 1, -3.25F, 1, 0.5F, 6, 60, 60, 60, 60);
        carrierChain(bones, joints, stem, "leg_M", 0, -7.25F, 0, 0.5F, 6, 60, 60, 60, 60);
        // 四腿根部与中柱本就在主躯干与外筒的模型体积内，绑定姿态下必然重叠。
        List<Segment[]> embedded = new ArrayList<>();
        embedded.add(new Segment[] {trunk, stem});
        for (String base : List.of("leg_F_L", "leg_F_R", "leg_B_L", "leg_B_R")) {
            Segment first = new Segment(base), second = new Segment(base + "_2");
            embedded.add(new Segment[] {trunk, first});
            embedded.add(new Segment[] {trunk, second});
            embedded.add(new Segment[] {stem, first});
            embedded.add(new Segment[] {stem, second});
        }
        return new RagdollSkeleton(
                "ghayelliupiter",
                new TerrainWindow(8, 8, 8),
                new TerrainWindow(8, 24, 9),
                GHAST_DAMPING,
                true,
                true,
                bones,
                joints,
                embedded);
    }

    private static Segment carrierChain(
            List<Bone> bones,
            List<Joint> joints,
            Segment parent,
            String base,
            float x,
            float y,
            float z,
            float radius,
            double mass,
            int... pixels) {
        for (int i = 0; i < pixels.length; i++) {
            String name = i == 0 ? base : base + "_" + (i + 1);
            Segment child = new Segment(name);
            float length = pixels[i] / 16F;
            var shape = new Box(mass, 2 * radius, length, 2 * radius);
            bones.add(new Bone(child, name, x, y - length / 2, z, shape, true));
            joints.add(new Joint(parent, child, x, y, z, JointKind.BALL, JointAxes.Y_THEN_Z, 0.6, 1.3));
            parent = child;
            y -= length;
        }
        return parent;
    }

    /** 无人机六组飘带以独立几何的枢轴为准，不能按恶果等比放大。 */
    private static RagdollSkeleton drone() {
        List<Bone> bones = new ArrayList<>();
        List<Joint> joints = new ArrayList<>();
        bones.add(new Bone(Segment.BODY, "Root_spin_M", 0, 1.25F, 0, new Box(32, 2.5, 2.5, 2.5), false));
        droneRibbon(bones, joints, 1, 14.5F, 1, -14.5F);
        droneRibbon(bones, joints, 5, -13.5F, 1, -13.5F);
        droneRibbon(bones, joints, 9, 12.5F, 1, 6.5F);
        droneRibbon(bones, joints, 13, -12.5F, 1, 6.5F);
        droneRibbon(bones, joints, 17, 0, -1.5F, 9.5F);
        droneRibbon(bones, joints, 21, 0, -1.5F, -15);
        var window = new TerrainWindow(5, 5, 5);
        return new RagdollSkeleton("ghasbigail", window, window, FRUITY_DAMPING, false, true, bones, joints);
    }

    private static void droneRibbon(
            List<Bone> bones, List<Joint> joints, int first, float pixelX, float pixelY, float pixelZ) {
        float x = -pixelX / 16;
        float y = pixelY / 16;
        float z = pixelZ / 16;
        Segment parent = Segment.BODY;
        for (int offset : new int[] {0, 1, 3}) {
            String name = "ribbon_" + (first + offset);
            Segment child = new Segment(name);
            float length = (offset == 0 ? 7.75F : 12.5F) / 16;
            var shape = new Box(0.3, 7.5 / 16, length, 7.5 / 16);
            bones.add(new Bone(child, name, x, y - length / 2, z, shape, true));
            joints.add(new Joint(parent, child, x, y, z, JointKind.BALL, JointAxes.Y_THEN_Z, 0.6, 1.4));
            parent = child;
            y -= length;
        }
    }

    // 尺寸 24 的半对角线为 10.393 格。预留一格后每刻至多扫描 25³ 格，与大恶魂的 25×24×25 格相当。
    public static final int MAX_SIMULATED_GHASLIME_SIZE = 24;
    private static final int DEFAULT_GHASLIME_SIZE = 2;
    private static final float GHASLIME_UNIT_WIDTH = 0.5F;
    public static final RagdollSkeleton GHASLIME = slimeHead("ghaslime", DEFAULT_GHASLIME_SIZE);
    public static final RagdollSkeleton GHASLIME_HATCHLING = slimeHead("ghaslime_hatchling", 1);

    private static RagdollSkeleton slimeHead(String id, int size) {
        // Slime.getDefaultDimensions 将注册宽度和高度同时乘以 getSize()。
        float width = GHASLIME_UNIT_WIDTH * size;
        int radius = (int) Math.ceil(Math.sqrt(3) * width / 2) + 1;
        int horizontal = (int) Math.ceil(Math.sqrt(2) * width / 2) + 3;
        var head = new Box(8 * width * width * width, width, width, width);
        return new RagdollSkeleton(
                id,
                new TerrainWindow(radius, radius, radius),
                new TerrainWindow(horizontal, 2, (int) Math.ceil(width) + 1),
                NO_DAMPING,
                true,
                false,
                List.of(new Bone(Segment.HEAD, "head", 0, width / 2, 0, head, false)),
                List.of());
    }

    /** 虚像沿用活体的 15/16 缩放，骨点与模型同样反转 X 轴。盔甲壳跟随所属部位。 */
    public static final RagdollSkeleton VIRTUAL_IMAGE = virtualImage(1);

    private static RagdollSkeleton virtualImage(float scale) {
        float u = scale * 0.9375f / 16;
        var limb = new Capsule(1, 1.75 * u, 8.5 * u, 0);
        var window = new TerrainWindow(3, 4, 4);
        return new RagdollSkeleton(
                "virtual_image",
                window,
                window,
                NO_DAMPING,
                true,
                false,
                List.of(
                        new Bone(Segment.TORSO, "body", 0, 18 * u, 0, new Box(4, 8 * u, 12 * u, 4 * u), false),
                        new Bone(Segment.HEAD, "head", 0, 28 * u, 0, new Box(1, 8 * u, 8 * u, 8 * u), false),
                        new Bone(Segment.LEFT_ARM, "left_arm", -6 * u, 18 * u, 0, limb, true),
                        new Bone(Segment.RIGHT_ARM, "right_arm", 6 * u, 18 * u, 0, limb, true),
                        new Bone(Segment.LEFT_THIGH, "left_leg", -2 * u, 6 * u, 0, limb, false),
                        new Bone(Segment.RIGHT_THIGH, "right_leg", 2 * u, 6 * u, 0, limb, false)),
                List.of(
                        virtualJoint(Segment.HEAD, 0, 24 * u),
                        virtualJoint(Segment.LEFT_ARM, -5 * u, 22 * u),
                        virtualJoint(Segment.RIGHT_ARM, 5 * u, 22 * u),
                        virtualJoint(Segment.LEFT_THIGH, -2 * u, 12 * u),
                        virtualJoint(Segment.RIGHT_THIGH, 2 * u, 12 * u)));
    }

    private static Joint virtualJoint(Segment part, float x, float y) {
        return new Joint(Segment.TORSO, part, x, y, 0, JointKind.UNIVERSAL, JointAxes.X_THEN_Y, 0.85, 0.45);
    }

    /** 大尺寸仍可无损解码，但不能截断其地形窗口或以较小体型替代。 */
    public boolean withinTerrainBudget(int appearance) {
        return !id.equals(GHASLIME.id) || (appearance >= 1 && appearance <= MAX_SIMULATED_GHASLIME_SIZE);
    }

    int directAppearance() {
        if (!id.equals(GHASLIME.id)) return 0;
        var head = (Box) bone(root()).shape();
        return (int) (head.width() / GHASLIME_UNIT_WIDTH);
    }

    /** 史莱姆保存原版整数尺寸，虚像保存浮点缩放的位表示。无效外观不得回退到默认体型。 */
    public RagdollSkeleton forAppearance(int appearance) {
        if (id.equals(GHASLIME.id)) {
            if (appearance < 1 || appearance > Slime.MAX_SIZE) return null;
            return appearance == DEFAULT_GHASLIME_SIZE ? GHASLIME : slimeHead(id, appearance);
        }
        if (this == GHAYELLIUPITER || this == GHASBIGAIL || this == GHASLIME_HATCHLING) {
            return appearance == 0 ? this : null;
        }
        if (appearance == 0 || this != VIRTUAL_IMAGE) return this;
        float scale = Float.intBitsToFloat(appearance);
        if (!(scale >= 0.85f && scale <= 1.15f)) return null;
        if (scale == 1) return this;
        return virtualImage(scale);
    }

    private final String id;
    private final TerrainWindow terrain;
    private final TerrainWindow spawn;
    private final Damping limbDamping;
    private final boolean selfCollision;
    private final boolean groupSleep;
    private final Bone[] bones;
    private final Map<Segment, Integer> order;
    private final List<Joint> joints;
    private final java.util.Set<Long> embedded;
    private final double reach;

    /**
     * 绑定姿态下允许互相嵌入的段对：模型本来就画在一起，求解器只记下初始重叠深度，不把两段拆开。
     * 未声明的段对仍须在绑定姿态下互不重叠。
     */
    public boolean embedded(int a, int b) {
        return embedded.contains(pairKey(a, b));
    }

    private static long pairKey(int a, int b) {
        return a <= b ? (long) a << 32 | b : (long) b << 32 | a;
    }

    private RagdollSkeleton(
            String id,
            TerrainWindow terrain,
            TerrainWindow spawn,
            Damping limbDamping,
            boolean selfCollision,
            boolean groupSleep,
            List<Bone> bones,
            List<Joint> joints) {
        this(id, terrain, spawn, limbDamping, selfCollision, groupSleep, bones, joints, List.of());
    }

    private RagdollSkeleton(
            String id,
            TerrainWindow terrain,
            TerrainWindow spawn,
            Damping limbDamping,
            boolean selfCollision,
            boolean groupSleep,
            List<Bone> bones,
            List<Joint> joints,
            List<Segment[]> embedded) {
        this.id = id;
        this.terrain = terrain;
        this.spawn = spawn;
        this.limbDamping = limbDamping;
        this.selfCollision = selfCollision;
        this.groupSleep = groupSleep;
        Map<Segment, Integer> order = new HashMap<>();
        this.bones = bones.toArray(new Bone[0]);
        for (int i = 0; i < this.bones.length; i++) {
            if (order.put(this.bones[i].segment(), i) != null) {
                throw new IllegalArgumentException(id + " 的段重复：" + this.bones[i].segment());
            }
        }
        for (Joint joint : joints) {
            if (!order.containsKey(joint.parent()) || !order.containsKey(joint.child())) {
                throw new IllegalArgumentException(id + " 的关节引用了未登记的段");
            }
        }
        java.util.Set<Long> pairs = new java.util.HashSet<>();
        for (Segment[] pair : embedded) {
            Integer a = order.get(pair[0]), b = order.get(pair[1]);
            if (a == null || b == null) {
                throw new IllegalArgumentException(id + " 的嵌入段未登记：" + pair[0] + "、" + pair[1]);
            }
            pairs.add(pairKey(a, b));
        }
        this.embedded = java.util.Set.copyOf(pairs);
        this.order = Map.copyOf(order);
        this.joints = List.copyOf(joints);
        double farthest = 0;
        // 母体与无人机的长链从头部底面垂下，同步偏移以头部中心为原点，而非脚底。
        double baseY = !joints.isEmpty() && joints.getFirst().kind == JointKind.BALL ? this.bones[root()].y() : 0;
        for (Bone bone : this.bones) {
            double y = bone.y() - baseY;
            double center = Math.sqrt(bone.x() * bone.x() + y * y + bone.z() * bone.z());
            farthest = Math.max(farthest, center + halfExtent(bone.shape()));
        }
        this.reach = farthest;
    }

    private static double halfExtent(Shape shape) {
        if (shape instanceof Box box) {
            return Math.sqrt(box.width() * box.width() + box.height() * box.height() + box.depth() * box.depth()) / 2;
        }
        Capsule capsule = (Capsule) shape;
        return Math.hypot(capsule.length() / 2, capsule.radius()) + capsule.radius();
    }

    public String id() {
        return id;
    }

    // 两种测试恶魂与游侠共用十段人形绑定。独立的骨架标识用于存档和渲染时选择模型。
    public static final RagdollSkeleton TOWER_GHAST = floatingHumanoid(TowerGhast.ID);
    public static final RagdollSkeleton TEST_GHAST_592 = floatingHumanoid(TestGhast592.ID);

    public static final RagdollSkeleton GOBLIN_KNIGHT = goblinKnight();

    /** 按原模型的肩、肘、髋、膝枢轴建立十段骨架。手臂在绑定姿态中向外展开 39.9 度。 */
    private static RagdollSkeleton goblinKnight() {
        float u = GoblinKnightYsm.SCALE / 16;
        List<Bone> bones = new ArrayList<>();
        List<Joint> joints = new ArrayList<>();
        bones.add(new Bone(Segment.TORSO, "", 0, 19.29F * u, 0, new Box(4, 7.25 * u, 10.6 * u, 6 * u), false));
        bones.add(new Bone(
                Segment.HEAD, "AllHead", 0, 29.65F * u, .158F * u, new Capsule(.8, 4.5 * u, .9 * u, 0), false));
        joints.add(new Joint(
                Segment.TORSO,
                Segment.HEAD,
                0,
                24.62F * u,
                .158F * u,
                JointKind.UNIVERSAL,
                JointAxes.X_THEN_Y,
                .85,
                .45));
        float shoulderX = 2.36562F * u, shoulderY = 23.59694F * u;
        double angle = Math.toRadians(39.9);
        float sin = (float) Math.sin(angle), cos = (float) Math.cos(angle);
        float dx = 2.40484F * u - shoulderX, dy = 18.82674F * u - shoulderY;
        float elbowX = shoulderX + dx * cos - dy * sin, elbowY = shoulderY + dx * sin + dy * cos;
        for (int side : new int[] {-1, 1}) {
            String prefix = side < 0 ? "Left" : "Right";
            Segment arm = side < 0 ? Segment.LEFT_ARM : Segment.RIGHT_ARM;
            Segment forearm = side < 0 ? Segment.LEFT_FOREARM : Segment.RIGHT_FOREARM;
            bones.add(new Bone(
                    arm,
                    prefix + "Arm",
                    side * (shoulderX + elbowX) / 2,
                    (shoulderY + elbowY) / 2,
                    .155F * u,
                    new Capsule(.6, 1.55 * u, 1.65 * u, side * angle),
                    true));
            bones.add(new Bone(
                    forearm,
                    prefix + "ForeArm",
                    side * (elbowX + 3.4F * u * sin),
                    elbowY - 3.4F * u * cos,
                    .16F * u,
                    new Capsule(.45, 1.45 * u, 3.9 * u, side * angle),
                    true));
            joints.add(new Joint(
                    Segment.TORSO,
                    arm,
                    side * shoulderX,
                    shoulderY,
                    .15003F * u,
                    JointKind.UNIVERSAL,
                    JointAxes.X_THEN_Y,
                    .85,
                    .45));
            joints.add(new Joint(
                    arm, forearm, side * elbowX, elbowY, .16F * u, JointKind.HINGE, JointAxes.X_THEN_Y, -1.7, .08));
        }
        for (int side : new int[] {-1, 1}) {
            String prefix = side < 0 ? "Left" : "Right";
            Segment thigh = side < 0 ? Segment.LEFT_THIGH : Segment.RIGHT_THIGH;
            Segment shin = side < 0 ? Segment.LEFT_SHIN : Segment.RIGHT_SHIN;
            bones.add(new Bone(
                    thigh,
                    prefix + "Leg",
                    side * 2.72244F * u,
                    10.92352F * u,
                    .02F * u,
                    new Capsule(1.1, 1.85 * u, 2.36 * u, 0),
                    false));
            bones.add(new Bone(
                    shin,
                    prefix + "LowerLeg",
                    side * 2.672F * u,
                    3.9425F * u,
                    .02F * u,
                    new Capsule(.8, 1.7 * u, 4.45 * u, 0),
                    false));
            joints.add(new Joint(
                    Segment.TORSO,
                    thigh,
                    side * 2.77288F * u,
                    13.96204F * u,
                    .02128F * u,
                    JointKind.UNIVERSAL,
                    JointAxes.X_THEN_Y,
                    .85,
                    .45));
            joints.add(new Joint(
                    thigh,
                    shin,
                    side * 2.672F * u,
                    7.885F * u,
                    .02F * u,
                    JointKind.HINGE,
                    JointAxes.X_THEN_Y,
                    -.08,
                    1.7));
        }
        return new RagdollSkeleton(
                GoblinKnight.ID, FOREST_RANGER.terrain, FOREST_RANGER.spawn, NO_DAMPING, true, false, bones, joints);
    }

    private static RagdollSkeleton floatingHumanoid(String id) {
        return new RagdollSkeleton(
                id,
                FOREST_RANGER.terrain,
                FOREST_RANGER.spawn,
                FOREST_RANGER.limbDamping,
                FOREST_RANGER.selfCollision,
                FOREST_RANGER.groupSleep,
                List.of(FOREST_RANGER.bones),
                FOREST_RANGER.joints);
    }

    public boolean floatingHumanoid() {
        return this == TOWER_GHAST || this == TEST_GHAST_592;
    }

    public boolean rangerRig() {
        return this == FOREST_RANGER || this == GOBLIN_KNIGHT || floatingHumanoid();
    }

    public boolean floating() {
        return this == GHAST_ELITE
                || this == GHAST_FRUITY
                || floatingHumanoid()
                || this == GHAYELLIUPITER
                || this == GHASBIGAIL
                || this == GHASLIME_HATCHLING;
    }

    /**
     * 玩家拖动或推挤该段时的有效负载，单位为千克。
     *
     * <p>有效负载取该段自身质量与其 35% 其余段质量之和；悬浮骨架密度为 0.03，其余骨架为 1.0。
     * 根段的速度系数示例：森林游侠约 0.68、活体盔甲约 0.54、恶果约 0.95、母体约 0，精英恶魂约 0.99。
     */
    public double load(int index) {
        double density = floating() ? FLOATING_DENSITY : SOLID_DENSITY;
        double total = 0;
        for (Bone bone : bones) total += bone.shape().mass();
        double segment = bones[index].shape().mass();
        return segment * density + OTHER_SEGMENT_SHARE * (total * density - segment * density);
    }

    /** 由有效负载换算的玩家水平速度系数，范围为 0 到 1。 */
    public double speedFactor(int index) {
        return Math.clamp(1.0 - load(index) / LOAD_CAPACITY, 0.0, 1.0);
    }

    /** 以质心为轴的初始倾倒角速度，单位为弧度每秒。 */
    public float fallSpin() {
        if (floating()) return 0;
        return rangerRig() || this == LIVING_ARMOR ? 0.7f : 1.6f;
    }

    /** 段数以本骨架为准，同步帧的长度与段序都由它校验。 */
    public int size() {
        return bones.length;
    }

    public TerrainWindow terrain() {
        return terrain;
    }

    public TerrainWindow spawn() {
        return spawn;
    }

    /** 大恶魂使用该角阻尼参数抑制多足支撑时的整体滚动。 */
    public Damping limbDamping() {
        return limbDamping;
    }

    /**
     * 同一具尸体内部是否互碰。
     *
     * <p>人形骨架的四肢彼此分开，允许互碰；大恶魂的七条摆动肢在躯干下方密集交错，折起后必然互相压住，
     * 实测每刻产生二十余对永不消退的自接触，整具尸体因此始终无法停摆。该体型关闭自身互碰，
     * 与既有的尸体间碰撞无关。
     */
    public boolean selfCollision() {
        return selfCollision;
    }

    /** 分段摩擦系数参考该标志，实际休眠状态由求解器判定。 */
    public boolean groupSleep() {
        return groupSleep;
    }

    public Bone bone(Segment segment) {
        Integer index = order.get(segment);
        if (index == null) {
            throw new IllegalArgumentException(id + " 没有段 " + segment);
        }
        return bones[index];
    }

    /** 段在本骨架中的序号，同步帧与刚体数组都按它索引。 */
    public int index(Segment segment) {
        Integer index = order.get(segment);
        if (index == null) {
            throw new IllegalArgumentException(id + " 没有段 " + segment);
        }
        return index;
    }

    public Bone bone(int index) {
        return bones[index];
    }

    /** 段序号到段身份的对照，供遍历与同步帧编码使用。 */
    public Segment segment(int index) {
        return bones[index].segment();
    }

    public boolean isLimb(int index) {
        return bones[index].limb();
    }

    /** 根到任意段最远一点的距离，用于判定尸体是否被解算器弹飞与设置追踪盒大小。 */
    public double reach() {
        return reach;
    }

    /** 根段的序号，恒为 0：骨架表的第一段即躯干。 */
    public int root() {
        return 0;
    }

    /** 关节按父段先于子段的顺序排列，定位与速度继承都依赖该顺序。 */
    public List<Joint> joints() {
        return joints;
    }
}
