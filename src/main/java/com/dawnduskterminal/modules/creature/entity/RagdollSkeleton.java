package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;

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
    /** 单段的碰撞形状与质量。躯干用盒，四肢与头用胶囊。 */
    public sealed interface Shape permits Box, Capsule {}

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
        UNIVERSAL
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

    /** 摆动肢刚体的线性与角阻尼；两个分量都为 0 时沿用世界默认值。 */
    public record Damping(double linear, double angular) {}

    /** 每刻收集地形的窗口：以根为中心的水平半径与上下格数。 */
    public record TerrainWindow(int radius, int below, int above) {}

    private static final Damping NO_DAMPING = new Damping(0, 0);

    /** 大恶魂悬空的触手与腿只靠阻尼停摆，取值按落地后 200 刻内休眠整定。 */
    private static final Damping GHAST_DAMPING = new Damping(0, 4.0);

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
                            new Capsule(0.45, 0.085, 0.18, 0),
                            true),
                    new Bone(Segment.RIGHT_ARM, "rightArm", 0.3125F, 1.188F, 0, new Capsule(0.6, 0.085, 0.18, 0), true),
                    new Bone(
                            Segment.RIGHT_FOREARM,
                            "rightForeArm",
                            0.3125F,
                            0.814F,
                            0,
                            new Capsule(0.45, 0.085, 0.18, 0),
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
     * 大恶魂：非人形的二十二段骨架，取几何 {@code geo/ghast_elite.geo.json} 的骨点，单位换算为 1 格 = 16 像素。
     *
     * <p>躯干取 {@code thehead} 的主立方体（y 0..128 像素），即 8 格见方的盒，中心在脚底上方 4 格。
     * 下方的裙板（y −48..0 像素）与腿根重叠，参与碰撞会与第二、第三节腿形成永不消退的自碰撞，
     * 因此不进入碰撞形状。两条触手沿 ±X 水平伸出，各三段；五条腿自躯干底面垂下，各三段。
     * 触手与腿都是摆动肢，在关节处限制摆动幅度，落地后随地形分段弯折。
     *
     * <p>质量约为躯干 40 千克、两条触手各 3 千克、五条腿各 3.6 千克，整具 64 千克。
     * 体型跨度约 23 格，因此地形收集窗口远大于人形骨架，见 {@link #terrain()}。
     */
    /** 触手每段：轴向沿 X，因此以 −90° 预置角把胶囊轴从 Y 转到 X。 */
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
                    new Bone(Segment.LEFT_TENTACLE_1, "lefttentacle", 5.125F, 3.0F, 0, TENTACLE_1, true),
                    new Bone(Segment.LEFT_TENTACLE_2, "lefttentacle2", 7.625F, 3.0F, 0, TENTACLE_2, true),
                    new Bone(Segment.LEFT_TENTACLE_3, "lefttentacle3", 10.125F, 2.95F, 0, TENTACLE_3, true),
                    new Bone(Segment.RIGHT_TENTACLE_1, "righttentacle", -5.125F, 3.0F, 0, TENTACLE_1, true),
                    new Bone(Segment.RIGHT_TENTACLE_2, "righttentacle2", -7.625F, 3.0F, 0, TENTACLE_2, true),
                    new Bone(Segment.RIGHT_TENTACLE_3, "righttentacle3", -10.125F, 2.95F, 0, TENTACLE_3, true),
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
        return switch (level) {
            case 1 -> new Bone(segment, bone, x, -1.375F, z, new Capsule(0.9, 1.0, 1.25, 0), true);
            case 2 -> new Bone(segment, bone, x, -4.375F, z, new Capsule(0.6, 0.98, 1.25, 0), true);
            default -> new Bone(segment, bone, x, -7.375F, z, new Capsule(0.4, 0.96, 1.25, 0), true);
        };
    }

    private static Joint tentacle(Segment parent, Segment child, float x) {
        return new Joint(parent, child, x, 3.0F, 0, JointKind.HINGE, JointAxes.Z_THEN_Y, -1.5, 1.5);
    }

    private static Joint legJoint(Segment parent, Segment child, float x, float y, float z) {
        return new Joint(parent, child, x, y, z, JointKind.HINGE, JointAxes.X_THEN_Y, -1.5, 1.5);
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
    private final double reach;

    private RagdollSkeleton(
            String id,
            TerrainWindow terrain,
            TerrainWindow spawn,
            Damping limbDamping,
            boolean selfCollision,
            boolean groupSleep,
            List<Bone> bones,
            List<Joint> joints) {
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
        this.order = Map.copyOf(order);
        this.joints = List.copyOf(joints);
        double farthest = 0;
        for (Bone bone : this.bones) {
            double center = Math.sqrt(bone.x() * bone.x() + bone.y() * bone.y() + bone.z() * bone.z());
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

    /**
     * 摆动肢每具刚体的阻尼，{@code (0, 0)} 表示沿用世界默认值。
     *
     * <p>悬空的摆动肢只能靠阻尼耗散摆动能量，世界默认的 0.065 每秒不足以在大恶魂的触手上把速度压到
     * 休眠阈值以下；人形骨架的四肢会落在地面上，因此保持 0 不加改动。
     */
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

    /**
     * 是否整具协同休眠。
     *
     * <p>ODE 的自动休眠按刚体逐个判定：关节一侧被禁用后求解器把该侧当成无限质量，
     * 大恶魂的 8 格躯干与 1 千克触手之间因此出现每步数十米每秒的约束冲量。
     * 该体型关闭逐体自动休眠，改由 {@code RagdollPhysicsWorld} 在全部段同时静止若干子步后一次性禁用整具。
     * 人形骨架继续沿用逐体自动休眠，不受本开关影响。
     */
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
