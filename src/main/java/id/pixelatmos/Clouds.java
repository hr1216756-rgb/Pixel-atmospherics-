package id.pixelatmos;

import java.util.Arrays;

/**
 * Chunky voxel cumulus in a pixel-Ghibli style: solid white domes with stepped silhouettes, soft blue-lavender
 * shading towards a flat underside. Opaque, drawn far to near, so it reads the same whether or not the
 * pipeline writes depth. The field drifts as a sliding grid so voxels never pop.
 */
final class Clouds {
	private static final float[][] DAY = {
		{1.00f, 1.00f, 1.00f},   // top
		{0.97f, 0.98f, 1.00f},   // upper side
		{0.86f, 0.90f, 0.98f},   // lower side
		{0.78f, 0.84f, 0.97f},   // underside
	};
	private static final float[][] TWILIGHT = {
		{1.00f, 0.88f, 0.78f},
		{1.00f, 0.82f, 0.72f},
		{0.66f, 0.54f, 0.78f},
		{0.54f, 0.46f, 0.72f},
	};
	private static final float[][] NIGHT = {
		{0.22f, 0.25f, 0.38f},
		{0.17f, 0.20f, 0.33f},
		{0.12f, 0.15f, 0.27f},
		{0.09f, 0.11f, 0.22f},
	};
	private static final float[][] STORM = {
		{0.68f, 0.71f, 0.78f},
		{0.60f, 0.63f, 0.72f},
		{0.48f, 0.51f, 0.62f},
		{0.40f, 0.43f, 0.55f},
	};

	private static int[] heights = new int[0];
	private static long[] order = new long[0];

	private Clouds() { }

	static void draw(Config c, Buf b, Frame f) {
		if (!c.clouds || !f.hasSky || f.underwater) return;

		final double s = c.cloudCell;
		final double vh = s * 0.62;
		// stay inside the far plane: it scales with the render distance
		final double radius = Math.min(c.cloudRadius, Math.max(160.0, f.viewDist * 3.0));
		final int n = (int) Math.ceil(radius / s);
		final int w = n * 2 + 1;
		final int maxLayers = Mx.clamp(Math.round(8f * c.cloudThickness), 1, 14);

		double driftAngle = Math.toRadians(c.windAngle);
		double drift = f.time * 1.1 * c.cloudSpeed;
		double dx = Math.cos(driftAngle) * drift, dz = Math.sin(driftAngle) * drift;
		long shiftI = (long) Math.floor(dx / s), shiftJ = (long) Math.floor(dz / s);
		double offX = dx - shiftI * s, offZ = dz - shiftJ * s;
		int ci = (int) Math.floor(f.camX / s), cj = (int) Math.floor(f.camZ / s);

		float coverage = Math.min(1f, c.cloudCoverage + 0.25f * f.rain);
		float threshold = 0.74f - 0.46f * coverage;
		float freq = 0.10f / c.cloudScale;

		if (heights.length < w * w) heights = new int[w * w];
		int[] hgt = heights;
		for (int bj = 0; bj < w; bj++) {
			for (int ai = 0; ai < w; ai++) {
				long gi = (long) ci + ai - n, gj = (long) cj + bj - n;
				int ni = (int) (gi - shiftI), nj = (int) (gj - shiftJ);
				float v = Mx.fbm(ni * freq, nj * freq, 3);
				// a second, finer noise puffs the silhouette into cauliflower steps
				v += 0.10f * (Mx.value(ni * freq * 3.3f + 5f, nj * freq * 3.3f) - 0.5f);
				float h = Mx.clamp01((v - threshold) / 0.26f);
				hgt[bj * w + ai] = h <= 0f ? 0 : 1 + Math.min(maxLayers - 1, (int) (Math.pow(h, 0.5) * maxLayers));
			}
		}

		double hx = Math.sqrt(f.lookX * f.lookX + f.lookZ * f.lookZ);
		double lx = hx > 1e-4 ? f.lookX / hx : 0, lz = hx > 1e-4 ? f.lookZ / hx : 1;
		boolean cull = Math.abs(f.lookY) < 0.7;

		if (order.length < w * w) order = new long[w * w];
		int count = 0;
		for (int bj = 0; bj < w; bj++) {
			for (int ai = 0; ai < w; ai++) {
				if (hgt[bj * w + ai] == 0) continue;
				long gi = (long) ci + ai - n, gj = (long) cj + bj - n;
				double mx = gi * s + offX + s / 2 - f.camX, mz = gj * s + offZ + s / 2 - f.camZ;
				double dist = Math.sqrt(mx * mx + mz * mz);
				if (dist > radius) continue;
				if (cull && dist > 3 * s && (mx * lx + mz * lz) < -0.3 * dist) continue;
				order[count++] = ((long) (dist * 8.0) << 24) | (bj * w + ai);
			}
		}
		Arrays.sort(order, 0, count);

		float[][] pal = palette(f, c.cloudShade);
		float[] haze = Haze.color(c, f);
		double sunHX = f.sunX, sunHZ = f.sunZ;

		for (int o = count - 1; o >= 0; o--) {
			int idx = (int) (order[o] & 0xFFFFFF);
			int bj = idx / w, ai = idx % w;
			int layers = hgt[idx];
			long gi = (long) ci + ai - n, gj = (long) cj + bj - n;
			double x0 = gi * s + offX, z0 = gj * s + offZ, x1 = x0 + s, z1 = z0 + s;
			double mx = x0 + s / 2 - f.camX, mz = z0 + s / 2 - f.camZ;
			double dist = Math.sqrt(mx * mx + mz * mz);
			float alpha = Mx.clamp01((float) ((radius - dist) / (radius * 0.2))) * c.cloudOpacity;
			if (alpha < 0.02f) continue;
			float air = (float) (0.55 * Math.pow(dist / radius, 0.8));

			int west = ai > 0 ? hgt[idx - 1] : 0;
			int east = ai < w - 1 ? hgt[idx + 1] : 0;
			int north = bj > 0 ? hgt[idx - w] : 0;
			int south = bj < w - 1 ? hgt[idx + w] : 0;
			int ni = (int) (gi - shiftI), nj = (int) (gj - shiftJ);

			for (int k = 0; k < layers; k++) {
				double y0 = c.cloudHeight + k * vh, y1 = y0 + vh;
				float kLo = k / (float) maxLayers, kHi = (k + 1) / (float) maxLayers;

				if (west <= k) side(b, pal, haze, air, alpha, kLo, kHi, x0, z0, x0, z1, y0, y1, -sunHX);
				if (east <= k) side(b, pal, haze, air, alpha, kLo, kHi, x1, z0, x1, z1, y0, y1, sunHX);
				if (north <= k) side(b, pal, haze, air, alpha, kLo, kHi, x0, z0, x1, z0, y0, y1, -sunHZ);
				if (south <= k) side(b, pal, haze, air, alpha, kLo, kHi, x0, z1, x1, z1, y0, y1, sunHZ);
				if (k == 0) {
					// thick clouds are darker underneath
					float belly = 1f - 0.10f * (layers - 1) / maxLayers;
					b.quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, shade(pal[3], haze, air, alpha, belly));
				}
				if (k == layers - 1) {
					float speck = 0.975f + 0.025f * Mx.hashf(ni, k, nj);
					b.quad(x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, shade(pal[0], haze, air, alpha, speck));
				}
			}
		}
	}

	private static void side(Buf b, float[][] pal, float[] haze, float air, float alpha, float kLo, float kHi,
							 double xa, double za, double xb, double zb, double y0, double y1, double facingSun) {
		float lit = (float) (0.93 + 0.10 * Mx.clamp(facingSun, -1, 1));
		int cLo = shade(mix(pal[2], pal[1], kLo * 1.25f), haze, air, alpha, lit);
		int cHi = shade(mix(pal[2], pal[1], kHi * 1.25f), haze, air, alpha, lit);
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
		for (int k = 1; k < 4; k++) {
			for (int ch = 0; ch < 3; ch++) out[k][ch] = Mx.lerp(out[0][ch], out[k][ch], shade);
		}
		return out;
	}
}
