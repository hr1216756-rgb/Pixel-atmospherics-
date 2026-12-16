package id.pixelatmos;

/**
 * One global wind field. Gust fronts travel along the wind direction, so leaves, lines and
 * everything else that asks for the wind at a position see the same moving pattern.
 */
final class Wind {
	private Wind() { }

	static double dirX = 1, dirZ = 0;
	static double strength = 1;

	static void update(Config c, double t, float rain) {
		double angle = Math.toRadians(c.windAngle);
		if (c.windAuto) angle += 0.7 * Math.sin(t * 0.011) + 0.4 * Math.sin(t * 0.027 + 1.9);
		dirX = Math.cos(angle);
		dirZ = Math.sin(angle);
		strength = c.windStrength * (0.8 + 0.5 * rain);
	}

	/** Writes the wind at a position into out[0..2] (x, y, z), roughly 0..2 units of speed. */
	static void at(Config c, double x, double y, double z, double t, double[] out) {
		double along = x * dirX + z * dirZ;
		double across = -x * dirZ + z * dirX;
		double gust = 0.5 + 0.5 * Math.sin(along * 0.05 - t * 0.9 + 1.4 * Math.sin(along * 0.013 + t * 0.17));
		double mag = strength * (0.45 + c.windGust * 0.9 * gust * gust);
		double turb = c.windTurbulence;
		double swirl = Math.sin(across * 0.21 + t * 1.7 + y * 0.13) * 0.25 * turb * mag;
		out[0] = dirX * mag - dirZ * swirl;
		out[2] = dirZ * mag + dirX * swirl;
		out[1] = Math.sin(along * 0.17 - t * 1.3 + y * 0.2) * 0.18 * turb * mag;
	}
}
