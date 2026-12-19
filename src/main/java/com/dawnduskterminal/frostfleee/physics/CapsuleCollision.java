package com.dawnduskterminal.frostfleee.physics;

/** Narrow phase for swept spheres. All scratch space belongs to one BoxCollision query. */
final class CapsuleCollision {
	private static final double EPS = 1e-10;
	private final double[] c = new double[3], d = new double[3], n = new double[3];
	private final double[] cuts = new double[8];

	boolean pair(BoxCollision out, Body.Capsule a, Body.Capsule b, double margin) {
		double ax = out.xa[3], ay = out.xa[4], az = out.xa[5];
		double bx = out.xb[3], by = out.xb[4], bz = out.xb[5];
		double rx = out.ca[0] - out.cb[0], ry = out.ca[1] - out.cb[1], rz = out.ca[2] - out.cb[2];
		double ab = ax * bx + ay * by + az * bz;
		double ar = ax * rx + ay * ry + az * rz, br = bx * rx + by * ry + bz * rz;
		double cx = ay * bz - az * by, cy = az * bx - ax * bz, cz = ax * by - ay * bx;
		double cross2 = cx * cx + cy * cy + cz * cz;
		double s, t;
		if (cross2 > EPS * EPS) {
			// Closest points on the lines, clamped to the segments. If B clamps, project back onto A.
			double along = (by * rz - bz * ry) * cx + (bz * rx - bx * rz) * cy + (bx * ry - by * rx) * cz;
			s = Math.clamp(along / cross2, -a.half, a.half);
			t = Math.clamp(br + s * ab, -b.half, b.half);
			s = Math.clamp(t * ab - ar, -a.half, a.half);
		} else {
			s = Math.clamp(-ar - b.half, -a.half, a.half);
			t = Math.clamp(br + s * ab, -b.half, b.half);
		}
		double x = rx + s * ax - t * bx, y = ry + s * ay - t * by, z = rz + s * az - t * bz;
		double distance = Math.sqrt(x * x + y * y + z * z);
		double gap = distance - (a.radius + b.radius);
		if (gap > margin) return false;
		if (distance < EPS) {
			// Crossing axes separate along their common perpendicular. Coincident axes need a fixed perpendicular.
			if (cross2 > EPS * EPS && a.half > 0 && b.half > 0) {
				x = cx;
				y = cy;
				z = cz;
			} else {
				double[] axis = a.half > 0 ? out.xa : out.xb;
				x = Math.abs(axis[4]) > 0.9 ? axis[4] : -axis[5];
				y = Math.abs(axis[4]) > 0.9 ? -axis[3] : 0;
				z = Math.abs(axis[4]) > 0.9 ? 0 : axis[3];
			}
			distance = Math.sqrt(x * x + y * y + z * z);
		}
		out.nx = x / distance;
		out.ny = y / distance;
		out.nz = z / distance;
		pairPoint(out, a, b, s, t, gap);
		if (cross2 < 0.05 * 0.05 && a.half > 0 && b.half > 0) {
			secondSupport(out, a, b, s, margin);
		}
		return true;
	}

	/** Nearly parallel sides can rock on a single contact. Intersect another normal line with both surfaces. */
	private static void secondSupport(BoxCollision out, Body.Capsule a, Body.Capsule b, double start, double margin) {
		double ax = out.xa[3], ay = out.xa[4], az = out.xa[5];
		double bx = out.xb[3], by = out.xb[4], bz = out.xb[5];
		double sa = ax * out.nx + ay * out.ny + az * out.nz;
		double sb = bx * out.nx + by * out.ny + bz * out.nz;
		if (Math.abs(sa) > 0.05 || Math.abs(sb) > 0.05) return;
		double rx = out.ca[0] - out.cb[0], ry = out.ca[1] - out.cb[1], rz = out.ca[2] - out.cb[2];
		// In the plane perpendicular to the normal, project A(s) onto B(t) and clip to their shared span.
		double px = bx - sb * out.nx, py = by - sb * out.ny, pz = bz - sb * out.nz;
		double offset = rx * px + ry * py + rz * pz, slope = ax * px + ay * py + az * pz;
		double extent = b.half * (1 - sb * sb);
		double lo = Math.max(-a.half, (-Math.copySign(extent, slope) - offset) / slope);
		double hi = Math.min(a.half, (Math.copySign(extent, slope) - offset) / slope);
		if (hi - lo <= EPS) return;
		double s = start - lo > hi - start ? lo : hi;
		double t = (offset + slope * s) / (1 - sb * sb);
		double x = rx + s * ax - t * bx, y = ry + s * ay - t * by, z = rz + s * az - t * bz;
		double distance = x * out.nx + y * out.ny + z * out.nz;
		x -= distance * out.nx;
		y -= distance * out.ny;
		z -= distance * out.nz;
		double radius2 = b.radius * b.radius - (x * x + y * y + z * z);
		if (radius2 <= 0 || distance < -EPS) return;
		double ra = reach(a.radius, a.half, s, sa);
		double gap = distance - ra - reach(Math.sqrt(radius2), b.half, t, -sb);
		if (gap > margin) return;
		out.pa[3] = out.ca[0] + s * ax - ra * out.nx;
		out.pa[4] = out.ca[1] + s * ay - ra * out.ny;
		out.pa[5] = out.ca[2] + s * az - ra * out.nz;
		out.pb[3] = out.pa[3] - gap * out.nx;
		out.pb[4] = out.pa[4] - gap * out.ny;
		out.pb[5] = out.pa[5] - gap * out.nz;
		out.depth[out.count++] = gap;
	}

	private static void pairPoint(BoxCollision out, Body.Capsule a, Body.Capsule b, double s, double t, double gap) {
		int at = out.count * 3;
		out.pa[at] = out.ca[0] + s * out.xa[3] - a.radius * out.nx;
		out.pa[at + 1] = out.ca[1] + s * out.xa[4] - a.radius * out.ny;
		out.pa[at + 2] = out.ca[2] + s * out.xa[5] - a.radius * out.nz;
		out.pb[at] = out.cb[0] + t * out.xb[3] + b.radius * out.nx;
		out.pb[at + 1] = out.cb[1] + t * out.xb[4] + b.radius * out.ny;
		out.pb[at + 2] = out.cb[2] + t * out.xb[5] + b.radius * out.nz;
		out.depth[out.count++] = gap;
	}

	boolean box(BoxCollision out, Body.Capsule capsule, boolean first, double margin, boolean upward) {
		double[] center = first ? out.ca : out.cb, box = first ? out.cb : out.ca;
		double[] axis = first ? out.xa : out.xb, basis = first ? out.xb : out.xa, h = first ? out.hb : out.ha;
		// Express the centre line c + t d in box space, with t in [-half, half].
		for (int i = 0; i < 3; i++) {
			int j = 3 * i;
			c[i] = (center[0] - box[0]) * basis[j] + (center[1] - box[1]) * basis[j + 1] + (center[2] - box[2]) * basis[j + 2];
			d[i] = axis[3] * basis[j] + axis[4] * basis[j + 1] + axis[5] * basis[j + 2];
		}
		if (upward) return face(out, capsule, first, margin, 1, 1);
		double t = closest(h, capsule.half);
		double distance2 = 0;
		for (int i = 0; i < 3; i++) {
			double p = c[i] + t * d[i];
			n[i] = p - Math.clamp(p, -h[i], h[i]);
			distance2 += n[i] * n[i];
		}
		double distance = Math.sqrt(distance2);
		if (distance < EPS) return inside(out, capsule, first, margin, h);
		if (distance - capsule.radius > margin) return false;
		for (int i = 0; i < 3; i++) {
			if (n[(i + 1) % 3] == 0 && n[(i + 2) % 3] == 0) {
				return face(out, capsule, first, margin, i, Math.signum(n[i]));
			}
		}
		for (int i = 0; i < 3; i++) n[i] /= distance;
		point(out, first, t, capsule.radius, distance - capsule.radius);
		return true;
	}

	/** Between crossings of the six slab planes, squared distance to the box is a single quadratic in t. */
	private double closest(double[] h, double half) {
		if (half == 0) return 0;
		int size = 0;
		cuts[size++] = -half;
		for (int i = 0; i < 3; i++) {
			if (d[i] == 0) continue;
			for (int sign = -1; sign <= 1; sign += 2) {
				double t = (sign * h[i] - c[i]) / d[i];
				if (t > -half && t < half) cuts[size++] = t;
			}
		}
		cuts[size++] = half;
		java.util.Arrays.sort(cuts, 0, size);
		double best = Double.MAX_VALUE, result = 0;
		for (int k = 1; k < size; k++) {
			double lo = cuts[k - 1], hi = cuts[k], mid = (lo + hi) * 0.5;
			double slope = 0, curvature = 0;
			for (int i = 0; i < 3; i++) {
				double x = c[i] + mid * d[i];
				if (Math.abs(x) > h[i]) {
					slope += d[i] * (c[i] - Math.copySign(h[i], x));
					curvature += d[i] * d[i];
				}
			}
			double t = curvature == 0 ? mid : Math.clamp(-slope / curvature, lo, hi);
			double dist = 0;
			for (int i = 0; i < 3; i++) {
				double gap = Math.max(0, Math.abs(c[i] + t * d[i]) - h[i]);
				dist += gap * gap;
			}
			if (dist < best) {
				best = dist;
				result = t;
			}
		}
		return result;
	}

	/** When the centre line intersects the box, its shortest exit is a box face or a segment/edge cross axis. */
	private boolean inside(BoxCollision out, Body.Capsule capsule, boolean first, double margin, double[] h) {
		double best = -Double.MAX_VALUE;
		int face = -1, edge = -1;
		for (int i = 0; i < 3; i++) {
			double gap = Math.abs(c[i]) - h[i] - capsule.half * Math.abs(d[i]);
			if (gap > best) {
				best = gap;
				face = i;
			}
		}
		for (int i = 0; i < 3 && capsule.half > 0; i++) {
			int j = (i + 1) % 3, k = (i + 2) % 3;
			double len = Math.sqrt(d[j] * d[j] + d[k] * d[k]);
			if (len < EPS) continue;
			double offset = c[j] * d[k] - c[k] * d[j];
			double gap = (Math.abs(offset) - h[j] * Math.abs(d[k]) - h[k] * Math.abs(d[j])) / len;
			if (gap > best + EPS) {
				best = gap;
				edge = i;
				n[i] = 0;
				n[j] = d[k] * Math.copySign(1 / len, offset);
				n[k] = -d[j] * Math.copySign(1 / len, offset);
			}
		}
		if (edge < 0) return face(out, capsule, first, margin, face, c[face] < 0 ? -1 : 1);
		if (best - capsule.radius > margin) return false;
		int j = (edge + 1) % 3, k = (edge + 2) % 3;
		double t = ((Math.copySign(h[j], n[j]) - c[j]) * d[j] + (Math.copySign(h[k], n[k]) - c[k]) * d[k])
				/ (d[j] * d[j] + d[k] * d[k]);
		point(out, first, t, capsule.radius, best - capsule.radius);
		return true;
	}

	/** Clip the centre line to the face footprint. A nearly level cylinder gets a second support point. */
	private boolean face(BoxCollision out, Body.Capsule capsule, boolean first, double margin, int axis, double sign) {
		double[] h = first ? out.hb : out.ha;
		double lo = -capsule.half, hi = capsule.half;
		for (int i = 0; i < 3; i++) {
			n[i] = i == axis ? sign : 0;
			if (i == axis) continue;
			if (Math.abs(d[i]) < EPS) {
				if (Math.abs(c[i]) > h[i] + EPS) return false;
				continue;
			}
			double a = (-h[i] - c[i]) / d[i], b = (h[i] - c[i]) / d[i];
			lo = Math.max(lo, Math.min(a, b));
			hi = Math.min(hi, Math.max(a, b));
		}
		if (lo > hi + EPS) return false;
		double slope = sign * d[axis];
		double start = slope > 0 ? lo : hi, end = slope > 0 ? hi : lo;
		double offset = sign * c[axis] - h[axis];
		// Clipping can put even the first contact on the cylindrical flank instead of a spherical cap.
		double startReach = reach(capsule.radius, capsule.half, start, slope);
		double gap = offset + slope * start - startReach;
		if (gap > margin) return false;
		point(out, first, start, startReach, gap);
		if (hi - lo > EPS && Math.abs(slope) < 0.05) {
			double reach = reach(capsule.radius, capsule.half, end, slope);
			gap = offset + slope * end - reach;
			if (gap <= margin) point(out, first, end, reach, gap);
		}
		return true;
	}

	/** Distance along the inward normal from the axis to the cylindrical surface or the nearer spherical cap. */
	private static double reach(double radius, double half, double t, double slope) {
		double cos2 = 1 - slope * slope;
		if (cos2 <= 0) return radius + half + t * Math.signum(slope);
		double shift = Math.clamp(t - radius * slope / Math.sqrt(cos2), -half, half) - t;
		return Math.sqrt(Math.max(0, radius * radius - shift * shift * cos2)) - shift * slope;
	}

	private void point(BoxCollision out, boolean first, double t, double reach, double gap) {
		double[] basis = first ? out.xb : out.xa, axis = first ? out.xa : out.xb, center = first ? out.ca : out.cb;
		double[] pa = first ? out.pa : out.pb, pb = first ? out.pb : out.pa;
		int at = 3 * out.count;
		double x = n[0] * basis[0] + n[1] * basis[3] + n[2] * basis[6];
		double y = n[0] * basis[1] + n[1] * basis[4] + n[2] * basis[7];
		double z = n[0] * basis[2] + n[1] * basis[5] + n[2] * basis[8];
		pa[at] = center[0] + t * axis[3] - reach * x;
		pa[at + 1] = center[1] + t * axis[4] - reach * y;
		pa[at + 2] = center[2] + t * axis[5] - reach * z;
		pb[at] = pa[at] - gap * x;
		pb[at + 1] = pa[at + 1] - gap * y;
		pb[at + 2] = pa[at + 2] - gap * z;
		out.nx = first ? x : -x;
		out.ny = first ? y : -y;
		out.nz = first ? z : -z;
		out.depth[out.count++] = gap;
	}
}
