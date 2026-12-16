package id.pixelatmos;

/**
 * Sunlight pouring through the water surface, seen from below: pale columns made of one-block bands that
 * step sideways in pixel increments as they sink. Only drawn while the camera is underwater, because from
 * above they read as floating wedges over the sea.
 */
final class WaterShafts {
	private static final int SPACING = 3;

	private WaterShafts() { }

	static void draw(Config c, Buf b, Frame f, World w, ShoreGrid g) {
		if (!c.waterShafts || g.kind == null || !f.hasSky || !f.underwater || f.sunY < 0.08) return;
		float intensity = c.shaftIntensity * Mx.smooth(0.08f, 0.5f, (float) f.sunY) * (1f - 0.7f * f.rain);
		if (intensity < 0.01f) return;

		// light bends towards the vertical in water, so the slant is only part of the sun's
		double slopeX = Mx.clamp(-f.sunX / f.sunY * 0.55, -1.0, 1.0);
		double slopeZ = Mx.clamp(-f.sunZ / f.sunY * 0.55, -1.0, 1.0);
		double ppb = c.pixelsPerBlock;
		int reach = Math.min(g.radius - 1, 16);
		double reach2 = (reach + 2.0) * (reach + 2.0);
		int pcx = (int) Math.floor(f.camX), pcz = (int) Math.floor(f.camZ);
		int shown = 0;

		for (int gz = -reach; gz <= reach; gz += SPACING) {
			for (int gx = -reach; gx <= reach; gx += SPACING) {
				int wx = Math.floorDiv(pcx + gx, SPACING) * SPACING, wz = Math.floorDiv(pcz + gz, SPACING) * SPACING;
				float h = Mx.hashf(wx, 5, wz);
				if (h > 0.55f) continue;
				int cellX = wx + (Mx.hash(wx, 1, wz) & 1), cellZ = wz + ((Mx.hash(wx, 2, wz) >> 1) & 1);
				int i = cellX - g.originX, j = cellZ - g.originZ;
				if (!g.inside(i, j) || g.kind[j * g.size + i] != ShoreGrid.WATER) continue;

				double ax = snap(cellX + 0.5 + (Mx.hashf(wx, 6, wz) - 0.5) * 1.2, ppb);
				double az = snap(cellZ + 0.5 + (Mx.hashf(wx, 7, wz) - 0.5) * 1.2, ppb);
				double dx = ax - f.camX, dz = az - f.camZ;
				double d2 = dx * dx + dz * dz;
				if (d2 > reach2) continue;

				int depth = g.depthAt(w, i, j);
				int len = Math.min(depth, c.shaftLength);
				if (len < 2) continue;
				if (++shown > c.shaftCount) return;

				double top = g.top[j * g.size + i];
				double half = snap((0.5 + 0.6 * Mx.hashf(wx, 9, wz)) * c.shaftWidth, ppb);
				double dist = Math.sqrt(d2);
				float distFade = (1f - (float) (dist / (reach + 2.0))) * Mx.smooth(1.5f, 4f, (float) dist);
				float flicker = (float) (0.75 + 0.25 * Math.sin(f.time * 1.3 + h * 40));
				double sway = Math.sin(f.time * 0.5 * c.shaftSway + h * 6.28) * 0.5 * c.shaftSway;

				int bands = len * 2;
				for (int k = 0; k < bands; k++) {
					double fall = k / (double) (bands - 1);
					float a = 0.12f * intensity * flicker * distFade * (float) Math.pow(1.0 - fall, 1.2);
					if (a < 0.01f) continue;
					double depthAt = (k + 0.5) * 0.5;
					double ox = snap(slopeX * depthAt + sway * fall, ppb);
					double oz = snap(slopeZ * depthAt + sway * 0.6 * fall, ppb);
					double cx = ax + ox, cz = az + oz;
					double y1 = top - k * 0.5 - 0.02, y0 = y1 - 0.5;
					int col = Mx.argb(0.82f, 0.96f, 1f, a);
					b.quad(cx - half, y0, cz, cx + half, y0, cz, cx + half, y1, cz, cx - half, y1, cz, col);
					b.quad(cx, y0, cz - half, cx, y0, cz + half, cx, y1, cz + half, cx, y1, cz - half, col);
				}
			}
		}
	}

	private static double snap(double v, double ppb) { return Math.round(v * ppb) / ppb; }
}
