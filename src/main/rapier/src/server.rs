use super::*;
use jni::sys::{jboolean, jdoubleArray};
use rapier3d_f64::parry::{
    bounding_volume::{Aabb, BoundingVolume},
    query,
    shape::{Cuboid, Shape},
};

#[cfg(test)]
mod tests;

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

    // 地形在步进前即可增删，因此单独索引静态碰撞体的实际边界，不依赖上一步的宽相结果。
    fn install_block(&mut self, key: i64, bounds: &[f64]) {
        let handle = self.insert_box(bounds);
        self.world.bodies[handle].user_data = key as u128;
        let aabb = self.shape(handle).bounds;
        self.block_tree.insert(aabb, handle.into_raw_parts().0);
        self.blocks.insert(key, handle);
    }

    fn uninstall_block(&mut self, key: i64) -> Result<()> {
        let body = self
            .blocks
            .remove(&key)
            .ok_or("invalid Rapier terrain handle")?;
        // 先移除叶节点，再允许 Rapier 复用刚体槽位。
        self.block_tree.remove(body.into_raw_parts().0);
        self.world.remove_body(body);
        self.reset_origin_if_empty();
        Ok(())
    }

    fn terrain_candidates<'a>(
        &'a self,
        bounds: &'a Aabb,
    ) -> impl Iterator<Item = (i64, RigidBodyHandle)> + 'a {
        self.block_tree.intersect_aabb(bounds).map(|slot| {
            let (body, handle) = self.world.bodies.get_unknown_gen(slot).unwrap();
            (body.user_data as i64, handle)
        })
    }

    fn apply_impulse(
        &mut self,
        h: RigidBodyHandle,
        mut impulse: Vector,
        point: Vector,
        load: bool,
    ) -> Result<()> {
        let body = &self.world.bodies[h];
        let arm = point - body.translation();
        if arm.length() > 512. || impulse.length() / body.mass() > 1e4 {
            return Err("excessive Rapier impulse");
        }
        if !load {
            let gap = impulse.length() / body.mass() / 60.;
            let part = self.shape(h);
            let mut planes = Vec::new();
            for (_, b) in self.terrain_candidates(&part.bounds.loosened(gap)) {
                if let Some(c) = part.contact(&self.shape(b), gap)? {
                    if !c.normal1.is_finite() || !c.dist.is_finite() {
                        return Err("invalid Rapier contact");
                    }
                    planes.push((c.normal1, c.dist.max(0.) * 60. * body.mass()));
                }
            }
            impulse = clip_impulse(impulse, &mut planes);
            let torque = arm.cross(impulse.normalize_or_zero());
            impulse /= (1.
                + body.mass()
                    * torque.dot(body.mass_properties().effective_world_inv_inertia * torque))
            .sqrt();
        }
        self.world.bodies[h].apply_impulse_at_point(impulse, point, true);
        Ok(())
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
            let origin = s.origin_for((vec3(&b[..3]) + vec3(&b[3..])) * 0.5);
            let local = local_box(&b, origin);
            let key = NEXT_ID.fetch_add(1, Ordering::Relaxed);
            s.install_block(key, &local);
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
    call(env, |_| scene(id, |s| s.uninstall_block(key)))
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
        scene(id, |s| {
            let origin = s.origin_or_zero();
            let local = local_box(&b, origin);
            let h = (vec3(&local[3..]) - vec3(&local)) * 0.5;
            let pose = Pose::from_parts(vec3(&local) + h, Rotation::IDENTITY);
            let shape = Cuboid::new(h);
            let probe = Placed {
                pose,
                shape: &shape,
                bounds: shape.compute_aabb(&pose),
            };
            let mut data = Vec::new();
            for (&rig, parts) in &s.rigs {
                for (index, &handle) in parts.iter().enumerate() {
                    if let Some(c) = probe.contact(&s.shape(handle), 0.)?.filter(|c| c.dist < 0.) {
                        data.extend([rig as f64, index as f64]);
                        data.extend((c.point2 + origin).to_array());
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
                    for (key, b) in s.terrain_candidates(&part.bounds) {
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
            let local = s.local(vec3(&p));
            s.world.bodies[h].set_position(Pose::from_parts(local, quat(&p[3..])), true);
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

// 将冲量投影到所有半空间 n·p ≤ d 的交集。新增约束若排除了原最优点，新最优点必在该面上。
// 面内再次受限时只需在两面的交线上求可行区间，因而无需依赖迭代次数或接触顺序。
fn clip_impulse(impulse: Vector, planes: &mut [(Vector, f64)]) -> Vector {
    planes.sort_unstable_by(|(a, da), (b, db)| {
        a.x.total_cmp(&b.x)
            .then_with(|| a.y.total_cmp(&b.y))
            .then_with(|| a.z.total_cmp(&b.z))
            .then_with(|| da.total_cmp(db))
    });
    const ANGLE_EPSILON: f64 = 32. * f64::EPSILON;
    let tolerance = ANGLE_EPSILON * impulse.length();
    let mut clipped = impulse;
    for (i, &(n, d)) in planes.iter().enumerate() {
        if clipped.dot(n) <= d + tolerance {
            continue;
        }
        clipped = impulse - n * ((impulse.dot(n) - d) / n.length_squared());
        for (j, &(m, e)) in planes[..i].iter().enumerate() {
            if clipped.dot(m) <= e + tolerance {
                continue;
            }
            // 先相减或相加再求叉积，避免近似平行的单位法向在归一化时放大舍入误差。
            let sign = n.dot(m).signum();
            let (m, e) = (m - sign * n, e - sign * d);
            let axis = n.cross(m);
            let length = axis.length();
            if length <= ANGLE_EPSILON {
                continue;
            }
            let direction = axis / length;
            let origin = (m.cross(direction) * d + direction.cross(n) * e) / length;
            let (mut low, mut high) = (f64::NEG_INFINITY, f64::INFINITY);
            for &(other, limit) in &planes[..j] {
                let slope = other.dot(direction);
                if slope.abs() <= ANGLE_EPSILON {
                    continue;
                }
                let bound = (limit - other.dot(origin)) / slope;
                if slope > 0. {
                    high = high.min(bound);
                } else {
                    low = low.max(bound);
                }
            }
            clipped = origin + direction * impulse.dot(direction).max(low).min(high);
        }
    }
    clipped.clamp_length_max(impulse.length())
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
            let point = s.local(vec3(&v[3..]));
            s.apply_impulse(h, vec3(&v), point, load != 0)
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
