package id.pixelatmos;

/**
 * Rolling foam lines that follow the coast towards the beach, a swash of foam that creeps up the sand
 * and retreats, and a band of wet sand behind it. All of it is made of pixel-sized flat quads.
 */
final class Waves {
	private Waves() { }

	static void draw(Config c, Buf b, Frame f, ShoreGrid g) {
		if (!c.waves || g.kind == null || f.underwater) return;
		double t = f.time;
		int res = c.waveRes;
		double px = 1.0 / res;
		double range = Math.min(c.waveRange, g.radius - 2);
		double range2 = (range + 1.5) * (range + 1.5);
		double reach = c.waveReach;
		double hLen = Math.sqrt(f.lookX * f.lookX + f.lookZ * f.lookZ);
		double hx = hLen > 1e-4 ? f.lookX / hLen : 0, hz = hLen > 1e-4 ? f.lookZ / hLen : 1;
		boolean cullBehind = Math.abs(f.lookY) < 0.75;
		// foam is lit like everything else: dim and bluish at night instead of glowing white
		float lite = 0.28f + 0.72f * f.daylight;
		float dim = 0.35f + 0.65f * f.daylight;
		int foam = Mx.argb(0.93f * lite + 0.04f, 0.97f * lite + 0.05f, 1f * lite + 0.08f, 1f) & 0xFFFFFF;

		for (int j = 1; j < g.size - 1; j++) {
			for (int i = 1; i < g.size - 1; i++) {
				int idx = j * g.size + i;
				byte kind = g.kind[idx];
				if (kind != ShoreGrid.WATER && kind != ShoreGrid.LOW_LAND) continue;

				double cx = g.originX + i + 0.5, cz = g.originZ + j + 0.5;
				double dx = cx - f.camX, dz = cz - f.camZ;
				double d2 = dx * dx + dz * dz;
				if (d2 > range2) continue;
				if (cullBehind && d2 > 16 && dx * hx + dz * hz < -0.35 * Math.sqrt(d2)) continue;

				if (kind == ShoreGrid.WATER) {
					if (g.distLand[idx] > reach + 1) continue;
					water(c, b, g, i, j, cx - 0.5, cz - 0.5, res, px, reach, t, (0.5f + 0.5f * f.outdoor) * dim, foam);
				} else if (c.waveSwash && g.distWater[idx] < 1.6f) {
					sand(c, b, g, i, j, cx - 0.5, cz - 0.5, res, px, t, dim, foam);
				}
			}
		}
	}

	private static void water(Config c, Buf b, ShoreGrid g, int i, int j, double x0, double z0,
							  int res, double px, double reach, double t, float outdoor, int foam) {
		double y = g.top[j * g.size + i] + 0.02;
		for (int sz = 0; sz < res; sz++) {
			for (int sx = 0; sx < res; sx++) {
				double u = (sx + 0.5) / res, v = (sz + 0.5) / res;
				double wx = x0 + sx * px, wz = z0 + sz * px;
				double d = sample(g.distLand, g, i + u - 0.5, j + v - 0.5);
				if (d > reach || d < 0) continue;

				double phase = d / c.waveSpacing + t * c.waveSpeed * 0.35;
				double wave = Math.floor(phase);
				double fr = phase - wave;
				float line = fr < 0.11 ? 1f : (fr < 0.20 ? 0.4f : 0f);
				if (line > 0f) {
					float gap = Mx.value((float) (wx * 0.7 + t * 0.15), (float) (wz * 0.7));
					if (gap < 0.46f) line = 0f;
					line *= 0.55f + 0.45f * Mx.hashf((int) wave, 3, 9);
				}
				float env = Mx.clamp01((float) ((reach - d) / (reach * 0.35)));
				env *= 0.55f + 0.45f * (1f - (float) (d / reach));
				float alpha = c.waveOpacity * line * env;

				if (d < 0.7) {
					double pulse = 0.6 + 0.4 * Math.sin(t * c.waveSpeed * 1.1 + (wx + wz) * 0.4);
					alpha = Math.max(alpha, (float) (c.waveOpacity * 0.5 * pulse * (1.0 - d / 0.7)));
				}
				alpha *= outdoor;
				if (alpha < 0.03f) continue;
				b.flat(wx, wz, wx + px, wz + px, y, (Math.round(Mx.clamp01(alpha) * 255f) << 24) | foam);
			}
		}
	}

	private static void sand(Config c, Buf b, ShoreGrid g, int i, int j, double x0, double z0,
							 int res, double px, double t, float dim, int foam) {
		double y = g.top[j * g.size + i] + 0.015;
		double wave = 0.5 + 0.5 * Math.sin(t * c.waveSpeed * 0.9 + (x0 + z0) * 0.15);
		double swash = 0.15 + 0.85 * wave;
		for (int sz = 0; sz < res; sz++) {
			for (int sx = 0; sx < res; sx++) {
				double u = (sx + 0.5) / res, v = (sz + 0.5) / res;
				double wx = x0 + sx * px, wz = z0 + sz * px;
				double d = sample(g.distWater, g, i + u - 0.5, j + v - 0.5);
				if (d < 0) continue;
				double edge = 0.5 + swash;
				if (d <= edge) {
					float a = c.waveOpacity * 0.4f * dim * (float) (1.0 - wave * 0.5);
					if (d > edge - 0.12) a = Math.min(1f, a * 1.3f);
					if (a >= 0.03f) b.flat(wx, wz, wx + px, wz + px, y + 0.004, (Math.round(Mx.clamp01(a) * 255f) << 24) | foam);
				} else if (c.wetSand && d <= 1.6) {
					b.flat(wx, wz, wx + px, wz + px, y, Mx.argb(0.30f, 0.23f, 0.16f, 0.16f));
				}
			}
		}
	}

	/** Bilinear lookup between cell centres. Returns -1 when the point touches an unknown or far cell. */
	private static double sample(float[] field, ShoreGrid g, double fx, double fz) {
		int i0 = (int) Math.floor(fx), j0 = (int) Math.floor(fz);
		double tx = fx - i0, tz = fz - j0;
		double sum = 0;
		for (int dj = 0; dj <= 1; dj++) {
			for (int di = 0; di <= 1; di++) {
				int ii = i0 + di, jj = j0 + dj;
				if (!g.inside(ii, jj)) return -1;
				float v = field[jj * g.size + ii];
				if (v >= 90f || g.kind[jj * g.size + ii] == ShoreGrid.UNKNOWN) return -1;
				sum += v * (di == 0 ? 1 - tx : tx) * (dj == 0 ? 1 - tz : tz);
			}
		}
		return sum;
	}
}
