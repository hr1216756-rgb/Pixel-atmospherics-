package id.pixelatmos;

/** Sunlight pouring through the water surface: slanted, stepped light shafts that sway and flicker. */
final class WaterShafts {
	private static final int STEPS = 6;

	private WaterShafts() { }

	static void draw(Config c, Buf b, Frame f, World w, ShoreGrid g) {
		if (!c.waterShafts || g.kind == null || !f.hasSky || f.sunY < 0.05) return;
		float intensity = c.shaftIntensity * Mx.smooth(0.05f, 0.45f, (float) f.sunY) * (1f - 0.75f * f.rain);
		if (intensity < 0.01f) return;

		double slopeX = Mx.clamp(-f.sunX / f.sunY * 0.45, -1.2, 1.2);
		double slopeZ = Mx.clamp(-f.sunZ / f.sunY * 0.45, -1.2, 1.2);
		int reach = Math.min(g.radius - 1, 18);
		double reach2 = (reach + 3.0) * (reach + 3.0);
		int pcx = (int) Math.floor(f.camX), pcz = (int) Math.floor(f.camZ);
		int count = 0;

		for (int gz = -reach; gz <= reach; gz += 2) {
			for (int gx = -reach; gx <= reach; gx += 2) {
				int wx = Math.floorDiv(pcx + gx, 2) * 2, wz = Math.floorDiv(pcz + gz, 2) * 2;
				float h = Mx.hashf(wx, 5, wz);
				if (h > 0.62f) continue;
				int cellX = wx + (Mx.hash(wx, 1, wz) & 1), cellZ = wz + ((Mx.hash(wx, 2, wz) >> 1) & 1);
				int i = cellX - g.originX, j = cellZ - g.originZ;
				if (!g.inside(i, j) || g.kind[j * g.size + i] != ShoreGrid.WATER) continue;

				double ax = cellX + 0.5 + (Mx.hashf(wx, 6, wz) - 0.5) * 0.8;
				double az = cellZ + 0.5 + (Mx.hashf(wx, 7, wz) - 0.5) * 0.8;
				double dx = ax - f.camX, dz = az - f.camZ;
				double d2 = dx * dx + dz * dz;
				if (d2 > reach2) continue;

				int depth = g.depthAt(w, i, j);
				double len = Math.min(depth, c.shaftLength);
				if (len < 1.5) continue;
				if (++count > c.shaftCount) return;

				double top = g.top[j * g.size + i] - 0.03;
				double angle = Mx.hashf(wx, 8, wz) * Math.PI;
				double e1x = Math.cos(angle), e1z = Math.sin(angle);
				double e2x = -e1z, e2z = e1x;
				double width = c.shaftWidth * (0.7 + 0.9 * Mx.hashf(wx, 9, wz))
					* (1.0 + 0.15 * Math.sin(f.time * 1.2 * c.shaftSway + h * 6.28));
				double distFade = 1.0 - Math.sqrt(d2) / (reach + 3.0);
				float flicker = (float) (0.65 + 0.35 * Math.sin(f.time * 1.6 + h * 40));

				for (int k = 0; k < STEPS; k++) {
					double t0 = k / (double) STEPS, t1 = (k + 1) / (double) STEPS;
					double sway0 = Math.sin(f.time * 0.8 * c.shaftSway + h * 6.28) * 0.4 * c.shaftSway * t0;
					double sway1 = Math.sin(f.time * 0.8 * c.shaftSway + h * 6.28) * 0.4 * c.shaftSway * t1;
					double w0 = width * (0.5 + 0.5 * t0), w1 = width * (0.5 + 0.5 * t1);
					double cx0 = ax + slopeX * len * t0 + sway0, cz0 = az + slopeZ * len * t0 + sway0 * 0.6;
					double cx1 = ax + slopeX * len * t1 + sway1, cz1 = az + slopeZ * len * t1 + sway1 * 0.6;
					double y0 = top - len * t0, y1 = top - len * t1;
					float a = 0.20f * intensity * flicker * (float) distFade * (float) Math.pow(1.0 - t0, 1.5);
					if (a < 0.006f) continue;
					int col = Mx.argb(0.80f, 0.96f, 1f, a);
					b.quad(cx0 - e1x * w0, y0, cz0 - e1z * w0,
						cx1 - e1x * w1, y1, cz1 - e1z * w1,
						cx1 + e1x * w1, y1, cz1 + e1z * w1,
						cx0 + e1x * w0, y0, cz0 + e1z * w0, col);
					b.quad(cx0 - e2x * w0, y0, cz0 - e2z * w0,
						cx1 - e2x * w1, y1, cz1 - e2z * w1,
						cx1 + e2x * w1, y1, cz1 + e2z * w1,
						cx0 + e2x * w0, y0, cz0 + e2z * w0, col);
				}
			}
		}
	}
}
