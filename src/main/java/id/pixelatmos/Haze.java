package id.pixelatmos;

/**
 * Layered distance haze: nested translucent rings around the camera, thickest near the ground and
 * thinning upwards. Each ring adds a little fog to everything behind it, which stacks into a stepped,
 * pixel-art style depth fade. Dawn, dusk and rain thicken it.
 */
final class Haze {
	private static final int SEGMENTS = 40;

	private Haze() { }

	static void draw(Config c, Buf b, Frame f) {
		if (!c.haze || !f.hasSky || f.underwater || f.outdoor < 0.02f) return;
		float density = c.hazeDensity * f.outdoor
			* (1f + (c.hazeDawnBoost ? 0.9f * f.dawnMist : 0f) + (c.hazeRainBoost ? 0.8f * f.rain : 0f));
		float total = Mx.clamp01(0.5f * density);
		total = Math.min(total, 0.92f);
		if (total < 0.01f) return;

		float[] col = color(c, f);
		int layers = c.hazeLayers;
		float perLayer = 1f - (float) Math.pow(1f - total, 1.0 / layers);
		double rStart = c.hazeStart;
		double rMax = Math.max(rStart + 32, f.viewDist * 0.95);

		double base = f.feetY - 8;
		double scale = 24 + 120 * c.hazeHeight;
		double[] ys = {base - 48, base - 6, base + scale * 0.2, base + scale * 0.5, base + scale, base + scale * 1.7, base + scale * 2.6};
		float[] mult = new float[ys.length];
		for (int k = 0; k < ys.length; k++) {
			mult[k] = ys[k] <= base ? 1f : (float) Math.exp(-(ys[k] - base) / scale);
		}
		mult[ys.length - 1] = 0f;

		// outer ring first: later (nearer) rings are drawn over it
		for (int layer = layers - 1; layer >= 0; layer--) {
			double u = layers == 1 ? 1.0 : layer / (double) (layers - 1);
			double r = rStart + (rMax - rStart) * Math.pow(u, 1.35);
			for (int s = 0; s < SEGMENTS; s++) {
				double a0 = s * Math.PI * 2 / SEGMENTS, a1 = (s + 1) * Math.PI * 2 / SEGMENTS;
				double x0 = f.camX + Math.cos(a0) * r, z0 = f.camZ + Math.sin(a0) * r;
				double x1 = f.camX + Math.cos(a1) * r, z1 = f.camZ + Math.sin(a1) * r;
				for (int k = 0; k < ys.length - 1; k++) {
					int lo = Mx.argb(col[0], col[1], col[2], perLayer * mult[k]);
					int hi = Mx.argb(col[0], col[1], col[2], perLayer * mult[k + 1]);
					b.quad(x0, ys[k], z0, lo, x1, ys[k], z1, lo, x1, ys[k + 1], z1, hi, x0, ys[k + 1], z0, hi);
				}
			}
		}
	}

	/** Haze colour as r, g, b in 0..1. Also used by the clouds for aerial perspective. */
	static float[] color(Config c, Frame f) {
		float dl = f.daylight;
		float r, g, b;
		if (c.hazeTint == 0) {
			r = Mx.lerp(0.07f, 0.74f, dl); g = Mx.lerp(0.09f, 0.85f, dl); b = Mx.lerp(0.17f, 0.97f, dl);
			float tw = f.twilight * 0.8f;
			r = Mx.lerp(r, 1.0f, tw); g = Mx.lerp(g, 0.74f, tw); b = Mx.lerp(b, 0.56f, tw);
			float rain = f.rain * 0.7f * dl;
			r = Mx.lerp(r, 0.62f, rain); g = Mx.lerp(g, 0.66f, rain); b = Mx.lerp(b, 0.72f, rain);
		} else {
			float dim = 0.25f + 0.75f * dl;
			switch (c.hazeTint) {
				case 1: r = 0.95f; g = 0.96f; b = 1.0f; break;
				case 2: r = 1.0f; g = 0.85f; b = 0.68f; break;
				default: r = 0.70f; g = 0.82f; b = 1.0f; break;
			}
			r *= dim; g *= dim; b *= dim;
		}
		return new float[] {r, g, b};
	}
}
