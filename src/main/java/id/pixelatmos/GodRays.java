package id.pixelatmos;

/**
 * Light shafts fanning out from the sun. They are real geometry on a plane facing the sun, so
 * trees and hills in front of it cut the rays by depth, which is what makes them look like they
 * shine through gaps in the canopy.
 */
final class GodRays {
	private static final int BANDS = 6;
	private static final int GLOW_SIDES = 12;

	private GodRays() { }

	static void draw(Config c, Buf b, Frame f) {
		if (!c.godRays || !f.hasSky || !f.sunUp || f.underwater) return;
		float elev = (float) f.sunY;
		float horizon = Mx.smooth(-0.06f, 0.06f, elev);
		float low = 1f - Mx.smooth(0.1f, 0.65f, elev);
		float intensity = c.godRayIntensity * horizon * (0.45f + 0.55f * low) * (1f - 0.85f * f.rain);
		if (intensity < 0.01f) return;
		double facing = f.lookX * f.sunX + f.lookY * f.sunY + f.lookZ * f.sunZ;
		if (facing < -0.35) return;

		double dist = Mx.clamp(f.viewDist * 0.85, 48, 150);
		double cx = f.camX + f.sunX * dist, cy = f.camY + f.sunY * dist, cz = f.camZ + f.sunZ * dist;

		// basis of the plane perpendicular to the sun direction
		double upX = 0, upY = 1, upZ = 0;
		if (Math.abs(f.sunY) > 0.95) { upX = 1; upY = 0; }
		double ux = upY * f.sunZ - upZ * f.sunY;
		double uy = upZ * f.sunX - upX * f.sunZ;
		double uz = upX * f.sunY - upY * f.sunX;
		double ul = Math.sqrt(ux * ux + uy * uy + uz * uz);
		ux /= ul; uy /= ul; uz /= ul;
		double vx = f.sunY * uz - f.sunZ * uy;
		double vy = f.sunZ * ux - f.sunX * uz;
		double vz = f.sunX * uy - f.sunY * ux;

		float warm = Mx.clamp01(low * c.godRayWarmth * 2f);
		float cr = Mx.lerp(1.0f, 1.0f, warm), cg = Mx.lerp(0.97f, 0.66f, warm), cb = Mx.lerp(0.88f, 0.34f, warm);

		int n = c.godRayCount;
		float baseAlpha = 0.09f * intensity;
		for (int i = 0; i < n; i++) {
			float h1 = Mx.hashf(i, 1, 11), h2 = Mx.hashf(i, 2, 11), h3 = Mx.hashf(i, 3, 11);
			double theta = (i + h1 * 0.8) / n * Math.PI * 2;
			if (c.godRayShimmer) theta += Math.sin(f.time * 0.15 + h2 * 6.28) * 0.025;
			double halfAngle = Math.PI / n * (0.25 + 0.5 * h2);
			double length = dist * 0.75 * (0.55 + h3 * 0.9) * c.godRayLength;
			float shimmer = c.godRayShimmer ? (float) (0.72 + 0.28 * Math.sin(f.time * 0.8 + i * 1.7)) : 1f;
			for (int k = 0; k < BANDS; k++) {
				double r0 = length * (0.03 + 0.97 * k / BANDS);
				double r1 = length * (0.03 + 0.97 * (k + 1) / BANDS);
				double w0 = halfAngle * (0.35 + 0.65 * r0 / length);
				double w1 = halfAngle * (0.35 + 0.65 * r1 / length);
				float a = baseAlpha * shimmer * (float) Math.pow(1.0 - k / (double) BANDS, 1.6);
				if (a < 0.004f) continue;
				int col = Mx.argb(cr, cg, cb, a);
				b.quad(
					cx + (Math.cos(theta - w0) * ux + Math.sin(theta - w0) * vx) * r0,
					cy + (Math.cos(theta - w0) * uy + Math.sin(theta - w0) * vy) * r0,
					cz + (Math.cos(theta - w0) * uz + Math.sin(theta - w0) * vz) * r0,
					cx + (Math.cos(theta - w1) * ux + Math.sin(theta - w1) * vx) * r1,
					cy + (Math.cos(theta - w1) * uy + Math.sin(theta - w1) * vy) * r1,
					cz + (Math.cos(theta - w1) * uz + Math.sin(theta - w1) * vz) * r1,
					cx + (Math.cos(theta + w1) * ux + Math.sin(theta + w1) * vx) * r1,
					cy + (Math.cos(theta + w1) * uy + Math.sin(theta + w1) * vy) * r1,
					cz + (Math.cos(theta + w1) * uz + Math.sin(theta + w1) * vz) * r1,
					cx + (Math.cos(theta + w0) * ux + Math.sin(theta + w0) * vx) * r0,
					cy + (Math.cos(theta + w0) * uy + Math.sin(theta + w0) * vy) * r0,
					cz + (Math.cos(theta + w0) * uz + Math.sin(theta + w0) * vz) * r0,
					col);
			}
		}

		if (c.sunGlow) {
			for (int k = 0; k < 5; k++) {
				double radius = dist * (0.035 + 0.045 * k);
				float a = 0.10f * intensity * (1f - k / 5f);
				int col = Mx.argb(cr, cg, cb, a);
				for (int s = 0; s < GLOW_SIDES; s++) {
					double t0 = s * Math.PI * 2 / GLOW_SIDES, t1 = (s + 1) * Math.PI * 2 / GLOW_SIDES;
					double x0 = cx + (Math.cos(t0) * ux + Math.sin(t0) * vx) * radius;
					double y0 = cy + (Math.cos(t0) * uy + Math.sin(t0) * vy) * radius;
					double z0 = cz + (Math.cos(t0) * uz + Math.sin(t0) * vz) * radius;
					double x1 = cx + (Math.cos(t1) * ux + Math.sin(t1) * vx) * radius;
					double y1 = cy + (Math.cos(t1) * uy + Math.sin(t1) * vy) * radius;
					double z1 = cz + (Math.cos(t1) * uz + Math.sin(t1) * vz) * radius;
					b.quad(cx, cy, cz, x0, y0, z0, x1, y1, z1, x1, y1, z1, col);
				}
			}
		}
	}
}
