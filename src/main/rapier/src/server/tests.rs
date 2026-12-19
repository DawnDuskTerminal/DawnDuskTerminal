use super::*;

fn scene() -> Scene {
    Scene {
        world: PhysicsWorld::new(),
        origin: None,
        rigs: HashMap::new(),
        mothers: BTreeMap::new(),
        terrain: HashMap::new(),
        blocks: HashMap::new(),
        block_tree: Bvh::new(),
    }
}

#[test]
fn universal_friction_uses_only_the_two_free_axes() {
    let mut j = [0.; 19];
    j[11] = 1.;
    j[12..].copy_from_slice(&[-0.85, 0.85, -0.45, 0.45, 0.1, 0., 2.]);
    assert!(valid_joint_limits(&j));
    let joint = build_joint(&j).build();
    for axis in [JointAxis::AngX, JointAxis::AngY] {
        let motor = joint.motor(axis).unwrap();
        assert_eq!(
            (motor.target_vel, motor.stiffness, motor.max_force),
            (0., 0., 0.1)
        );
    }
    assert!(joint.locked_axes.contains(JointAxesMask::ANG_Z));
    assert!(joint.motor(JointAxis::AngZ).is_none());
    j[16] = 1.;
    assert!(valid_joint_limits(&j));
    for torque in [-1., 1.01, Real::NAN, Real::INFINITY] {
        j[16] = torque;
        assert!(!valid_joint_limits(&j));
    }
    j[16] = 0.;
    j[17] = 0.1;
    assert!(!valid_joint_limits(&j));
}

#[test]
fn elastic_joints_keep_limits_and_do_not_change_plain_joints() {
    for (kind, plain, free) in [
        (RIBBON_UNIVERSAL, 2., 2),
        (RIBBON_BALL, 0., 3),
        (LARGE_RING, 0., 3),
    ] {
        let mut j = [0.; 19];
        j[11] = 1.;
        j[12..].copy_from_slice(&[-0.4, 0.4, -0.6, 0.6, 0., 0., plain]);
        if free == 3 {
            j[16..18].copy_from_slice(&[-0.6, 0.6]);
        }
        let base = build_joint(&j).build();
        assert!(base.motor_axes.is_empty());
        j[18] = kind;
        assert!(valid_joint_limits(&j));
        let joint = build_joint(&j).build();
        assert_eq!(joint.locked_axes, base.locked_axes);
        assert_eq!(joint.motor_axes, base.limit_axes);
        assert_eq!(joint.limits, base.limits);
        for &axis in &[JointAxis::AngX, JointAxis::AngY, JointAxis::AngZ][..free] {
            let motor = joint.motor(axis).unwrap();
            assert_eq!(motor.model, MotorModel::ForceBased);
            assert_eq!((motor.target_pos, motor.target_vel), (0., 0.));
            assert!(motor.stiffness > 0. && motor.damping > 0.);
            let torque = match kind {
                RIBBON_UNIVERSAL => 12.,
                RIBBON_BALL => 24.,
                LARGE_RING if axis == JointAxis::AngX => 300.,
                LARGE_RING => 180.,
                _ => unreachable!(),
            };
            assert_eq!(motor.max_force, torque);
        }
        j[12] = 0.;
        assert!(!valid_joint_limits(&j));
        j[12] = -0.4;
        j[16] = 1.;
        assert!(!valid_joint_limits(&j));
    }
}

#[test]
fn server_hinge_tags_preserve_axes_limits_and_friction() {
    for (kind, torque) in [(RANGER_HINGE, 0.25), (ELITE_HINGE, 300.)] {
        let mut j = [0.; 19];
        j[11] = 1.;
        j[12..].copy_from_slice(&[-1.7, 0.08, torque, 0., 0., 0., kind]);
        assert!(valid_joint_limits(&j));
        let joint = build_joint(&j).build();
        assert_eq!(joint.locked_axes, JointAxesMask::LOCKED_REVOLUTE_AXES);
        let limits = joint.limits(JointAxis::AngX).unwrap();
        assert_eq!((limits.min, limits.max), (-1.7, 0.08));
        assert_eq!(joint.motor(JointAxis::AngX).unwrap().max_force, torque);
        j[15] = 1.;
        assert!(!valid_joint_limits(&j));
    }
}

#[test]
fn valid_joint_limits_only_accepts_bounded_hinge_friction() {
    let mut joint = [0.; 19];
    joint[12] = -1.5;
    joint[13] = 1.5;
    joint[18] = 1.;
    assert!(valid_joint_limits(&joint));
    for torque in [-1., 300.01, f64::NAN, f64::INFINITY] {
        joint[14] = torque;
        assert!(!valid_joint_limits(&joint));
    }
    joint[14] = 300.;
    assert!(valid_joint_limits(&joint));
    for index in 15..18 {
        joint[index] = 1.;
        assert!(!valid_joint_limits(&joint));
        joint[index] = 0.;
    }
    joint.swap(12, 13);
    assert!(!valid_joint_limits(&joint));
    joint.swap(12, 13);
    for kind in [0., 2.] {
        joint[18] = kind;
        joint[14] = -1.;
        joint[15] = 1.;
        assert!(valid_joint_limits(&joint));
        joint[15] = 300.;
        assert!(!valid_joint_limits(&joint));
    }
}

#[test]
fn clip_impulse_satisfies_floor_and_slope_in_either_order() {
    let floor = (-Vector::Y, 0.);
    let slope = (Vector::new(0.6, 0.8, 0.), 0.);
    let a = clip_impulse(Vector::X, &mut [floor, slope]);
    let b = clip_impulse(Vector::X, &mut [slope, floor]);
    println!("floor first: {a:?}, slope first: {b:?}");
    for result in [a, b] {
        assert!(result.dot(floor.0) <= 1e-12 && result.dot(slope.0) <= 1e-12);
        assert!(result.length() <= 1e-12);
    }
    assert_eq!(a, b);
}

#[test]
fn clip_impulse_preserves_tangents_and_nonzero_clearance() {
    let input = Vector::new(2., -1., 3.);
    let check = |planes: &mut [(Vector, f64)], expected: Vector| {
        let result = clip_impulse(input, planes);
        assert!(result.is_finite() && result.length_squared() <= input.length_squared());
        assert!((result - expected).length() < 1e-12, "{result:?}");
        assert!(planes.iter().all(|&(n, d)| result.dot(n) <= d + 1e-12));
        planes.reverse();
        assert_eq!(result, clip_impulse(input, planes));
    };
    check(&mut [], input);
    check(&mut [(-Vector::X, 0.)], input);
    check(&mut [(Vector::X, 0.5)], Vector::new(0.5, -1., 3.));
    check(
        &mut [(Vector::X, 1.), (-Vector::X, 0.), (Vector::X, 0.)],
        Vector::new(0., -1., 3.),
    );
    check(
        &mut [(-Vector::Y, 0.), (Vector::new(0.6, 0.8, 0.), 0.3)],
        Vector::new(0.5, 0., 3.),
    );
    check(
        &mut [(Vector::X, 0.5), (-Vector::Y, 0.2), (Vector::Z, 1.)],
        Vector::new(0.5, -0.2, 1.),
    );
}

#[test]
fn clip_impulse_handles_nearly_opposite_planes() {
    for i in 1..=32 {
        let n = Vector::new(i as f64, 2., 3.).normalize();
        let tangent = n.cross(Vector::Z).normalize();
        let blocked = n.cross(tangent);
        let m = (-n + blocked * 1e-8).normalize();
        let result = clip_impulse(tangent + blocked, &mut [(n, 0.), (m, 0.)]);
        assert!(
            result.dot(n) <= 1e-12 && result.dot(m) <= 1e-12,
            "{result:?}"
        );
        assert!((result - tangent).length() < 1e-7);
    }
}

#[test]
fn apply_impulse_clips_across_gap_but_not_load() {
    let mut s = scene();
    let (h, _) = s.world.insert(
        RigidBodyBuilder::dynamic(),
        ColliderBuilder::cuboid(0.5, 0.5, 0.5).mass(2.),
    );
    s.install_block(1, &[0.505, -1., -1., 1., 1., 1.]);
    s.install_block(2, &[-1., -1., -1., 1., -0.5, 1.]);
    let impulse = Vector::new(2., -2., 1.);
    s.apply_impulse(h, impulse, Vector::ZERO, false).unwrap();
    let velocity = s.world.bodies[h].linvel();
    assert!((velocity - Vector::new(0.3, 0., 0.5)).length() < 1e-12);
    s.apply_impulse(h, -Vector::Y, Vector::ZERO, true).unwrap();
    assert_eq!(s.world.bodies[h].linvel(), velocity - Vector::Y * 0.5);
    s.world.bodies[h].sleep();
    s.apply_impulse(h, impulse, Vector::Y, false).unwrap();
    assert!(!s.world.bodies[h].is_sleeping());
    assert!(s.world.bodies[h].kinetic_energy() <= (0.6_f64.powi(2) + 1.) / 4. + 1e-12);
}

fn check_terrain(s: &Scene, part: &Placed, gap: f64) -> (usize, usize) {
    let hit = |(key, handle)| {
        part.contact(&s.shape(handle), gap)
            .unwrap()
            .map(|c| (key, c.normal1, c.dist))
    };
    let mut expected: Vec<_> = s.blocks.iter().filter_map(|(&k, &h)| hit((k, h))).collect();
    let mut count = 0;
    let mut actual: Vec<_> = s
        .terrain_candidates(&part.bounds.loosened(gap))
        .inspect(|_| count += 1)
        .filter_map(hit)
        .collect();
    expected.sort_by_key(|c| c.0);
    actual.sort_by_key(|c| c.0);
    assert_eq!(actual, expected);
    (count, actual.len())
}

#[test]
fn terrain_candidates_track_changes_and_moves_before_first_step() {
    let mut s = scene();
    let (h, _) = s.world.insert(
        RigidBodyBuilder::dynamic(),
        ColliderBuilder::capsule_y(0.6, 0.2).rotation(Vector::Z * 0.4),
    );
    for x in [-29_999_000.173, -0.125, 29_999_000.173] {
        s.world.bodies[h].set_translation(Vector::new(x, 0., -0.25), true);
        assert_eq!(check_terrain(&s, &s.shape(h), 0.), (0, 0));
        let slab = [x - 20., -1., -16., x + 20., -0.5, 16.];
        s.install_block(1, &slab);
        s.install_block(2, &slab);
        assert_eq!(check_terrain(&s, &s.shape(h), 0.), (2, 2));
        s.uninstall_block(1).unwrap();
        assert!(s.uninstall_block(1).is_err());
        s.install_block(3, &[x + 2., -1., -1., x + 3., 1., 1.]);
        assert_eq!(check_terrain(&s, &s.shape(h), 0.), (1, 1));
        s.uninstall_block(2).unwrap();
        s.uninstall_block(3).unwrap();
        assert_eq!(check_terrain(&s, &s.shape(h), 0.1), (0, 0));
    }
}

#[test]
fn uninstall_block_removes_support_before_wake() {
    let mut s = scene();
    s.install_block(1, &[-8., -1., -8., 8., 0., 8.]);
    let (h, _) = s.world.insert(
        RigidBodyBuilder::dynamic().translation(Vector::Y),
        ColliderBuilder::cuboid(0.5, 0.5, 0.5),
    );
    for _ in 0..360 {
        s.world.step_with_events(&Filter, &());
    }
    assert!(s.world.bodies[h].is_sleeping());
    let height = s.shape(h).bounds.mins.y;
    assert!(height.abs() < 0.02);
    assert_eq!(check_terrain(&s, &s.shape(h), 0.02), (1, 1));
    s.uninstall_block(1).unwrap();
    assert_eq!(check_terrain(&s, &s.shape(h), 0.02), (0, 0));
    // 服务端移除支撑后由 RapierSolver.wakeNear 请求唤醒。
    s.world.wake_up(h, true);
    s.world.step_with_events(&Filter, &());
    assert!(s.shape(h).bounds.mins.y < height);
}

#[test]
fn terrain_candidates_match_full_scan_for_obstructed_rig() {
    let mut s = scene();
    for i in 0..1024 {
        let x = (i % 32 - 16) as f64;
        let z = (i / 32 - 16) as f64;
        s.install_block(i + 1, &[x, -1., z, x + 1., 0., z + 1.]);
    }
    let mut parts = Vec::new();
    for i in 0..64 {
        let x = (i % 8) as f64 * 3. - 10.5;
        let z = (i / 8) as f64 * 3. - 10.5;
        let body = RigidBodyBuilder::dynamic().translation(Vector::new(x, 0.36, z));
        let (h, _) = s.world.insert(body, ColliderBuilder::cuboid(0.4, 0.4, 0.4));
        parts.push((h, s.world.bodies[h].translation()));
    }
    let mut total = 0;
    for gap in [0., 0.1] {
        let mut counts = (0, 0);
        for axis in [
            Vector::X,
            -Vector::X,
            Vector::Y,
            -Vector::Y,
            Vector::Z,
            -Vector::Z,
        ] {
            for &(h, center) in &parts {
                s.world.bodies[h].set_translation(center + axis * 0.125, true);
                let (candidates, contacts) = check_terrain(&s, &s.shape(h), gap);
                counts.0 += candidates;
                counts.1 += contacts;
            }
        }
        let full = 6 * parts.len() * s.blocks.len();
        println!(
            "gap={gap}: {} candidates / {full} exhaustive, {} contacts",
            counts.0, counts.1
        );
        assert!(counts.1 > 0);
        total += counts.0;
    }
    assert!(total < 2 * 6 * parts.len() * s.blocks.len() / 10);
}

fn mother_joints() -> [Real; 34 * 19] {
    let mut joints = [0.; 34 * 19];
    for (i, j) in joints.chunks_exact_mut(19).enumerate() {
        j[0] = match i {
            0 | 3 | 6 | 9 | 12 => 0.,
            14 | 18 | 22 | 26 | 30 => 14.,
            _ => i as Real,
        };
        j[1] = (i + 1) as Real;
        j[8..12].fill(0.5);
        j[12..].copy_from_slice(&[-0.6, 0.6, -1.3, 1.3, -1.3, 1.3, mother::BALL]);
    }
    joints
}

#[test]
fn mother_rejects_partial_markers_and_wrong_branch_order() {
    let mut parts = [0.; 35 * 18];
    for (i, p) in parts.chunks_exact_mut(18).enumerate() {
        p[16] = match i {
            0 => 600.,
            13 => 21.,
            14 => 9.,
            _ => 6.,
        };
    }
    let joints = mother_joints();
    let valid = |data: &[Real]| mother::validate(&parts, data, [0.09, 0.9, 1.4], true).is_ok();
    for kind in [-1., 2.5, 3.5, 4.] {
        let mut bad = joints;
        bad[18] = kind;
        assert!(!valid_joint_limits(&bad[..19]));
    }
    assert!(valid(&joints));
    assert!(!valid(&joints[19..]));
    assert!(mother::validate(&parts, &joints, [0.09, 0.9, 1.4], false).is_err());
    assert!(mother::validate(&parts, &joints, [1., 0., 1.5], true).is_err());
    let mut bad_part = parts;
    bad_part[13 * 18 + 16] = 6.;
    assert!(mother::validate(&bad_part, &joints, [0.09, 0.9, 1.4], true).is_err());
    for (index, value) in [
        (18, 0.),
        (13, 1.),
        (19 + 8, -0.5),
        (30 * 19, 30.),
        (33 * 19 + 1, 31.),
    ] {
        let mut bad = joints;
        bad[index] = value;
        assert!(!valid(&bad));
    }
}

fn assert_damper(world: &PhysicsWorld, a: RigidBodyHandle, b: RigidBodyHandle, damping: [Real; 3]) {
    let mut dampers = world
        .impulse_joints
        .joints_between(a, b)
        .filter(|(_, joint)| joint.data.locked_axes.is_empty());
    let damper = &dampers.next().unwrap().1.data;
    assert!(dampers.next().is_none());
    assert!(damper.limit_axes.is_empty());
    assert_eq!(damper.motor_axes, JointAxesMask::ANG_AXES);
    let axes = [JointAxis::AngX, JointAxis::AngY, JointAxis::AngZ];
    for (axis, expected) in axes.into_iter().zip(damping) {
        let motor = damper.motor(axis).unwrap();
        assert_eq!(motor.model, MotorModel::ForceBased);
        assert_eq!(
            (motor.target_pos, motor.target_vel, motor.stiffness),
            (0., 0., 0.)
        );
        assert_eq!(motor.damping, expected.max(1e-6));
        assert_eq!(motor.max_force, if expected > 0. { 6000. } else { 0. });
    }
}

#[test]
fn mother_dampers_are_local_and_removed_with_the_rig() {
    let mut s = scene();
    let world_parameters = s.world.integration_parameters;
    for id in [1, 2] {
        let parts: Vec<_> = (0..35)
            .map(|i| {
                s.world
                    .insert(
                        RigidBodyBuilder::dynamic()
                            .translation(Vector::new(i as Real, id as Real, 0.)),
                        ColliderBuilder::ball(0.1),
                    )
                    .0
            })
            .collect();
        let mut mother = mother::MotherDamping::new(&mut s.world, &parts);
        for (i, &part) in parts.iter().enumerate() {
            assert_eq!(
                s.world.bodies[part].additional_solver_iterations(),
                if i == 13 { 22 } else { 0 }
            );
            assert_eq!(
                s.world.bodies[part].additional_pgs_iterations(),
                if i == 13 { 2 } else { 0 }
            );
        }
        let previous = s.world.impulse_joints.len();
        for j in mother_joints().chunks_exact(19) {
            mother.insert(
                &mut s.world,
                parts[j[0] as usize],
                parts[j[1] as usize],
                build_joint(j).local_anchor1(Vector::X * (j[1] - j[0])),
            );
        }
        assert_eq!(s.world.impulse_joints.len(), previous + 34);
        for (speed, arm) in [
            (Vector::ZERO, None),
            (Vector::Y, Some(600.)),
            (Vector::ZERO, Some(0.)),
        ] {
            // 第一条臂整体转动，仅在臂根产生相对角速度。
            for &part in &parts[1..=3] {
                s.world.bodies[part].set_angvel(speed, true);
            }
            mother.prepare(&mut s.world).unwrap();
            assert_eq!(
                s.world.impulse_joints.len(),
                previous + 39 + usize::from(arm.is_some())
            );
            assert_damper(&s.world, parts[0], parts[13], [0., 6000., 6000.]);
            for (a, b) in [(14, 31), (31, 32), (32, 33), (33, 34)] {
                assert_damper(&s.world, parts[a], parts[b], [300.; 3]);
            }
            if let Some(damping) = arm {
                assert_damper(&s.world, parts[0], parts[1], [damping; 3]);
            }
        }
        assert_eq!(s.world.impulse_joints.len(), 40 * id as usize);
        s.rigs.insert(id, parts);
        s.mothers.insert(id, mother);
    }
    assert_eq!(s.world.integration_parameters, world_parameters);
    s.remove_rig(1).unwrap();
    s.step(&Filter).unwrap();
    assert_eq!(s.world.impulse_joints.len(), 40);
    for &part in &s.rigs[&2] {
        s.world.bodies[part].sleep();
    }
    s.step(&()).unwrap();
    assert!(s.rigs[&2].iter().all(|&h| s.world.bodies[h].is_sleeping()));
    assert_eq!(s.world.impulse_joints.len(), 40);
    s.remove_rig(2).unwrap();
    s.step(&()).unwrap();
    assert!(s.mothers.is_empty() && s.world.impulse_joints.is_empty());
}

#[test]
fn plain_ball_joints_do_not_acquire_mother_dampers() {
    let mut s = scene();
    let parts: Vec<_> = (0..35)
        .map(|i| {
            s.world
                .insert(
                    RigidBodyBuilder::dynamic()
                        .translation(Vector::X * i as Real)
                        .angvel(Vector::Y * i as Real),
                    ColliderBuilder::ball(0.1),
                )
                .0
        })
        .collect();
    for j in mother_joints().chunks_exact_mut(19) {
        j[18] = 0.;
        let a = parts[j[0] as usize];
        let b = parts[j[1] as usize];
        s.world.insert_impulse_joint(
            a,
            b,
            build_joint(j).local_anchor1(Vector::X * (j[1] - j[0])),
        );
    }
    s.rigs.insert(1, parts);
    s.step(&()).unwrap();
    assert_eq!(s.world.impulse_joints.len(), 34);
    for (_, joint) in s.world.impulse_joints.iter() {
        assert!(joint.data.motor_axes.is_empty());
    }
    let trunk = &s.world.bodies[s.rigs[&1][13]];
    assert_eq!(trunk.additional_solver_iterations(), 0);
    assert_eq!(trunk.additional_pgs_iterations(), 0);
}

#[test]
fn world_origin_maps_to_integer_grid_and_resets_when_empty() {
    let mut s = scene();
    let reference = Vector::new(-14_343_146.6, -58.4, 7_916_324.5);
    let origin = s.origin_for(reference);
    assert_eq!(origin, Vector::new(-14_343_147., -59., 7_916_324.));
    assert!((s.local(reference) - (reference - origin)).length() < 1e-12);
    assert_eq!(s.origin_for(Vector::new(1., 2., 3.)), origin);
    let far = [
        -14_343_142.,
        -59.,
        7_916_321.,
        -14_343_141.,
        -58.,
        7_916_322.,
    ];
    let local = local_box(&far, origin);
    assert_eq!(local, [5., 0., -3., 6., 1., -2.]);
    s.rigs.insert(1, Vec::new());
    s.install_block(1, &local);
    s.remove_rig(1).unwrap();
    assert_eq!(s.origin, Some(origin));
    s.uninstall_block(1).unwrap();
    assert_eq!(s.origin, None);
}
