use super::*;
use jni::sys::{jboolean, jdoubleArray};
use rapier3d_f64::parry::{
    bounding_volume::{Aabb, BoundingVolume},
    query,
    shape::{Cuboid, Shape},
};

struct Filter;
impl PhysicsHooks for Filter {
    fn filter_contact_pair(&self, c: &PairFilterContext) -> Option<SolverFlags> {
        if let (Some(a), Some(b)) = (c.rigid_body1, c.rigid_body2) {
            if c.bodies[a].user_data == c.bodies[b].user_data {
                return None;
            }
        }
        Some(SolverFlags::COMPUTE_RIGID_IMPULSES)
    }
}

pub(super) fn valid_box(b: &[f64]) -> bool {
    b.len() == 6 && (vec3(&b[3..]) - vec3(b)).min_element() > 1e-9
}

pub(super) struct Placed<'a> {
    pose: Pose,
    shape: &'a dyn Shape,
    pub(super) bounds: Aabb,
}

impl Placed<'_> {
    fn contact(&self, other: &Placed, gap: f64) -> Result<Option<query::Contact>> {
        if !self.bounds.loosened(gap).intersects(&other.bounds) {
            return Ok(None);
        }
        query::contact(&self.pose, self.shape, &other.pose, other.shape, gap)
            .map_err(|_| "unsupported Rapier contact")
    }
}

impl Scene {
    pub(super) fn insert_box(&mut self, b: &[f64]) -> RigidBodyHandle {
        let h = (vec3(&b[3..]) - vec3(b)) * 0.5;
        self.world
            .insert(
                RigidBodyBuilder::fixed().translation(vec3(b) + h),
                ColliderBuilder::cuboid(h.x, h.y, h.z).friction(0.8),
            )
            .0
    }

    fn part(&self, rig: i64, index: i32) -> Result<RigidBodyHandle> {
        self.rigs
            .get(&rig)
            .and_then(|v| v.get(index as usize))
            .copied()
            .ok_or("invalid Rapier part")
    }

    // 放置与恢复必须在步进前查询，不能使用上一步的宽相变换。
    pub(super) fn shape(&self, h: RigidBodyHandle) -> Placed<'_> {
        let body = &self.world.bodies[h];
        let collider = &self.world.colliders[body.colliders()[0]];
        let pose = *body.position() * *collider.position_wrt_parent().unwrap();
        let shape = collider.shape();
        Placed {
            pose,
            shape,
            bounds: shape.compute_aabb(&pose),
        }
    }
}

fn output(env: &JNIEnv, data: Vec<f64>) -> Result<jdoubleArray> {
    if data.iter().any(|v| !v.is_finite()) {
        return Err("invalid Rapier contact");
    }
    let array = env
        .new_double_array(data.len().try_into().map_err(|_| "contact count")?)
        .map_err(|_| "array allocation")?;
    env.set_double_array_region(&array, 0, &data)
        .map_err(|_| "array write")?;
    Ok(array.into_raw())
}

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_advance(
    env: JNIEnv,
    _: JClass,
    id: i64,
) {
    call(env, |_| scene(id, |s| s.step(&Filter)))
}

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_install(
    env: JNIEnv,
    _: JClass,
    id: i64,
    bounds: JDoubleArray,
) -> i64 {
    call(env, |env| {
        let b = input(env, &bounds, 6)?;
        if !valid_box(&b) {
            return Err("invalid Rapier terrain");
        }
        scene(id, |s| {
            let key = NEXT_ID.fetch_add(1, Ordering::Relaxed);
            let handle = s.insert_box(&b);
            s.blocks.insert(key, handle);
            Ok(key)
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_uninstall(
    env: JNIEnv,
    _: JClass,
    id: i64,
    key: i64,
) {
    call(env, |_| {
        scene(id, |s| {
            let body = s
                .blocks
                .remove(&key)
                .ok_or("invalid Rapier terrain handle")?;
            s.world.remove_body(body);
            Ok(())
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_contacts(
    env: JNIEnv,
    _: JClass,
    id: i64,
    bounds: JDoubleArray,
) -> jdoubleArray {
    call(env, |env| {
        let b = input(env, &bounds, 6)?;
        if !valid_box(&b) {
            return Err("invalid Rapier query");
        }
        let h = (vec3(&b[3..]) - vec3(&b)) * 0.5;
        let pose = Pose::from_parts(vec3(&b) + h, Rotation::IDENTITY);
        let shape = Cuboid::new(h);
        let probe = Placed {
            pose,
            shape: &shape,
            bounds: shape.compute_aabb(&pose),
        };
        scene(id, |s| {
            let mut data = Vec::new();
            for (&rig, parts) in &s.rigs {
                for (index, &handle) in parts.iter().enumerate() {
                    if let Some(c) = probe.contact(&s.shape(handle), 0.)?.filter(|c| c.dist < 0.) {
                        data.extend([rig as f64, index as f64]);
                        data.extend(c.point2.to_array());
                        data.extend(c.normal1.to_array());
                        data.extend(
                            s.world.bodies[handle]
                                .velocity_at_point(c.point2)
                                .to_array(),
                        );
                    }
                }
            }
            output(env, data)
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_obstacles(
    env: JNIEnv,
    _: JClass,
    id: i64,
    rig: i64,
    placement: jboolean,
    corpses_only: jboolean,
) -> jdoubleArray {
    call(env, |env| {
        scene(id, |s| {
            let mut data = Vec::new();
            for &a in s.rigs.get(&rig).ok_or("invalid Rapier rig")? {
                let part = s.shape(a);
                let mut check = |key: i64, b| -> Result<()> {
                    if let Some(c) = part.contact(&s.shape(b), 0.)?.filter(|c| c.dist < 0.) {
                        // 正数为另一具遗体，负数为地形。仅放置检查包含自身非相邻段。
                        data.extend([key as f64, -c.dist]);
                        data.extend(c.normal1.to_array());
                    }
                    Ok(())
                };
                for (&other, handles) in &s.rigs {
                    if rig == other
                        && (placement == 0
                            || !s.world.colliders[s.world.bodies[a].colliders()[0]]
                                .active_hooks()
                                .is_empty())
                    {
                        continue;
                    }
                    for &b in handles {
                        if rig == other
                            && (a == b
                                || s.world.impulse_joints.joints_between(a, b).next().is_some())
                        {
                            continue;
                        }
                        check(other, b)?;
                    }
                }
                if corpses_only == 0 {
                    for (&key, &b) in &s.blocks {
                        check(-key, b)?;
                    }
                }
            }
            output(env, data)
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_place(
    env: JNIEnv,
    _: JClass,
    id: i64,
    rig: i64,
    index: i32,
    values: JDoubleArray,
) {
    call(env, |env| {
        let p = input(env, &values, 7)?;
        if p.len() != 7 || !valid_rotation(&p[3..]) {
            return Err("invalid Rapier pose");
        }
        scene(id, |s| {
            let h = s.part(rig, index)?;
            s.world.bodies[h].set_position(Pose::from_parts(vec3(&p), quat(&p[3..])), true);
            Ok(())
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_velocity(
    env: JNIEnv,
    _: JClass,
    id: i64,
    rig: i64,
    index: i32,
    values: JDoubleArray,
) {
    call(env, |env| {
        let v = input(env, &values, 6)?;
        if v.len() != 6 || v.iter().any(|x| x.abs() > 1e4) {
            return Err("invalid Rapier velocity");
        }
        scene(id, |s| {
            let h = s.part(rig, index)?;
            let body = &mut s.world.bodies[h];
            body.set_linvel(vec3(&v), true);
            body.set_angvel(vec3(&v[3..]), true);
            Ok(())
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_impulse(
    env: JNIEnv,
    _: JClass,
    id: i64,
    rig: i64,
    index: i32,
    values: JDoubleArray,
    load: jboolean,
) {
    call(env, |env| {
        let v = input(env, &values, 6)?;
        if v.len() != 6 {
            return Err("invalid Rapier impulse");
        }
        scene(id, |s| {
            let h = s.part(rig, index)?;
            let body = &s.world.bodies[h];
            let mut impulse = vec3(&v);
            let point = vec3(&v[3..]);
            let arm = point - body.translation();
            if arm.length() > 512. || impulse.length() / body.mass() > 1e4 {
                return Err("excessive Rapier impulse");
            }
            if load == 0 {
                let gap = impulse.length() / body.mass() / 60.;
                let part = s.shape(h);
                for &b in s.blocks.values() {
                    if let Some(c) = part.contact(&s.shape(b), gap)? {
                        let excess = impulse.dot(c.normal1) - c.dist.max(0.) * 60. * body.mass();
                        impulse -= c.normal1 * excess.max(0.);
                    }
                }
                let torque = arm.cross(impulse.normalize_or_zero());
                impulse /= (1.
                    + body.mass()
                        * torque.dot(body.mass_properties().effective_world_inv_inertia * torque))
                .sqrt();
            }
            s.world.bodies[h].apply_impulse_at_point(impulse, point, true);
            Ok(())
        })
    })
}

#[no_mangle]
pub extern "system" fn Java_com_dawnduskterminal_modules_creature_client_RapierNative_wake(
    env: JNIEnv,
    _: JClass,
    id: i64,
    rig: i64,
) {
    call(env, |_| {
        scene(id, |s| {
            for &handle in s.rigs.get(&rig).ok_or("invalid Rapier rig")? {
                s.world.wake_up(handle, true);
            }
            Ok(())
        })
    })
}
