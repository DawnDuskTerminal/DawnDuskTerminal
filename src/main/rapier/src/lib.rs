use jni::objects::{JClass, JDoubleArray};
use jni::JNIEnv;
use rapier3d_f64::parry::partitioning::Bvh;
use rapier3d_f64::prelude::*;
use std::cell::RefCell;
use std::collections::{BTreeMap, HashMap};
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::sync::atomic::{AtomicI64, Ordering};

mod mother;
mod server;

// 两端均在各自世界的所属线程调用。句柄不含指针，已释放或跨线程访问均会被拒绝。
thread_local! {
    static SCENES: RefCell<HashMap<i64, Scene>> = RefCell::default();
}
static NEXT_ID: AtomicI64 = AtomicI64::new(1);
type Result<T> = std::result::Result<T, &'static str>;

struct Scene {
    world: PhysicsWorld,
    // 场景内全部刚体与地形共用同一整数格局部原点，外部接口仍使用世界坐标。
    origin: Option<Vector>,
    rigs: HashMap<i64, Vec<RigidBodyHandle>>,
    // 按创建次序准备母体，避免并联关节的插入次序依赖散列表。
    mothers: BTreeMap<i64, mother::MotherDamping>,
    terrain: HashMap<[u64; 6], RigidBodyHandle>,
    blocks: HashMap<i64, RigidBodyHandle>,
    block_tree: Bvh,
}

impl Scene {
    fn origin_for(&mut self, reference: Vector) -> Vector {
        *self.origin.get_or_insert_with(|| {
            Vector::new(
                reference.x.floor(),
                reference.y.floor(),
                reference.z.floor(),
            )
        })
    }

    fn local(&self, world: Vector) -> Vector {
        world - self.origin.unwrap_or_else(|| Vector::new(0., 0., 0.))
    }

    fn origin_or_zero(&self) -> Vector {
        self.origin.unwrap_or_else(|| Vector::new(0., 0., 0.))
    }

    fn reset_origin_if_empty(&mut self) {
        if self.rigs.is_empty() && self.terrain.is_empty() && self.blocks.is_empty() {
            self.origin = None;
        }
    }

    fn step(&mut self, hooks: &dyn PhysicsHooks) -> Result<()> {
        for mother in self.mothers.values_mut() {
            mother.prepare(&mut self.world)?;
        }
        self.world.step_with_events(hooks, &());
        Ok(())
    }

    fn remove_rig(&mut self, rig: i64) -> Result<()> {
        let handles = self.rigs.remove(&rig).ok_or("invalid Rapier rig")?;
        self.mothers.remove(&rig);
        for handle in handles {
            self.world.remove_body(handle);
        }
        if !self.terrain.is_empty() {
            self.world.wake_up_all(true);
        }
        self.reset_origin_if_empty();
        Ok(())
    }
}

fn local_box(b: &[f64], origin: Vector) -> [f64; 6] {
    [
        b[0] - origin.x,
        b[1] - origin.y,
        b[2] - origin.z,
        b[3] - origin.x,
        b[4] - origin.y,
        b[5] - origin.z,
    ]
}

fn call<T: Default>(mut env: JNIEnv, f: impl FnOnce(&mut JNIEnv) -> Result<T>) -> T {
    let failure = match catch_unwind(AssertUnwindSafe(|| f(&mut env))) {
        Ok(Ok(t)) => return t,
        Ok(Err(msg)) => msg,
        Err(_) => "Rapier solver panic",
    };
    let _ = env.throw_new("java/lang/IllegalStateException", failure);
    T::default()
}

fn scene<T>(id: i64, f: impl FnOnce(&mut Scene) -> Result<T>) -> Result<T> {
    SCENES.with_borrow_mut(|scenes| f(scenes.get_mut(&id).ok_or("invalid Rapier world")?))
}

fn input(env: &JNIEnv, array: &JDoubleArray, stride: usize) -> Result<Vec<f64>> {
    let n = env.get_array_length(array).map_err(|_| "array length")? as usize;
    if n % stride != 0 || n > 6 * 1_048_576 {
        return Err("invalid Rapier stride");
    }
    let mut data = vec![0.; n];
    env.get_double_array_region(array, 0, &mut data)
        .map_err(|_| "array read")?;
    if data.iter().any(|v| !v.is_finite() || v.abs() > 1e8) {
        return Err("nonfinite or excessive Rapier input");
    }
    Ok(data)
}

fn vec3(p: &[f64]) -> Vector {
    Vector::new(p[0], p[1], p[2])
}
fn quat(p: &[f64]) -> Rotation {
    Rotation::from_xyzw(p[0], p[1], p[2], p[3]).normalize()
}
fn valid_rotation(p: &[f64]) -> bool {
    (p[..4].iter().map(|x| x * x).sum::<f64>() - 1.).abs() < 0.001
}

// 与 RapierSolver 的第 19 项一致。高位区分服务端骨架，低两位保留关节类型。
const RIBBON_BALL: Real = 8.;
const RIBBON_UNIVERSAL: Real = 10.;
const LARGE_RING: Real = 16.;
const RANGER_HINGE: Real = 33.;
const ELITE_HINGE: Real = 65.;

fn valid_joint_limits(j: &[f64]) -> bool {
    let angles = match j[18] {
        1. | RANGER_HINGE | ELITE_HINGE => {
            // 铰链只有一个自由轴。第二轴的首个空位存放摩擦力矩上限（牛·米）。
            if !(0.0..=300.0).contains(&j[14]) || j[15..18] != [0.; 3] {
                return false;
            }
            &j[12..14]
        }
        2. if (0.0..=1.0).contains(&j[16]) && j[17] == 0. => &j[12..16],
        RIBBON_UNIVERSAL if j[16..18] == [0.; 2] => &j[12..16],
        0. | RIBBON_BALL | LARGE_RING | mother::BALL => &j[12..18],
        _ => return false,
    };
    // 弹性关节以绑定角为平衡点，限位必须允许向两侧转动。
    let elastic = matches!(j[18], RIBBON_UNIVERSAL | RIBBON_BALL | LARGE_RING);
    angles.chunks_exact(2).all(|p| {
        -std::f64::consts::PI <= p[0]
            && p[0] <= p[1]
            && p[1] <= std::f64::consts::PI
            && (!elastic || (p[0] < 0. && p[1] > 0.))
    })
}

fn build_joint(j: &[Real]) -> GenericJointBuilder {
    let (locked, free, friction) = match j[18] {
        1. | RANGER_HINGE | ELITE_HINGE => (JointAxesMask::LOCKED_REVOLUTE_AXES, 1, j[14]),
        2. | RIBBON_UNIVERSAL => (
            JointAxesMask::LOCKED_SPHERICAL_AXES | JointAxesMask::ANG_Z,
            2,
            j[16],
        ),
        _ => (JointAxesMask::LOCKED_SPHERICAL_AXES, 3, 0.),
    };
    let rotation = quat(&j[8..]);
    let mut joint = GenericJointBuilder::new(locked)
        .contacts_enabled(false)
        .local_frame1(Pose::from_parts(vec3(&j[2..]), rotation))
        .local_frame2(Pose::from_parts(vec3(&j[5..]), rotation));
    let axes = [JointAxis::AngX, JointAxis::AngY, JointAxis::AngZ];
    for (i, &axis) in axes[..free].iter().enumerate() {
        joint = joint.limits(axis, [j[12 + 2 * i], j[13 + 2 * i]]);
        // 仅有干摩擦时，高速展开的飘带会滞留在限位附近。无人机飘带较长，需要更大的回复力矩。
        // 大弦绕切线扭转时容易反复折转。该轴在 0.4 弧度限位处达到力矩上限，弯曲轴保持较低刚度。
        let spring = match j[18] {
            RIBBON_UNIVERSAL => Some((12., 3., 12.)),
            RIBBON_BALL => Some((24., 3., 24.)),
            LARGE_RING if axis == JointAxis::AngX => Some((750., 12., 300.)),
            LARGE_RING => Some((180., 12., 180.)),
            _ => None,
        };
        if let Some((stiffness, damping, torque)) = spring {
            joint = joint
                .motor_model(axis, MotorModel::ForceBased)
                .motor_position(axis, 0., stiffness, damping)
                .motor_max_force(axis, torque);
        } else if friction > 0. {
            // 零目标角速度、零刚度。Rapier 按求解步长将干摩擦力矩换算为冲量上限。
            joint = joint
                .motor_velocity(axis, 0., Real::MAX)
                .motor_max_force(axis, friction);
        }
    }
    joint
}

const ABI: i32 = 300 + std::mem::size_of::<Real>() as i32;
const _: () = assert!(ABI == 308);

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_abi(
    _: JNIEnv,
    _: JClass,
) -> i32 {
    ABI
}

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_open(
    env: JNIEnv,
    _: JClass,
) -> i64 {
    call(env, |_| {
        let id = NEXT_ID.fetch_add(1, Ordering::Relaxed);
        let mut world = PhysicsWorld::new();
        world.integration_parameters.dt = 1. / 60.;
        world.integration_parameters.num_solver_iterations = 10;
        SCENES.with_borrow_mut(|scenes| {
            scenes.insert(
                id,
                Scene {
                    world,
                    origin: None,
                    rigs: HashMap::new(),
                    mothers: BTreeMap::new(),
                    terrain: HashMap::new(),
                    blocks: HashMap::new(),
                    block_tree: Bvh::new(),
                },
            )
        });
        Ok(id)
    })
}

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_create(
    env: JNIEnv,
    _: JClass,
    id: i64,
    parts: JDoubleArray,
    joints: JDoubleArray,
    gravity_scale: f64,
    linear_drag: f64,
    angular_drag: f64,
    self_collision: jni::sys::jboolean,
) -> i64 {
    call(env, |env| {
        if !(0.0..=1.).contains(&gravity_scale)
            || !(0.0..=100.).contains(&linear_drag)
            || !(0.0..=100.).contains(&angular_drag)
        {
            return Err("invalid Rapier gravity or drag");
        }
        let parts = input(env, &parts, 18)?;
        let joints = input(env, &joints, 19)?;
        let count = parts.len() / 18;
        let size = |v: f64| (1e-6..=128.).contains(&v);
        if !(1..=256).contains(&count)
            || joints.len() / 19 > 256
            || parts.chunks_exact(18).any(|p| {
                !valid_rotation(&p[3..])
                    || p[7..13].iter().any(|v| v.abs() > 1e4)
                    || !size(p[13])
                    || !size(p[14])
                    || !(1e-9..=1e8).contains(&p[16])
                    || !(p[17] == 0. && size(p[15])
                        || p[17] == 1. && p[15].abs() <= 2. * std::f64::consts::TAU)
            })
            || joints.chunks_exact(19).any(|j| {
                j[..2]
                    .iter()
                    .any(|n| *n < 0. || *n as usize >= count || n.fract() != 0.)
                    || j[0] == j[1]
                    || !valid_rotation(&j[8..])
                    || j[2..8].iter().any(|v| v.abs() > 256.)
                    || !valid_joint_limits(j)
            })
        {
            return Err("invalid Rapier rig");
        }
        let has_joint = |kind| joints.chunks_exact(19).any(|j| j[18] == kind);
        let is_mother = has_joint(mother::BALL);
        // 游侠采用 Rapier 的默认表面摩擦系数。与地形接触时取两侧均值 0.65，允许受压的肢体滑动。
        let friction = if has_joint(RANGER_HINGE) { 0.5 } else { 0.8 };
        // 精英的长触手与游侠的接触堆叠会放大约束残差。仅为连通的刚体岛增加求解细分。
        let extra_iterations = if has_joint(RANGER_HINGE) {
            1
        } else if has_joint(ELITE_HINGE) {
            6
        } else {
            0
        };
        if is_mother {
            mother::validate(
                &parts,
                &joints,
                [gravity_scale, linear_drag, angular_drag],
                self_collision == 1,
            )?;
        }
        scene(id, |s| {
            let rig = NEXT_ID.fetch_add(1, Ordering::Relaxed);
            let origin = s.origin_for(vec3(&parts[..3]));
            let mut handles = Vec::with_capacity(count);
            for p in parts.chunks_exact(18) {
                let body = RigidBodyBuilder::dynamic()
                    .user_data(rig as u128)
                    .pose(Pose::from_parts(vec3(p) - origin, quat(&p[3..])))
                    .linvel(vec3(&p[7..]))
                    .angvel(vec3(&p[10..]))
                    .gravity_scale(gravity_scale)
                    .linear_damping(linear_drag)
                    .angular_damping(angular_drag)
                    .additional_solver_iterations(extra_iterations)
                    .ccd_enabled(true);
                // 胶囊的局部滚转只作用于碰撞体，不改变骨段姿态或关节坐标系。
                let mut collider = if p[17] == 0. {
                    ColliderBuilder::cuboid(p[13], p[14], p[15])
                } else {
                    ColliderBuilder::capsule_y(p[14], p[13]).rotation(Vector::Z * p[15])
                }
                .mass(p[16])
                .friction(friction);
                if self_collision == 0 {
                    collider = collider.active_hooks(ActiveHooks::FILTER_CONTACT_PAIRS);
                }
                handles.push(s.world.insert(body, collider).0);
            }
            let mut mother = is_mother.then(|| mother::MotherDamping::new(&mut s.world, &handles));
            for j in joints.chunks_exact(19) {
                let joint = build_joint(j);
                let (parent, child) = (handles[j[0] as usize], handles[j[1] as usize]);
                if let Some(damping) = &mut mother {
                    damping.insert(&mut s.world, parent, child, joint);
                } else {
                    s.world.insert_impulse_joint(parent, child, joint);
                }
            }
            if let Some(damping) = mother {
                s.mothers.insert(rig, damping);
            }
            s.rigs.insert(rig, handles);
            Ok(rig)
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_step(
    env: JNIEnv,
    _: JClass,
    id: i64,
    terrain: JDoubleArray,
) {
    call(env, |env| {
        let boxes = input(env, &terrain, 6)?;
        if boxes.chunks_exact(6).any(|b| !server::valid_box(b)) {
            return Err("invalid Rapier terrain");
        }
        scene(id, |s| {
            if let Some(b) = boxes.chunks_exact(6).next() {
                s.origin_for((vec3(&b[..3]) + vec3(&b[3..])) * 0.5);
            }
            let origin = s.origin_or_zero();
            let mut next = HashMap::new();
            let mut changed = false;
            for b in boxes.chunks_exact(6) {
                let local = local_box(b, origin);
                let key = std::array::from_fn(|i| local[i].to_bits());
                if next.contains_key(&key) {
                    continue;
                }
                let handle = s.terrain.remove(&key).unwrap_or_else(|| {
                    changed = true;
                    s.insert_box(&local)
                });
                next.insert(key, handle);
            }
            for handle in s.terrain.values() {
                changed = true;
                s.world.remove_body(*handle);
            }
            s.terrain = next;
            if changed {
                s.world.wake_up_all(true);
            }
            for _ in 0..3 {
                s.step(&())?;
            }
            s.reset_origin_if_empty();
            Ok(())
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_read(
    env: JNIEnv,
    _: JClass,
    id: i64,
    rig: i64,
    output: JDoubleArray,
) -> i32 {
    call(env, |env| {
        scene(id, |s| {
            let handles = s.rigs.get(&rig).ok_or("invalid Rapier rig")?;
            let n = env.get_array_length(&output).map_err(|_| "array length")? as usize;
            let full = n == handles.len() * 19;
            if !full && n != handles.len() * 7 {
                return Err("invalid Rapier output size");
            }
            let origin = s.origin_or_zero();
            let mut data = Vec::with_capacity(n);
            let mut sleeping = true;
            for handle in handles {
                let body = &s.world.bodies[*handle];
                sleeping &= body.is_sleeping();
                data.extend((body.translation() + origin).to_array());
                data.extend(body.rotation().to_array());
                if full {
                    data.extend(body.linvel().to_array());
                    data.extend(body.angvel().to_array());
                    let bounds = s.shape(*handle).bounds;
                    data.extend((bounds.mins + origin).to_array());
                    data.extend((bounds.maxs + origin).to_array());
                }
            }
            if data.iter().any(|v| !v.is_finite())
                || data
                    .chunks_exact(n / handles.len())
                    .any(|p| !valid_rotation(&p[3..]))
            {
                return Err("invalid Rapier output");
            }
            env.set_double_array_region(&output, 0, &data)
                .map_err(|_| "array write")?;
            Ok(i32::from(sleeping))
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_remove(
    env: JNIEnv,
    _: JClass,
    id: i64,
    rig: i64,
) {
    call(env, |_| scene(id, |s| s.remove_rig(rig)))
}

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_close(
    env: JNIEnv,
    _: JClass,
    id: i64,
) {
    call(env, |_| {
        SCENES.with_borrow_mut(|scenes| scenes.remove(&id).map(drop).ok_or("invalid Rapier world"))
    });
}
