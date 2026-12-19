use super::*;

pub(super) const BALL: Real = 3.;
const TRUNK2: usize = 13;
const JOINTS: usize = 34;
const TWIST: Real = 0.6;
const SWING: Real = 1.3;
const AXES: [JointAxis; 3] = [JointAxis::AngX, JointAxis::AngY, JointAxis::AngZ];

// 标记属于整具母体。客户端按身高缩放盒与锚点，但质量、段序、分支和限位与服务端相同。
pub(super) fn validate(
    parts: &[Real],
    joints: &[Real],
    motion: [Real; 3],
    self_collision: bool,
) -> Result<()> {
    if parts.len() != (JOINTS + 1) * 18
        || joints.len() != JOINTS * 19
        || motion != [0.5, 0.9, 1.4]
        || !self_collision
    {
        return Err("invalid Rapier mother rig");
    }
    for (i, p) in parts.chunks_exact(18).enumerate() {
        let mass = match i {
            0 => 600.,
            TRUNK2 => 21.,
            14 => 9.,
            _ => 6.,
        };
        if p[16] != mass || p[17] != 0. {
            return Err("invalid Rapier mother part");
        }
    }
    // 服务端的轴序为 Y、Z、X，客户端为负 Y、X、Z。两端均以第一轴为扭转轴。
    let frame = quat(&joints[8..]);
    let aligned = |x: Vector, y: Vector| {
        (frame * Vector::X - x).length() < 1e-12 && (frame * Vector::Y - y).length() < 1e-12
    };
    if !aligned(Vector::Y, Vector::Z) && !aligned(-Vector::Y, Vector::X) {
        return Err("invalid Rapier mother frame");
    }
    for (i, j) in joints.chunks_exact(19).enumerate() {
        let child = i + 1;
        let parent = match child {
            1 | 4 | 7 | 10 | TRUNK2 => 0,
            15 | 19 | 23 | 27 | 31 => 14,
            _ => child - 1,
        };
        if j[0] != parent as Real
            || j[1] != child as Real
            || j[8..12] != joints[8..12]
            || j[12..] != [-TWIST, TWIST, -SWING, SWING, -SWING, SWING, BALL]
        {
            return Err("invalid Rapier mother joint");
        }
    }
    Ok(())
}

// 按子段顺序保存原球关节与可选的并联阻尼器。两者均由 Rapier 随刚体移除。
pub(super) struct MotherDamping {
    trunk: RigidBodyHandle,
    joints: Vec<(ImpulseJointHandle, Option<ImpulseJointHandle>)>,
}

impl MotherDamping {
    pub(super) fn new(world: &mut PhysicsWorld, parts: &[RigidBodyHandle]) -> Self {
        // 长腿末端在重载后对约束残差敏感。仅在中柱请求细分与额外的速度迭代。
        // Rapier 对接触或关节连通的刚体取最大增量，不改变世界的迭代预算。
        let trunk = &mut world.bodies[parts[TRUNK2]];
        trunk.set_additional_solver_iterations(22);
        trunk.set_additional_pgs_iterations(2);
        Self {
            trunk: parts[TRUNK2],
            joints: Vec::with_capacity(JOINTS),
        }
    }

    pub(super) fn insert(
        &mut self,
        world: &mut PhysicsWorld,
        parent: RigidBodyHandle,
        child: RigidBodyHandle,
        mut joint: GenericJointBuilder,
    ) {
        // 从头部经中柱至中央足端的六个关节承担整具载荷，摩擦力矩上限按每轴牛·米计。
        let torque = match self.joints.len() + 1 {
            TRUNK2 | 14 | 31..=34 => 1067.,
            _ => 533.,
        };
        for axis in AXES {
            joint = joint
                .motor_velocity(axis, 0., Real::MAX)
                .motor_max_force(axis, torque);
        }
        let handle = world.insert_impulse_joint(parent, child, joint);
        self.joints.push((handle, None));
    }

    pub(super) fn prepare(&mut self, world: &mut PhysicsWorld) -> Result<()> {
        let params = &world.integration_parameters;
        let speed_tolerance = params.allowed_linear_error() * params.inv_dt();
        let mut refine = true;
        let joints = &mut world.impulse_joints;
        for (i, (handle, slot)) in self.joints.iter_mut().enumerate() {
            let bearing = joints.get(*handle).ok_or("missing mother BALL")?;
            let (parent, child) = (bearing.body1(), bearing.body2());
            let (a, b) = (&world.bodies[parent], &world.bodies[child]);
            if a.is_sleeping() && b.is_sleeping() {
                continue;
            }
            refine = refine && b.linvel().length_squared() < speed_tolerance * speed_tolerance;
            let base = &bearing.data;
            let inv = (*a.rotation() * base.local_frame1.rotation).conjugate();
            let q = inv * (*b.rotation() * base.local_frame2.rotation);
            let q = if q.w < 0.0 { -q } else { q };
            let projected = |x: Real| (2.0 * x.atan2(q.w)).abs();
            let ratio = (projected(q.x) / TWIST)
                .max(projected(q.y) / SWING)
                .max(projected(q.z) / SWING);
            // 在限位行程的最后 35% 逐渐增加黏阻。四臂的十二段另在快速相对旋转时耗能。
            let ramp = ((ratio - 0.65) / (1.0 - 0.65)).clamp(0.0, 1.0);
            // 中央足触地前的相对角速接近零，冲击却能在同一子步内使末两节反向屈曲。
            // 四节均须在受力前接入黏阻。头部与中柱间仅对两根摆轴补充黏阻，系数以牛·米·秒／弧度计。
            let viscous = match i + 1 {
                1..=12 if (inv * (b.angvel() - a.angvel())).length() > 0.3 => 600.0,
                31..=34 => 300.0,
                _ => 0.0,
            };
            let damping = viscous + 24000.0 * ramp * ramp;
            let swing = if i + 1 == TRUNK2 { 6000.0 } else { 0.0 };
            if damping == 0.0 && swing == 0.0 && slot.is_none() {
                continue;
            }

            // 并联电机只施加有限黏性力矩，不增加锚点、锁轴或限位。停用时保留句柄，力矩上限归零。
            let mut damper = GenericJoint::new(JointAxesMask::empty());
            damper.local_frame1 = base.local_frame1;
            damper.local_frame2 = base.local_frame2;
            damper.set_contacts_enabled(base.contacts_enabled);
            for axis in AXES {
                let damping = if axis == JointAxis::AngX {
                    damping
                } else {
                    damping + swing
                };
                damper.set_motor_model(axis, MotorModel::ForceBased);
                damper.set_motor_velocity(axis, 0.0, damping.max(1.0e-6));
                damper.set_motor_max_force(axis, if damping > 0.0 { 6000.0 } else { 0.0 });
            }
            if let Some(id) = *slot {
                joints
                    .get_mut(id, false)
                    .ok_or("missing mother dashpot")?
                    .data = damper;
            } else {
                *slot = Some(joints.insert(parent, child, damper, false));
            }
        }
        // 各子段的预计单步平移均小于接触容差时，额外迭代一次以减小长腿放大的接触残差。
        let iterations = if refine { 3 } else { 2 };
        let trunk = &world.bodies[self.trunk];
        if !trunk.is_sleeping() && trunk.additional_pgs_iterations() != iterations {
            world.bodies[self.trunk].set_additional_pgs_iterations(iterations);
        }
        Ok(())
    }
}
