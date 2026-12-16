package id.pixelatmos;

/** Sun position and day/night factors derived from the world clock. */
final class Sky {
	private Sky() { }

	/**
	 * @param dayTicks ticks on the dimension clock, or -1 when the dimension has no day cycle
	 */
	static void compute(Frame f, long dayTicks) {
		if (dayTicks < 0) {
			f.hasSky = false;
			f.sunUp = false;
			f.daylight = 0f;
			f.twilight = 0f;
			f.dawnMist = 0f;
			return;
		}
		f.hasSky = true;
		// Same curve vanilla uses for the sun angle: 0 = noon, 0.25 = sunset, 0.75 = sunrise.
		double t = (dayTicks % 24000L) / 24000.0 - 0.25;
		if (t < 0) t += 1.0;
		double smoothed = 1.0 - (Math.cos(t * Math.PI) + 1.0) / 2.0;
		double angle = (t + (smoothed - t) / 3.0) * 2.0 * Math.PI;
		f.sunX = -Math.sin(angle);
		f.sunY = Math.cos(angle);
		f.sunZ = 0.0;
		f.sunUp = f.sunY > -0.06;

		f.daylight = Mx.smooth(-0.12f, 0.22f, (float) f.sunY);
		float horizon = (float) (f.sunY / 0.2);
		f.twilight = (float) Math.exp(-horizon * horizon);
		f.dawnMist = f.sunX > 0 ? f.twilight : 0f;
	}
}
