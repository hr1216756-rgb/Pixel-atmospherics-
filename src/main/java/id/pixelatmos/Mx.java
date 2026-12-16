package id.pixelatmos;

/** Small math / noise helpers shared by every effect. No Minecraft types in here. */
final class Mx {
	private Mx() { }

	static float clamp01(float v) { return v < 0f ? 0f : (v > 1f ? 1f : v); }

	static double clamp(double v, double lo, double hi) { return v < lo ? lo : (v > hi ? hi : v); }

	static int clamp(int v, int lo, int hi) { return v < lo ? lo : (v > hi ? hi : v); }

	static float lerp(float a, float b, float t) { return a + (b - a) * t; }

	static float smooth(float e0, float e1, float x) {
		float t = clamp01((x - e0) / (e1 - e0));
		return t * t * (3f - 2f * t);
	}

	// ---------------------------------------------------------------- colour (ARGB ints)

	static int argb(float r, float g, float b, float a) {
		return (Math.round(clamp01(a) * 255f) << 24) | (Math.round(clamp01(r) * 255f) << 16)
			| (Math.round(clamp01(g) * 255f) << 8) | Math.round(clamp01(b) * 255f);
	}

	static int rgb(int rgb, float a) {
		return (Math.round(clamp01(a) * 255f) << 24) | (rgb & 0xFFFFFF);
	}

	static int mulRgb(int rgb, float k) {
		int r = Math.min(255, Math.round(((rgb >> 16) & 255) * k));
		int g = Math.min(255, Math.round(((rgb >> 8) & 255) * k));
		int b = Math.min(255, Math.round((rgb & 255) * k));
		return (r << 16) | (g << 8) | b;
	}

	// ---------------------------------------------------------------- hashing / noise

	static int hash(int x, int y, int z) {
		int h = x * 374761393 + y * 668265263 + z * 2147483647;
		h = (h ^ (h >>> 13)) * 1274126177;
		return h ^ (h >>> 16);
	}

	/** Deterministic value in [0,1) from integer coordinates. */
	static float hashf(int x, int y, int z) {
		return (hash(x, y, z) & 0xFFFFFF) / (float) 0x1000000;
	}

	private static float fade(float t) { return t * t * (3f - 2f * t); }

	static float value(float x, float y) {
		int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
		float fx = fade(x - xi), fy = fade(y - yi);
		float a = hashf(xi, yi, 7), b = hashf(xi + 1, yi, 7);
		float c = hashf(xi, yi + 1, 7), d = hashf(xi + 1, yi + 1, 7);
		return lerp(lerp(a, b, fx), lerp(c, d, fx), fy);
	}

	static float fbm(float x, float y, int octaves) {
		float sum = 0f, amp = 0.5f, norm = 0f;
		for (int i = 0; i < octaves; i++) {
			sum += value(x, y) * amp;
			norm += amp;
			x = x * 2.03f + 17.3f;
			y = y * 2.03f - 9.1f;
			amp *= 0.5f;
		}
		return sum / norm;
	}
}
