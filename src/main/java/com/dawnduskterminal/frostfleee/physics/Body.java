package com.dawnduskterminal.frostfleee.physics;

/**
 * One rigid box or capsule, centred on a bone or fixed anchor. Positions are in blocks, time in seconds, mass in
 * kilograms. The body's rotation is always the bone's rotation, without the shape's local roll.
 */
public final class Body {
	public double x, y, z;
	public double qx, qy, qz, qw = 1.0;
	public double vx, vy, vz;
	/** Angular velocity in world space, radians per second. */
	public double wx, wy, wz;
	/** Half extents in bone space. */
	public double hx = 0.25, hy = 0.25, hz = 0.25;
	Capsule capsule;

	static final class Capsule {
		final double radius, half, sin, cos;

		Capsule(double radius, double length, double roll) {
			this.radius = radius;
			half = length * 0.5;
			sin = Math.sin(roll);
			cos = Math.cos(roll);
		}
	}
	public double mass = 1.0;
	public double invMass = 1.0;
	/** Inverse inertia about the shape's principal axes (Y along the capsule). */
	public double invIx = 1.0, invIy = 1.0, invIz = 1.0;
	/** Coulomb friction coefficient; a contact uses the geometric mean of the two sides. */
	public double friction = 0.8;
	public double restitution;
	/** Air drag, per second. */
	public double linearDrag;
	public double angularDrag;
	public double gravityScale = 1.0;
	/** How many times heavier the solver treats the body as: more than 1 only while a player holds it (see Hold). */
	public double heldWeight = 1.0;
	/** While held, how the body is turned relative to the way the holder faces (see Hold); gripped is false otherwise. */
	public boolean gripped;
	public double gripQx, gripQy, gripQz, gripQw = 1.0;
	/** While its body is held: where this part lay from the part held when they took hold, seen from the holder (see Hold). */
	public double gripDx, gripDz;
	/** The same for this tick while a piston's block drives the body (see Drive). */
	public double driveWeight = 1.0;
	/**
	 * Fluid acting on the body, set by the owner each tick: an upward push (blocks/s², buoyancy), how strongly the
	 * fluid holds the body's motion and spin back (per second), and the velocity the fluid moves at (a current, a
	 * bubble column), which the drag pulls the body towards.
	 */
	public double lift, fluidDrag, fluidSpinDrag;
	public double flowX, flowY, flowZ;
	/** The pose one full step ago, for drawing between steps. */
	public double lastX, lastY, lastZ;
	public double lastQx, lastQy, lastQz, lastQw = 1.0;
	/** Whatever the owner wants to hang on the body (the model part, later). */
	public Object user;

	// Inverse mass and inertia the solver uses: zero while the body is fixed or asleep.
	double im, iix, iiy, iiz;
	// The rotation as a matrix, and the inverse inertia in world space (symmetric), both set by refresh().
	double r00 = 1.0, r01, r02, r10, r11 = 1.0, r12, r20, r21, r22 = 1.0;
	double j00, j01, j02, j11, j12, j22;
	double minX, minY, minZ, maxX, maxY, maxZ;
	double margin;
	// The pose the sleep test measures movement from.
	double sx = Double.MAX_VALUE, sy, sz, sqx, sqy, sqz, sqw = 1.0;
	Island island;
	int index;
	// Last step's contacts in which this was the first body: where each touched (in the body's own space), what it
	// touched, and the three impulses it ended with. The next step's contacts start from these.
	double[] held = new double[6 * 8];
	Body[] heldWith = new Body[8];
	int heldCount;
	/** Indices, within the island, of the bodies jointed to this one; those pairs do not collide. */
	int[] linked = new int[0];
	/**
	 * Parts of the same body that started inside this one, and how far each may still be inside it (blocks, the same
	 * index in both arrays): they collide, but only past that depth, which shrinks as they come apart.
	 */
	int[] untilApart = new int[0];
	double[] apartAllowance = new double[0];

	private final V3 tmp = new V3();

	/** 地形逃逸试探回滚所需的刚体位姿、速度、休眠参考姿态与接触缓存副本。 */
	public static final class State {
		private final double x, y, z, qx, qy, qz, qw;
		private final double vx, vy, vz, wx, wy, wz;
		private final double lastX, lastY, lastZ, lastQx, lastQy, lastQz, lastQw;
		private final double sx, sy, sz, sqx, sqy, sqz, sqw;
		private final double[] held;
		private final Body[] heldWith;
		private final int heldCount;

		private State(Body b) {
			x = b.x;
			y = b.y;
			z = b.z;
			qx = b.qx;
			qy = b.qy;
			qz = b.qz;
			qw = b.qw;
			vx = b.vx;
			vy = b.vy;
			vz = b.vz;
			wx = b.wx;
			wy = b.wy;
			wz = b.wz;
			lastX = b.lastX;
			lastY = b.lastY;
			lastZ = b.lastZ;
			lastQx = b.lastQx;
			lastQy = b.lastQy;
			lastQz = b.lastQz;
			lastQw = b.lastQw;
			sx = b.sx;
			sy = b.sy;
			sz = b.sz;
			sqx = b.sqx;
			sqy = b.sqy;
			sqz = b.sqz;
			sqw = b.sqw;
			held = java.util.Arrays.copyOf(b.held, b.heldCount * 6);
			heldWith = java.util.Arrays.copyOf(b.heldWith, b.heldCount);
			heldCount = b.heldCount;
		}
	}

	public State state() {
		return new State(this);
	}

	public void restore(State state) {
		x = state.x;
		y = state.y;
		z = state.z;
		qx = state.qx;
		qy = state.qy;
		qz = state.qz;
		qw = state.qw;
		vx = state.vx;
		vy = state.vy;
		vz = state.vz;
		wx = state.wx;
		wy = state.wy;
		wz = state.wz;
		lastX = state.lastX;
		lastY = state.lastY;
		lastZ = state.lastZ;
		lastQx = state.lastQx;
		lastQy = state.lastQy;
		lastQz = state.lastQz;
		lastQw = state.lastQw;
		sx = state.sx;
		sy = state.sy;
		sz = state.sz;
		sqx = state.sqx;
		sqy = state.sqy;
		sqz = state.sqz;
		sqw = state.sqw;
		if (held.length < state.heldCount * 6) held = new double[state.heldCount * 6];
		if (heldWith.length < state.heldCount) heldWith = new Body[state.heldCount];
		System.arraycopy(state.held, 0, held, 0, state.heldCount * 6);
		System.arraycopy(state.heldWith, 0, heldWith, 0, state.heldCount);
		heldCount = state.heldCount;
		refresh();
	}

	/** 地形变化后丢弃与世界固定盒的旧接触缓存，保留刚体之间的接触记录。 */
	void clearTerrainContacts() {
		int kept = 0;
		for (int m = 0; m < heldCount; m++) {
			if (heldWith[m].isFixed()) continue;
			if (kept != m) {
				System.arraycopy(held, m * 6, held, kept * 6, 6);
				heldWith[kept] = heldWith[m];
			}
			kept++;
		}
		heldCount = kept;
	}

	public Body box(double halfX, double halfY, double halfZ, double mass) {
		capsule = null;
		hx = halfX;
		hy = halfY;
		hz = halfZ;
		this.mass = mass;
		invMass = 1.0 / mass;
		double k = mass / 3.0;
		invIx = 1.0 / (k * (hy * hy + hz * hz));
		invIy = 1.0 / (k * (hx * hx + hz * hz));
		invIz = 1.0 / (k * (hx * hx + hy * hy));
		return this;
	}

	/** Length is the distance between cap centres in blocks. Roll rotates local +Y about local +Z, in radians. */
	public Body capsule(double radius, double length, double roll, double mass) {
		if (!(radius > 0 && length >= 0 && mass > 0) || !Double.isFinite(radius + length + mass) || !Double.isFinite(roll)) {
			throw new IllegalArgumentException("Invalid capsule dimensions, roll or mass");
		}
		capsule = new Capsule(radius, length, roll);
		double h = capsule.half;
		hx = radius + h * Math.abs(capsule.sin);
		hy = radius + h * Math.abs(capsule.cos);
		hz = radius;
		this.mass = mass;
		invMass = 1.0 / mass;
		// Uniform density. Each hemisphere's centre of mass lies 3r/8 beyond the cylinder end.
		double cylinder = mass * length / (length + 4.0 * radius / 3.0);
		double caps = mass - cylinder, rr = radius * radius;
		invIy = 1.0 / ((0.5 * cylinder + 0.4 * caps) * rr);
		invIx = invIz = 1.0 / (cylinder * (rr / 4 + h * h / 3) + caps * (0.4 * rr + h * h + 0.75 * h * radius));
		return this;
	}

	/** Makes the body immovable: an anchor for joints, or a prop that never moves. */
	public Body fixed() {
		mass = 0.0;
		invMass = invIx = invIy = invIz = 0.0;
		return this;
	}

	/** How many things this body pressed against in the last step (only counted while its island is awake). */
	public int heldCount() {
		return heldCount;
	}

	/** The body (another part, another ragdoll or a block) that contact {@code m} of the last step was with. */
	public Body heldWith(int m) {
		return heldWith[m];
	}

	public boolean isFixed() {
		return invMass == 0.0;
	}

	public Body position(double x, double y, double z) {
		this.x = lastX = x;
		this.y = lastY = y;
		this.z = lastZ = z;
		return this;
	}

	public Body rotation(double qx, double qy, double qz, double qw) {
		double n = Math.sqrt(qx * qx + qy * qy + qz * qz + qw * qw);
		this.qx = lastQx = qx / n;
		this.qy = lastQy = qy / n;
		this.qz = lastQz = qz / n;
		this.qw = lastQw = qw / n;
		return this;
	}

	public Body velocity(double vx, double vy, double vz) {
		this.vx = vx;
		this.vy = vy;
		this.vz = vz;
		return this;
	}

	public Body spin(double wx, double wy, double wz) {
		this.wx = wx;
		this.wy = wy;
		this.wz = wz;
		return this;
	}

	/** An impulse (kg·blocks/s) applied at a world point: the killing blow. Wakes the body's ragdoll. */
	public void applyImpulse(double ix, double iy, double iz, double atX, double atY, double atZ) {
		applyImpulse(ix, iy, iz, atX, atY, atZ, true);
	}

	/** A steady load must not reset the sleep timer on every step. */
	public void applyImpulse(double ix, double iy, double iz, double atX, double atY, double atZ, boolean wake) {
		if (invMass == 0.0) {
			return;
		}
		vx += ix * invMass;
		vy += iy * invMass;
		vz += iz * invMass;
		double rx = atX - x, ry = atY - y, rz = atZ - z;
		tmp.set(ry * iz - rz * iy, rz * ix - rx * iz, rx * iy - ry * ix);
		tmp.rotate(-qx, -qy, -qz, qw);
		if (capsule != null) roll(-capsule.sin);
		tmp.set(tmp.x * invIx, tmp.y * invIy, tmp.z * invIz);
		if (capsule != null) roll(capsule.sin);
		tmp.rotate(qx, qy, qz, qw);
		wx += tmp.x;
		wy += tmp.y;
		wz += tmp.z;
		if (wake && island != null) {
			island.wake();
		}
	}

	private void roll(double sin) {
		tmp.set(tmp.x * capsule.cos - tmp.y * sin, tmp.y * capsule.cos + tmp.x * sin, tmp.z);
	}

	public double kineticEnergy() {
		if (invMass == 0.0) {
			return 0.0;
		}
		tmp.set(wx, wy, wz).rotate(-qx, -qy, -qz, qw);
		if (capsule != null) roll(-capsule.sin);
		return 0.5 * mass * (vx * vx + vy * vy + vz * vz)
				+ 0.5 * (tmp.x * tmp.x / invIx + tmp.y * tmp.y / invIy + tmp.z * tmp.z / invIz);
	}

	/** Recomputes the rotation matrix and the world-space inverse inertia from the current pose. */
	void refresh() {
		double xx = qx * qx, yy = qy * qy, zz = qz * qz;
		double xy = qx * qy, xz = qx * qz, yz = qy * qz;
		double wxq = qw * qx, wyq = qw * qy, wzq = qw * qz;
		r00 = 1 - 2 * (yy + zz);
		r01 = 2 * (xy - wzq);
		r02 = 2 * (xz + wyq);
		r10 = 2 * (xy + wzq);
		r11 = 1 - 2 * (xx + zz);
		r12 = 2 * (yz - wxq);
		r20 = 2 * (xz - wyq);
		r21 = 2 * (yz + wxq);
		r22 = 1 - 2 * (xx + yy);
		if (im == 0.0) {
			j00 = j01 = j02 = j11 = j12 = j22 = 0.0;
			return;
		}
		if (capsule != null) {
			// Axisymmetric inertia: J = Jperp I + (Jaxis - Jperp) uuᵀ. Keep r in bone space for joints.
			double ux = r01 * capsule.cos - r00 * capsule.sin;
			double uy = r11 * capsule.cos - r10 * capsule.sin;
			double uz = r21 * capsule.cos - r20 * capsule.sin;
			double delta = iiy - iix;
			j00 = iix + delta * ux * ux;
			j01 = delta * ux * uy;
			j02 = delta * ux * uz;
			j11 = iix + delta * uy * uy;
			j12 = delta * uy * uz;
			j22 = iix + delta * uz * uz;
			return;
		}
		double a0 = r00 * iix, a1 = r01 * iiy, a2 = r02 * iiz;
		double b0 = r10 * iix, b1 = r11 * iiy, b2 = r12 * iiz;
		double c0 = r20 * iix, c1 = r21 * iiy, c2 = r22 * iiz;
		j00 = a0 * r00 + a1 * r01 + a2 * r02;
		j01 = a0 * r10 + a1 * r11 + a2 * r12;
		j02 = a0 * r20 + a1 * r21 + a2 * r22;
		j11 = b0 * r10 + b1 * r11 + b2 * r12;
		j12 = b0 * r20 + b1 * r21 + b2 * r22;
		j22 = c0 * r20 + c1 * r21 + c2 * r22;
	}

	/** Turns the body by a small rotation vector (axis times angle, world space). */
	void applyRotation(double rx, double ry, double rz) {
		double len2 = rx * rx + ry * ry + rz * rz;
		if (len2 > 1.0) {
			// Never more than a radian in one substep, whatever went wrong upstream.
			double s = 1.0 / Math.sqrt(len2);
			rx *= s;
			ry *= s;
			rz *= s;
		}
		double nx = qx + 0.5 * (rx * qw + ry * qz - rz * qy);
		double ny = qy + 0.5 * (ry * qw + rz * qx - rx * qz);
		double nz = qz + 0.5 * (rz * qw + rx * qy - ry * qx);
		double nw = qw - 0.5 * (rx * qx + ry * qy + rz * qz);
		double n = 1.0 / Math.sqrt(nx * nx + ny * ny + nz * nz + nw * nw);
		qx = nx * n;
		qy = ny * n;
		qz = nz * n;
		qw = nw * n;
	}

	/** Half the projected length along a world unit axis, without the solver's speculative margin. */
	public double extent(double x, double y, double z) {
		tmp.set(x, y, z).rotate(-qx, -qy, -qz, qw);
		if (capsule != null) {
			return capsule.radius + capsule.half * Math.abs(tmp.y * capsule.cos - tmp.x * capsule.sin);
		}
		return hx * Math.abs(tmp.x) + hy * Math.abs(tmp.y) + hz * Math.abs(tmp.z);
	}

	public boolean linkedTo(int other) {
		for (int i : linked) if (i == other) return true;
		return false;
	}

	/** World bounds grown by one step of travel so fast bodies find their contacts early. */
	void updateBounds(double step) {
		if (capsule != null) {
			tmp.set(-capsule.sin, capsule.cos, 0).rotate(qx, qy, qz, qw);
			bounds(step, capsule.radius + capsule.half * Math.abs(tmp.x),
					capsule.radius + capsule.half * Math.abs(tmp.y), capsule.radius + capsule.half * Math.abs(tmp.z));
			return;
		}
		double xx = qx * qx, yy = qy * qy, zz = qz * qz;
		double xy = qx * qy, xz = qx * qz, yz = qy * qz;
		double wxq = qw * qx, wyq = qw * qy, wzq = qw * qz;
		double ex = Math.abs(1 - 2 * (yy + zz)) * hx + Math.abs(2 * (xy - wzq)) * hy + Math.abs(2 * (xz + wyq)) * hz;
		double ey = Math.abs(2 * (xy + wzq)) * hx + Math.abs(1 - 2 * (xx + zz)) * hy + Math.abs(2 * (yz - wxq)) * hz;
		double ez = Math.abs(2 * (xz - wyq)) * hx + Math.abs(2 * (yz + wxq)) * hy + Math.abs(1 - 2 * (xx + yy)) * hz;
		bounds(step, ex, ey, ez);
	}

	private void bounds(double step, double ex, double ey, double ez) {
		margin = PhysicsWorld.CONTACT_MARGIN + step * speed();
		minX = x - ex - margin;
		minY = y - ey - margin;
		minZ = z - ez - margin;
		maxX = x + ex + margin;
		maxY = y + ey + margin;
		maxZ = z + ez + margin;
	}

	/** How far the shape reaches above and below its centre in its current pose. */
	public double halfHeight() {
		if (capsule != null) {
			tmp.set(-capsule.sin, capsule.cos, 0).rotate(qx, qy, qz, qw);
			return capsule.radius + capsule.half * Math.abs(tmp.y);
		}
		double xx = qx * qx, yy = qy * qy, zz = qz * qz;
		double xy = qx * qy, yz = qy * qz, wx = qw * qx, wz = qw * qz;
		return Math.abs(2 * (xy + wz)) * hx + Math.abs(1 - 2 * (xx + zz)) * hy + Math.abs(2 * (yz - wx)) * hz;
	}

	/** Upper bound on the speed of any point of the shape. */
	double speed() {
		return Math.sqrt(vx * vx + vy * vy + vz * vz) + spinSpeed();
	}

	/** Speed bound from spin alone. */
	double spinSpeed() {
		double reach = capsule == null ? Math.sqrt(hx * hx + hy * hy + hz * hz) : capsule.half + capsule.radius;
		return Math.sqrt(wx * wx + wy * wy + wz * wz) * reach;
	}

	/** Set while an external push acts on the body during the current step. */
	boolean pushed;

	boolean overlaps(Body o) {
		return minX <= o.maxX && maxX >= o.minX && minY <= o.maxY && maxY >= o.minY && minZ <= o.maxZ && maxZ >= o.minZ;
	}
}
