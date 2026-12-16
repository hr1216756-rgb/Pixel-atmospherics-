package id.pixelatmos;

/**
 * Big chunky voxel clouds in a pixel-Ghibli style: bright white tops, stepped domes, flat lavender-blue
 * undersides. The field scrolls with a steady drift; the grid slides under the camera so voxels never pop.
 */
final class Clouds {
	private static final float[][] DAY = {
		{1.00f, 1.00f, 1.00f},   // top
		{0.93f, 0.96f, 1.00f},   // upper side
		{0.70f, 0.74f, 0.92f},   // lower side
		{0.58f, 0.64f, 0.86f},   // underside
	};
	private static final float[][] TWILIGHT = {
		{1.00f, 0.86f, 0.76f},
		{1.00f, 0.80f, 0.70f},
		{0.62f, 0.50f, 0.75f},
		{0.50f, 0.42f, 0.68f},
	};
	private static final float[][] NIGHT = {
		{0.20f, 0.22f, 0.34f},
		{0.15f, 0.17f, 0.29f},
		{0.11f, 0.13f, 0.24f},
		{0.08f, 0.10f, 0.20f},
	};
	private static final float[][] STORM = {
		{0.66f, 0.69f, 0.76f},
		{0.58f, 0.61f, 0.70f},
		{0.46f, 0.49f, 0.60f},
		{0.38f, 0.41f, 0.53f},
	};

	private Clouds() { }

	static void draw(Config c, Buf b, Frame f) {
		if (!c.clouds || !f.hasSky) return;

		final double s = c.cloudCell;
		final double vh = s * 0.55;
		final int n = (int) Math.ceil(c.cloudRadius / s);
		final int w = n * 2 + 1;
		final int maxLayers = Mx.clamp(Math.round(4f * c.cloudThickness), 1, 8);

		double driftAngle = Math.toRadians(c.windAngle);
		double drift = f.time * 1.1 * c.cloudSpeed;
		double dx = Math.cos(driftAngle) * drift, dz = Math.sin(driftAngle) * drift;
		long shiftI = (long) Math.floor(dx / s), shiftJ = (long) Math.floor(dz / s);
		double offX = dx - shiftI * s, offZ = dz - shiftJ * s;
		int ci = (int) Math.floor(f.camX / s), cj = (int) Math.floor(f.camZ / s);

		float coverage = Math.min(1f, c.cloudCoverage + 0.25f * f.rain);
		float threshold = 0.78f - 0.5f * coverage;
		float freq = 0.085f / c.cloudScale;

		int[] layers = new int[w * w];
		for (int bj = 0; bj < w; bj++) {
			for (int ai = 0; ai < w; ai++) {
				long gi = (long) ci + ai - n, gj = (long) cj + bj - n;
				int ni = (int) (gi - shiftI), nj = (int) (gj - shiftJ);
				float v = Mx.fbm(ni * freq, nj * freq, 3);
				float h = Mx.clamp01((v - threshold) / 0.22f);
				if (h <= 0f) continue;
				int want = 1 + (int) (Math.pow(h, 0.8) * (maxLayers - 1 + 0.999));
				int have = 1;
				while (have < want && (Mx.hash(ni, have, nj) & 255) > 36 * have) have++;
				layers[bj * w + ai] = have;
			}
		}

		float[][] pal = palette(f, c.cloudShade);
		float[] haze = Haze.color(c, f);
		double radius = c.cloudRadius;
		double sunHX = f.sunX, sunHZ = f.sunZ;

		for (int bj = 0; bj < w; bj++) {
			for (int ai = 0; ai < w; ai++) {
				int count = layers[bj * w + ai];
				if (count == 0) continue;
				long gi = (long) ci + ai - n, gj = (long) cj + bj - n;
				double x0 = gi * s + offX, z0 = gj * s + offZ, x1 = x0 + s, z1 = z0 + s;
				double mx = x0 + s / 2 - f.camX, mz = z0 + s / 2 - f.camZ;
				double dist = Math.sqrt(mx * mx + mz * mz);
				if (dist > radius) continue;
				float fade = Mx.clamp01((float) ((radius - dist) / (radius * 0.3)));
				float alpha = fade * c.cloudOpacity;
				if (alpha < 0.02f) continue;
				float air = (float) (0.45 * dist / radius);

				int west = ai > 0 ? layers[bj * w + ai - 1] : 0;
				int east = ai < w - 1 ? layers[bj * w + ai + 1] : 0;
				int north = bj > 0 ? layers[(bj - 1) * w + ai] : 0;
				int south = bj < w - 1 ? layers[(bj + 1) * w + ai] : 0;

				for (int k = 0; k < count; k++) {
					double y0 = c.cloudHeight + k * vh, y1 = y0 + vh;
					float kLo = k / (float) maxLayers, kHi = (k + 1) / (float) maxLayers;

					if (k == count - 1) {
						int col = shade(pal[0], haze, air, alpha, 1f);
						b.quad(x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, col);
					}
					if (k == 0) {
						int col = shade(pal[3], haze, air, alpha, 1f);
						b.quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, col);
					}
					if (west <= k) side(b, pal, haze, air, alpha, kLo, kHi, x0, z0, x0, z1, y0, y1, -1 * sunHX);
					if (east <= k) side(b, pal, haze, air, alpha, kLo, kHi, x1, z0, x1, z1, y0, y1, sunHX);
					if (north <= k) side(b, pal, haze, air, alpha, kLo, kHi, x0, z0, x1, z0, y0, y1, -1 * sunHZ);
					if (south <= k) side(b, pal, haze, air, alpha, kLo, kHi, x0, z1, x1, z1, y0, y1, sunHZ);
				}
			}
		}
	}

	private static void side(Buf b, float[][] pal, float[] haze, float air, float alpha, float kLo, float kHi,
							 double xa, double za, double xb, double zb, double y0, double y1, double facingSun) {
		float lit = (float) (0.94 + 0.08 * Mx.clamp(facingSun, -1, 1));
		float[] lo = mix(pal[2], pal[1], kLo * 1.3f);
		float[] hi = mix(pal[2], pal[1], kHi * 1.3f);
		int cLo = shade(lo, haze, air, alpha, lit);
		int cHi = shade(hi, haze, air, alpha, lit);
		b.quad(xa, y0, za, cLo, xb, y0, zb, cLo, xb, y1, zb, cHi, xa, y1, za, cHi);
	}

	private static float[] mix(float[] a, float[] b, float t) {
		t = Mx.clamp01(t);
		return new float[] {Mx.lerp(a[0], b[0], t), Mx.lerp(a[1], b[1], t), Mx.lerp(a[2], b[2], t)};
	}

	private static int shade(float[] c, float[] haze, float air, float alpha, float light) {
		float r = Mx.lerp(c[0] * light, haze[0], air);
		float g = Mx.lerp(c[1] * light, haze[1], air);
		float bl = Mx.lerp(c[2] * light, haze[2], air);
		return Mx.argb(r, g, bl, alpha);
	}

	private static float[][] palette(Frame f, float shade) {
		float[][] out = new float[4][3];
		for (int k = 0; k < 4; k++) {
			for (int ch = 0; ch < 3; ch++) {
				float v = Mx.lerp(NIGHT[k][ch], DAY[k][ch], f.daylight);
				v = Mx.lerp(v, TWILIGHT[k][ch], f.twilight * 0.85f);
				v = Mx.lerp(v, STORM[k][ch], f.rain * 0.8f * f.daylight);
				out[k][ch] = v;
			}
		}
		// the shade slider scales how far the shadowed faces drop below the sunlit top
		for (int k = 1; k < 4; k++) {
			for (int ch = 0; ch < 3; ch++) out[k][ch] = Mx.lerp(out[0][ch], out[k][ch], shade);
		}
		return out;
	}
}
