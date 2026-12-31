package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.modules.ysm.GoblinKnightYsm;

/** 人形布偶交接姿态时使用的绑定坐标。 */
enum RagdollSkeleton {
    FOREST_RANGER,
    GOBLIN_KNIGHT,
    TOWER_GHAST;

    enum Segment {
        TORSO,
        HEAD,
        LEFT_ARM,
        LEFT_FOREARM,
        RIGHT_ARM,
        RIGHT_FOREARM,
        LEFT_THIGH,
        LEFT_SHIN,
        RIGHT_THIGH,
        RIGHT_SHIN
    }

    record Bone(String bone, float x, float y, float z) {}

    private static final Segment[] SEGMENTS = Segment.values();
    private static final Bone[] BONES = {
        new Bone("UpperBody", 0, 1.17F, 0),
        new Bone("Head", 0, 1.69F, 0),
        new Bone("LeftArm", -0.215F, 1.30F, 0),
        new Bone("LeftForeArm", -0.32F, 1.02F, 0),
        new Bone("RightArm", 0.215F, 1.30F, 0),
        new Bone("RightForeArm", 0.32F, 1.02F, 0),
        new Bone("LeftLeg", -0.127F, 0.67F, 0),
        new Bone("LeftLowerLeg", -0.12F, 0.22F, 0),
        new Bone("RightLeg", 0.127F, 0.67F, 0),
        new Bone("RightLowerLeg", 0.12F, 0.22F, 0)
    };

    static final float KNIGHT_UNIT = GoblinKnightYsm.SCALE / 16;
    static final double KNIGHT_ROLL = Math.toRadians(39.9);
    private static final Bone[] KNIGHT_BONES = knightBones();

    private static Bone[] knightBones() {
        float u = KNIGHT_UNIT;
        float sin = (float) Math.sin(KNIGHT_ROLL), cos = (float) Math.cos(KNIGHT_ROLL);
        float sx = 2.36562F * u, sy = 23.59694F * u;
        float dx = 2.40484F * u - sx, dy = 18.82674F * u - sy;
        float ex = sx + dx * cos - dy * sin, ey = sy + dx * sin + dy * cos;
        return new Bone[] {
            new Bone("UpperBody", 0, 19.29F * u, 0),
            new Bone("Head", 0, 29.65F * u, .158F * u),
            new Bone("LeftArm", -(sx + ex) / 2, (sy + ey) / 2, .155F * u),
            new Bone("LeftForeArm", -ex - 3.4F * u * sin, ey - 3.4F * u * cos, .16F * u),
            new Bone("RightArm", (sx + ex) / 2, (sy + ey) / 2, .155F * u),
            new Bone("RightForeArm", ex + 3.4F * u * sin, ey - 3.4F * u * cos, .16F * u),
            new Bone("LeftLeg", -2.72244F * u, 10.92352F * u, .02F * u),
            new Bone("LeftLowerLeg", -2.672F * u, 3.9425F * u, .02F * u),
            new Bone("RightLeg", 2.72244F * u, 10.92352F * u, .02F * u),
            new Bone("RightLowerLeg", 2.672F * u, 3.9425F * u, .02F * u)
        };
    }

    int size() {
        return BONES.length;
    }

    Bone bone(int index) {
        return this == GOBLIN_KNIGHT ? KNIGHT_BONES[index] : BONES[index];
    }

    Bone bone(Segment segment) {
        return bone(segment.ordinal());
    }

    Segment segment(int index) {
        return SEGMENTS[index];
    }
}
