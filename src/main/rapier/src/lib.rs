use jni::objects::{JClass, JDoubleArray};
use jni::JNIEnv;
use rapier3d_f64::prelude::*;
use std::cell::RefCell;
use std::collections::HashMap;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::sync::atomic::{AtomicI64, Ordering};

// JNI 仅在客户端世界所属线程调用。句柄不含指针，已释放或跨线程访问均会被拒绝。
thread_local! {
    static SCENES: RefCell<HashMap<i64, Scene>> = RefCell::default();
}
static NEXT_ID: AtomicI64 = AtomicI64::new(1);
type Result<T> = std::result::Result<T, &'static str>;

struct Scene {
    world: PhysicsWorld,
    rigs: HashMap<i64, Vec<RigidBodyHandle>>,
    terrain: HashMap<[u64; 6], RigidBodyHandle>,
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
    if n % stride != 0 {
        return Err("invalid Rapier stride");
    }
    let mut data = vec![0.; n];
    env.get_double_array_region(array, 0, &mut data)
        .map_err(|_| "array read")?;
    if data.iter().any(|v| !v.is_finite()) {
        return Err("nonfinite Rapier input");
    }
    Ok(data)
}

fn vec3(p: &[f64]) -> Vector {
    Vector::new(p[0], p[1], p[2])
}
fn quat(p: &[f64]) -> Rotation {
    Rotation::from_xyzw(p[0], p[1], p[2], p[3]).normalize()
}

const ABI: i32 = 200 + std::mem::size_of::<Real>() as i32;
const _: () = assert!(ABI == 208);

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
                    rigs: HashMap::new(),
                    terrain: HashMap::new(),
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
) -> i64 {
    call(env, |env| {
        if !(0.0..=1.0).contains(&gravity_scale)
            || !linear_drag.is_finite()
            || linear_drag < 0.
            || !angular_drag.is_finite()
            || angular_drag < 0.
        {
            return Err("invalid Rapier gravity or drag");
        }
        let parts = input(env, &parts, 17)?;
        let joints = input(env, &joints, 19)?;
        let count = parts.len() / 17;
        if count == 0
            || parts
                .chunks_exact(17)
                .any(|p| p[13..].iter().any(|v| *v <= 0.) || !quat(&p[3..]).is_finite())
            || joints.chunks_exact(19).any(|j| {
                j[..2]
                    .iter()
                    .any(|n| *n < 0. || *n as usize >= count || n.fract() != 0.)
                    || j[0] == j[1]
                    || !quat(&j[8..]).is_finite()
            })
        {
            return Err("invalid Rapier rig");
        }
        scene(id, |s| {
            let mut handles = Vec::with_capacity(count);
            for p in parts.chunks_exact(17) {
                let body = RigidBodyBuilder::dynamic()
                    .pose(Pose::from_parts(vec3(p), quat(&p[3..])))
                    .linvel(vec3(&p[7..]))
                    .angvel(vec3(&p[10..]))
                    .gravity_scale(gravity_scale)
                    .linear_damping(linear_drag)
                    .angular_damping(angular_drag)
                    .ccd_enabled(true);
                let collider = ColliderBuilder::cuboid(p[13], p[14], p[15])
                    .mass(p[16])
                    .friction(0.8);
                handles.push(s.world.insert(body, collider).0);
            }
            for j in joints.chunks_exact(19) {
                let hinge = j[18] != 0.;
                let axes = if hinge {
                    JointAxesMask::LOCKED_REVOLUTE_AXES
                } else {
                    JointAxesMask::LOCKED_SPHERICAL_AXES
                };
                let rotation = quat(&j[8..]);
                let mut joint = GenericJointBuilder::new(axes)
                    .contacts_enabled(false)
                    .local_frame1(Pose::from_parts(vec3(&j[2..]), rotation))
                    .local_frame2(Pose::from_parts(vec3(&j[5..]), rotation))
                    .limits(JointAxis::AngX, [j[12], j[13]]);
                if !hinge {
                    joint = joint
                        .limits(JointAxis::AngY, [j[14], j[15]])
                        .limits(JointAxis::AngZ, [j[16], j[17]]);
                }
                s.world
                    .insert_impulse_joint(handles[j[0] as usize], handles[j[1] as usize], joint);
            }
            let rig = NEXT_ID.fetch_add(1, Ordering::Relaxed);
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
        scene(id, |s| {
            let mut next = HashMap::new();
            let mut changed = false;
            for b in boxes.chunks_exact(6) {
                let key = std::array::from_fn(|i| b[i].to_bits());
                if next.contains_key(&key) {
                    continue;
                }
                let half = (vec3(&b[3..]) - vec3(b)) * 0.5;
                if half.min_element() <= 0. {
                    return Err("invalid Rapier terrain");
                }
                let handle = s.terrain.remove(&key).unwrap_or_else(|| {
                    changed = true;
                    s.world
                        .insert(
                            RigidBodyBuilder::fixed().translation(vec3(b) + half),
                            ColliderBuilder::cuboid(half.x, half.y, half.z).friction(0.8),
                        )
                        .0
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
                s.world.step();
            }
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
            let mut data = Vec::with_capacity(handles.len() * 7);
            let mut sleeping = true;
            for handle in handles {
                let body = &s.world.bodies[*handle];
                sleeping &= body.is_sleeping();
                data.extend(body.translation().to_array());
                data.extend(body.rotation().to_array());
            }
            if data.iter().any(|v| !v.is_finite()) {
                return Err("nonfinite Rapier output");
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
    call(env, |_| {
        scene(id, |s| {
            for handle in s.rigs.remove(&rig).ok_or("invalid Rapier rig")? {
                s.world.remove_body(handle);
            }
            s.world.wake_up_all(true);
            Ok(())
        })
    })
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
