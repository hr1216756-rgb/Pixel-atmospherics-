package id.pixelatmos;

/** Per-frame snapshot shared by all effects. Written by the engine, read by the effects. */
final class Frame {
	// camera (render) position and view direction
	double camX, camY, camZ;
	double lookX, lookY = 0, lookZ = 1;
	// player (eye position used for gameplay-side logic)
	double playerX, playerY, playerZ;
	double feetY;

	/** Animation clock in seconds. */
	double time;
	/** Progress between the last and the next client tick, 0..1. */
	float alpha;

	boolean hasSky;
	/** Unit vector pointing at the sun. */
	double sunX, sunY = 1, sunZ;
	boolean sunUp;
	/** 0 night .. 1 full day. */
	float daylight = 1f;
	/** 0..1, strongest while the sun is close to the horizon. */
	float twilight;
	/** 0..1, twilight on the morning side only (for mist). */
	float dawnMist;

	float rain;
	boolean underwater;
	/** 0 indoors .. 1 open sky (smoothed). */
	float outdoor = 1f;
	/** Render distance in blocks. */
	double viewDist = 192;
	int seaLevel = 63;
}
