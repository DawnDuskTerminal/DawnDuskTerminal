package com.dawnduskterminal.modules.creature.jolt.isolated;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.Bone;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.Box;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.Capsule;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.Joint;
import com.dawnduskterminal.modules.creature.entity.RagdollSolver;
import com.github.stephengold.joltjni.Body;
import com.github.stephengold.joltjni.BodyCreationSettings;
import com.github.stephengold.joltjni.BoxShape;
import com.github.stephengold.joltjni.CapsuleShape;
import com.github.stephengold.joltjni.CollisionGroup;
import com.github.stephengold.joltjni.GroupFilterTable;
import com.github.stephengold.joltjni.MassProperties;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RotatedTranslatedShape;
import com.github.stephengold.joltjni.Shape;
import com.github.stephengold.joltjni.SixDofConstraint;
import com.github.stephengold.joltjni.SixDofConstraintSettings;
import com.github.stephengold.joltjni.TwoBodyConstraint;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EAxis;
import com.github.stephengold.joltjni.enumerate.EConstraintSpace;
import com.github.stephengold.joltjni.enumerate.EMotionQuality;
import com.github.stephengold.joltjni.enumerate.EMotionType;
import com.github.stephengold.joltjni.enumerate.EMotorState;
import com.github.stephengold.joltjni.enumerate.EOverrideMassProperties;
import com.github.stephengold.joltjni.enumerate.ESpringMode;
import com.github.stephengold.joltjni.enumerate.ESwingType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

final class JoltRig implements RagdollSolver.Rig {
    private static final float RIBBON_FRICTION_TORQUE = 2.4f;

    private final JoltWorld world;
    private final RagdollSkeleton skeleton;
    private final Body[] bodies;
    private double mass;
    private final int velocitySteps;
    private final int positionSteps;
    private final List<TwoBodyConstraint> joints = new ArrayList<>();
    private final boolean[][] adjacent;
    private boolean ready;
    private boolean closed;

    JoltRig(JoltWorld world, RagdollSkeleton skeleton) {
        this.world = world;
        this.skeleton = skeleton;
        // 每个连通岛采用所含刚体与约束的最大迭代数，不改变无接触的其他体型。
        if (skeleton == RagdollSkeleton.GHAST_ELITE || skeleton == RagdollSkeleton.GHAYELLIUPITER) {
            velocitySteps = 96;
            positionSteps = 16;
        } else if (skeleton.ring()) {
            velocitySteps = 24;
            positionSteps = skeleton.size() == 8 ? 16 : 24;
        } else if (skeleton == RagdollSkeleton.GHAST_FRUITY || skeleton == RagdollSkeleton.GHASBIGAIL) {
            velocitySteps = 64;
            positionSteps = 48;
        } else {
            velocitySteps = 10;
            positionSteps = 8;
        }
        bodies = new Body[skeleton.size()];
        adjacent = new boolean[bodies.length][bodies.length];
    }

    void initialize(int group, Vec3 origin, Quaternionf facing, Vec3 velocity, Vec3 spin) {
        // 以质心为转动中心，使倾倒不产生额外平移动量，关节两端在首步具有相同速度。
        Vector3f sum = new Vector3f();
        float total = 0;
        for (int i = 0; i < bodies.length; i++) {
            Bone bone = skeleton.bone(i);
            float mass = (float) bone.shape().mass();
            sum.add(bone.x() * mass, bone.y() * mass, bone.z() * mass);
            total += mass;
        }
        this.mass = total;
        sum.div(total).rotate(facing);
        Vec3 pivot = new Vec3(sum.x, sum.y, sum.z);
        try (var filter = new GroupFilterTable(bodies.length)) {
            for (Joint joint : skeleton.joints()) {
                int a = skeleton.index(joint.parent());
                int b = skeleton.index(joint.child());
                adjacent[a][b] = adjacent[b][a] = true;
            }
            for (int i = 0; i < bodies.length; i++) {
                for (int j = 0; j < i; j++) if (!collides(i, j)) filter.disableCollision(j, i);
                Bone bone = skeleton.bone(i);
                var offset = new Vector3f(bone.x(), bone.y(), bone.z()).rotate(facing);
                var center = world.localPosition(origin.add(offset.x, offset.y, offset.z));
                try (var shape = shape(bone);
                        var collision = new CollisionGroup(filter, group, i);
                        var mass = new MassProperties();
                        var settings = new BodyCreationSettings(
                                shape, center, rotation(facing), EMotionType.Dynamic, JoltWorld.DYNAMIC)) {
                    settings.setCollisionGroup(collision);
                    settings.setNumVelocityStepsOverride(velocitySteps);
                    settings.setNumPositionStepsOverride(positionSteps);
                    settings.setOverrideMassProperties(EOverrideMassProperties.CalculateInertia);
                    settings.setMassPropertiesOverride(
                            mass.setMass((float) bone.shape().mass()));
                    settings.setMaxAngularVelocity(24);
                    settings.setFriction(skeleton.groupSleep() ? 0.55f : 0.95f);
                    if (skeleton.floating()) {
                        // 只调整本具遗体，保留来源生物的初速度及相邻地面遗体的正常重力。
                        settings.setGravityFactor((float) RagdollSkeleton.FLOATING_GRAVITY_SCALE);
                        settings.setLinearDamping((float) RagdollSkeleton.FLOATING_LINEAR_DRAG);
                        settings.setAngularDamping((float) RagdollSkeleton.FLOATING_ANGULAR_DRAG);
                    }
                    if (skeleton.rangerRig() || skeleton == RagdollSkeleton.LIVING_ARMOR) {
                        settings.setFriction(i >= 6 ? 1.4f : 0.7f);
                        settings.setRestitution(0.12f);
                    }
                    if (skeleton.rangerRig()) {
                        // 高速碰撞时，单步位移可超过小腿半径，须沿运动路径检测首次接触。
                        settings.setMotionQuality(EMotionQuality.LinearCast);
                        // 按绕端点转动的匀质杆估算头部与腿段的有效惯量，减小偏心冲击对关节误差的放大。
                        if (bone.shape() instanceof Capsule && !bone.limb()) settings.setInertiaMultiplier(4);
                    } else if (skeleton == RagdollSkeleton.LIVING_ARMOR) {
                        // 沿用活体盔甲在原求解器中每子步 2% 与 6.5% 的衰减，换算为每秒系数。
                        settings.setLinearDamping(1.2f);
                        settings.setAngularDamping(3.9f);
                    } else if (skeleton == RagdollSkeleton.GHAST_ELITE && bone.limb()) {
                        // 缓降时足端需要沿台阶滑至稳定支点，承托其他遗体的主体仍保留原有摩擦。
                        settings.setFriction(0.15f);
                    } else if ((skeleton == RagdollSkeleton.GHAST_FRUITY || skeleton == RagdollSkeleton.GHASBIGAIL)
                            && bone.limb()) {
                        settings.setInertiaMultiplier(4);
                        settings.setFriction(0.45f);
                    }
                    Vec3 linear = velocity.add(spin.cross(new Vec3(offset.x, offset.y, offset.z).subtract(pivot)));
                    settings.setLinearVelocity((float) linear.x, (float) linear.y, (float) linear.z);
                    settings.setAngularVelocity((float) spin.x, (float) spin.y, (float) spin.z);
                    bodies[i] = world.add(settings, new JoltWorld.Part(this, i));
                }
            }
        }
        for (Joint joint : skeleton.joints()) join(joint);
        ready = true;
    }

    /** 多足支撑时只耗散整体滚动，不对关节相对运动施加阻力。动态支撑受等大反向力。 */
    void dampRolling() {
        // 恶果自转着地时，锚点较低的两条飘带先承重。主体绕支点摆动会使质心持续横移。
        if ((skeleton != RagdollSkeleton.GHAST_ELITE && skeleton != RagdollSkeleton.GHAST_FRUITY) || sleeping()) return;
        for (var hit : obstacles()) {
            if (hit.normal().y >= -0.6) continue;
            JoltRig support = (JoltRig) hit.other();
            double damping = skeleton.limbDamping().angular();
            Vec3 relative = centerVelocity();
            double fraction = 1;
            if (support != null) {
                relative = relative.subtract(support.centerVelocity());
                fraction = support.mass / (mass + support.mass);
                support.accelerateHorizontally(relative.scale(damping * (1 - fraction)));
            } else {
                // 固定地形上的摆动频率随重力的平方根变化；动态支撑仍须耗散两具遗体的相对运动。
                damping *= Math.sqrt(RagdollSkeleton.FLOATING_GRAVITY_SCALE);
            }
            accelerateHorizontally(relative.scale(-damping * fraction));
            return;
        }
    }

    private Vec3 centerVelocity() {
        Vec3 momentum = Vec3.ZERO;
        for (int i = 0; i < bodies.length; i++) {
            momentum = momentum.add(JoltWorld.vector(bodies[i].getLinearVelocity())
                    .scale(skeleton.bone(i).shape().mass()));
        }
        return momentum.scale(1 / mass);
    }

    private void accelerateHorizontally(Vec3 acceleration) {
        for (int i = 0; i < bodies.length; i++) {
            double m = skeleton.bone(i).shape().mass();
            bodies[i].addForce((float) (m * acceleration.x), 0, (float) (m * acceleration.z));
        }
    }

    boolean collides(int a, int b) {
        return a != b && skeleton.selfCollision() && !adjacent[a][b];
    }

    private static Quat rotation(Quaternionf q) {
        return new Quat(q.x, q.y, q.z, q.w);
    }

    private static Shape shape(Bone bone) {
        if (bone.shape() instanceof Box box) {
            // 圆角内收，保留各轴的外尺寸。浅接触采用分离轴求距，避免锐边与平面近乎重合时法向翻转。
            return new BoxShape(
                    (float) box.width() / 2, (float) box.height() / 2, (float) box.depth() / 2, 2 * JoltWorld.SLOP);
        }
        Capsule c = (Capsule) bone.shape();
        try (var capsule = new CapsuleShape((float) c.length() / 2, (float) c.radius())) {
            return new RotatedTranslatedShape(
                    new com.github.stephengold.joltjni.Vec3(0, 0, 0),
                    rotation(new Quaternionf().rotationZ((float) c.roll())),
                    capsule);
        }
    }

    private void join(Joint joint) {
        int a = skeleton.index(joint.parent());
        int b = skeleton.index(joint.child());
        Bone parent = skeleton.bone(a), child = skeleton.bone(b);
        boolean hip = skeleton.rangerRig()
                && (joint.child().equals(Segment.LEFT_THIGH) || joint.child().equals(Segment.RIGHT_THIGH));
        try (var settings = new SixDofConstraintSettings()) {
            settings.setNumVelocityStepsOverride(velocitySteps);
            settings.setNumPositionStepsOverride(positionSteps);
            settings.setSpace(EConstraintSpace.LocalToBodyCom);
            settings.setPosition1(joint.x() - parent.x(), joint.y() - parent.y(), joint.z() - parent.z());
            settings.setPosition2(joint.x() - child.x(), joint.y() - child.y(), joint.z() - child.z());
            settings.setSwingType(ESwingType.Pyramid);
            for (int i = 0; i < 6; i++) settings.makeFixedAxis(i);
            if (joint.kind() == RagdollSkeleton.JointKind.RING || joint.kind() == RagdollSkeleton.JointKind.BALL) {
                Vector3f tangent = joint.kind() == RagdollSkeleton.JointKind.BALL
                        ? new Vector3f(0, 1, 0)
                        : new Vector3f(child.x() - parent.x(), child.y() - parent.y(), 0).normalize();
                if (joint.kind() == RagdollSkeleton.JointKind.BALL) {
                    // 母体长肢与无人机飘带的质量及力臂不同。分别耗散转身落地后的关节摆动，保留初始角速度。
                    float torque = skeleton == RagdollSkeleton.GHAYELLIUPITER ? 96 : RIBBON_FRICTION_TORQUE;
                    settings.setMaxFriction(EAxis.RotationX, torque);
                    settings.setMaxFriction(EAxis.RotationY, torque);
                    settings.setMaxFriction(EAxis.RotationZ, torque);
                }
                settings.setAxisX1(tangent.x, tangent.y, 0);
                settings.setAxisX2(tangent.x, tangent.y, 0);
                settings.setAxisY1(0, 0, 1);
                settings.setAxisY2(0, 0, 1);
                settings.setLimitedAxis(EAxis.RotationX, (float) -joint.limit1(), (float) joint.limit1());
                settings.setLimitedAxis(EAxis.RotationY, (float) -joint.limit2(), (float) joint.limit2());
                settings.setLimitedAxis(EAxis.RotationZ, (float) -joint.limit2(), (float) joint.limit2());
            } else if (joint.kind() == RagdollSkeleton.JointKind.HINGE) {
                if (joint.axes() == RagdollSkeleton.JointAxes.Z_THEN_Y) {
                    settings.setAxisX1(0, 0, 1);
                    settings.setAxisX2(0, 0, 1);
                }
                if (skeleton == RagdollSkeleton.GHAST_ELITE) {
                    int link = (b - 1) % 3;
                    // 触手水平展开时，三处铰链承受的静态重力矩依次约为 54、21、4.4 牛·米。
                    // 摩擦按力矩设置，由 Jolt 乘以子步时长；碰撞仍能克服阻力使关节摆动。
                    float torque = joint.axes() == RagdollSkeleton.JointAxes.Z_THEN_Y
                            ? (link == 0 ? 300 : link == 1 ? 120 : 25)
                            : (link == 0 ? 10 : link == 1 ? 5 : 1);
                    settings.setMaxFriction(EAxis.RotationX, torque);
                } else settings.setMaxFriction(EAxis.RotationX, 0.16f);
                // 骨架表按父段相对子段的铰链角记录，Jolt 则取子段相对父段的转角。
                settings.setLimitedAxis(EAxis.RotationX, (float) -joint.limit2(), (float) -joint.limit1());
            } else {
                // Jolt 的相对旋转为 swing * twist，因此以骨架的第二轴为扭转轴。
                boolean ribbon = joint.axes() == RagdollSkeleton.JointAxes.X_THEN_Z;
                settings.setAxisX1(0, ribbon ? 0 : 1, ribbon ? 1 : 0);
                settings.setAxisX2(0, ribbon ? 0 : 1, ribbon ? 1 : 0);
                if (ribbon) {
                    settings.setMaxFriction(EAxis.RotationX, RIBBON_FRICTION_TORQUE);
                    settings.setMaxFriction(EAxis.RotationY, RIBBON_FRICTION_TORQUE);
                } else {
                    if (hip) {
                        // 屈膝承重时，髋部轴向扭转会使小腿侧倒。仅在该轴设置回到绑定角的被动扭簧。
                        // 刚度按体重与约 0.45 米的腿段长估算，阻尼按屈膝时小腿的等效惯量估算。
                        settings.getMotorSettings(EAxis.RotationX)
                                .getSpringSettings()
                                .setMode(ESpringMode.StiffnessAndDamping)
                                .setStiffness(47)
                                .setDamping(4.3f);
                    } else settings.setMaxFriction(EAxis.RotationX, 0.1f);
                    settings.setMaxFriction(EAxis.RotationY, 0.1f);
                }
                settings.setAxisY1(1, 0, 0);
                settings.setAxisY2(1, 0, 0);
                settings.setLimitedAxis(EAxis.RotationX, (float) -joint.limit2(), (float) joint.limit2());
                settings.setLimitedAxis(EAxis.RotationY, (float) -joint.limit1(), (float) joint.limit1());
            }
            var constraint = settings.create(bodies[a], bodies[b]);
            try {
                if (hip) ((SixDofConstraint) constraint).setMotorState(EAxis.RotationX, EMotorState.Position);
                world.system.addConstraint(constraint);
            } catch (RuntimeException | Error failure) {
                constraint.close();
                throw failure;
            }
            joints.add(constraint);
        }
    }

    @Override
    public Vec3 position(int index) {
        Vec3 center = world.worldPosition(bodies[index].getPosition());
        if (!Double.isFinite(center.lengthSqr())) throw new IllegalStateException("分段位置无效：" + index);
        return center;
    }

    @Override
    public Quaternionf rotation(int index) {
        Quat q = bodies[index].getRotation();
        var rotation = new Quaternionf(q.getX(), q.getY(), q.getZ(), q.getW());
        if (!(Math.abs(rotation.lengthSquared() - 1) < 0.001)) throw new IllegalStateException("分段旋转无效：" + index);
        return rotation;
    }

    @Override
    public void place(int index, Vec3 center, Quaternionf rotation) {
        world.bodies.setPositionAndRotation(
                bodies[index].getId(), world.localPosition(center), rotation(rotation), EActivation.Activate);
    }

    @Override
    public void pull(int index, Vec3 desired, double maxDelta) {
        Body body = bodies[index];
        Vec3 delta = desired.subtract(JoltWorld.vector(body.getLinearVelocity()));
        double speed = delta.length();
        if (!Double.isFinite(speed)) throw new IllegalStateException("分段速度无效：" + index);
        if (speed < 1e-8) return;
        double mass = skeleton.bone(index).shape().mass();
        double change = Math.min(speed, maxDelta);
        Vec3 impulse = world.limitPush(body, delta.scale(mass * change / speed), mass, change);
        if (impulse.lengthSqr() < 1e-16) return;
        if (sleeping()) wake();
        world.bodies.addImpulse(body.getId(), (float) impulse.x, (float) impulse.y, (float) impulse.z);
    }

    @Override
    public void addVelocity(int index, Vec3 linear, Vec3 angular) {
        Body body = bodies[index];
        Vec3 v = JoltWorld.vector(body.getLinearVelocity()).add(linear);
        Vec3 w = JoltWorld.vector(body.getAngularVelocity()).add(angular);
        body.setLinearVelocity((float) v.x, (float) v.y, (float) v.z);
        body.setAngularVelocityClamped((float) w.x, (float) w.y, (float) w.z);
    }

    @Override
    public void push(RagdollSolver.Contact contact, double speed, double share) {
        double delta = speed - contact.velocity().dot(contact.normal());
        if (!(delta > 0)) return;
        Body body = bodies[contact.part()];
        double partMass = skeleton.bone(contact.part()).shape().mass();
        Vec3 impulse = world.limitPush(body, contact.normal().scale(delta * partMass), partMass, speed)
                .scale(share);
        double magnitude = impulse.length();
        if (magnitude < 1e-8) return;
        // 偏心推压还会产生角速度。按单位冲量的平动与转动动能之和折算，避免额外注入旋转能量。
        Vec3 arm = contact.point().subtract(position(contact.part())).cross(impulse.scale(1 / magnitude));
        var torque = new com.github.stephengold.joltjni.Vec3(arm.x, arm.y, arm.z);
        try (var inverse = world.bodies.getInverseInertia(body.getId())) {
            impulse = impulse.scale(1 / Math.sqrt(1 + partMass * torque.dot(inverse.multiply3x3(torque))));
        }
        if (sleeping()) wake();
        var point = world.localPosition(contact.point());
        world.bodies.addImpulse(
                body.getId(),
                (float) impulse.x,
                (float) impulse.y,
                (float) impulse.z,
                point.xx(),
                point.yy(),
                point.zz());
    }

    @Override
    public boolean clearPlacement() {
        for (int i = 0; i < bodies.length; i++) {
            if (world.overlap(this, i, bodies[i], false, true) > JoltWorld.SLOP) return false;
        }
        return true;
    }

    @Override
    public boolean canRestore() {
        for (int i = 0; i < bodies.length; i++) {
            if (!(world.overlap(this, i, bodies[i], false, true) < 0.02)) return false;
        }
        return true;
    }

    @Override
    public double overlap(boolean corpses) {
        double depth = 0;
        for (int i = 0; i < bodies.length; i++)
            depth = Math.max(depth, world.overlap(this, i, bodies[i], corpses, false));
        return depth;
    }

    @Override
    public boolean hasCorpseContact() {
        return world.mayContact(this, bodies) && overlap(true) > 0;
    }

    @Override
    public List<RagdollSolver.Obstacle> obstacles() {
        var result = new ArrayList<RagdollSolver.Obstacle>();
        for (var body : bodies) world.obstacles(this, body, result);
        return result;
    }

    @Override
    public boolean sleeping() {
        for (var body : bodies) if (body.isActive()) return false;
        return true;
    }

    @Override
    public void wake() {
        if (!closed) for (var body : bodies) world.bodies.activateBody(body.getId());
    }

    @Override
    public void load(RagdollSolver.Contact contact, double weight) {
        Body body = bodies[contact.part()];
        if (body.isActive()) {
            double mass = skeleton.bone(contact.part()).shape().mass();
            world.load(body, contact.point(), weight, mass);
        }
    }

    /** 由双精度质心与局部形状计算边界。Jolt 的宽相包围盒使用单精度，远处不能用于接地断言。 */
    @Override
    public AABB bounds() {
        AABB result = null;
        for (int i = 0; i < bodies.length; i++) {
            Vec3 p = position(i);
            Quaternionf q = rotation(i);
            Vector3f half;
            if (skeleton.bone(i).shape() instanceof Box box) {
                half = new Vector3f((float) box.width() / 2, 0, 0)
                        .rotate(q)
                        .absolute()
                        .add(new Vector3f(0, (float) box.height() / 2, 0)
                                .rotate(q)
                                .absolute())
                        .add(new Vector3f(0, 0, (float) box.depth() / 2)
                                .rotate(q)
                                .absolute());
            } else {
                Capsule c = (Capsule) skeleton.bone(i).shape();
                float radius = (float) c.radius();
                half = new Vector3f(0, (float) c.length() / 2, 0)
                        .rotate(q.rotateZ((float) c.roll()))
                        .absolute()
                        .add(radius, radius, radius);
            }
            AABB part = AABB.ofSize(p, half.x * 2, half.y * 2, half.z * 2);
            result = result == null ? part : result.minmax(part);
        }
        return result;
    }

    @Override
    public void close() {
        if (closed) return;
        AABB old = ready ? bounds() : null;
        destroy();
        world.removed(this, old);
    }

    void destroy() {
        if (closed) return;
        closed = true;
        for (var joint : joints) {
            world.system.removeConstraint(joint);
            joint.close();
        }
        for (Body body : bodies) if (body != null) world.remove(body);
    }
}
