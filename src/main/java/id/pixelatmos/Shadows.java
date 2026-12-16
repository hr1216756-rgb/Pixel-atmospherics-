package id.pixelatmos;

/**
 * Sun-cast shadows for entities. Each shadow is rasterised onto a world-aligned 1/8-block pixel grid,
 * stretched away from the sun, so it reads as pixel art on the ground.
 */
final class Shadows {
	private static final double PIXEL = 1.0 / 8.0;

	private Shadows() { }

	static void draw(Config c, Buf b, Frame f, World world) {
		if (!c.shadows || !f.hasSky || f.sunY < 0.1 || f.underwater) return;
		float opacity = c.shadowOpacity * Mx.smooth(0.08f, 0.35f, (float) f.sunY) * (1f - 0.7f * f.rain);
		if (opacity < 0.01f) return;

		double horiz = Math.hypot(f.sunX, f.sunZ);
		double dirX = horiz > 1e-3 ? -f.sunX / horiz : 0, dirZ = horiz > 1e-3 ? -f.sunZ / horiz : 1;
		double stretch = horiz / f.sunY;

		world.entities(f.camX, f.camZ, 28, f.alpha, (x, y, z, w, h, player) -> {
			if (player ? !c.shadowPlayers : !c.shadowMobs) return;
			int bx = (int) Math.floor(x), bz = (int) Math.floor(z), by = (int) Math.floor(y - 0.08);
			if ((world.block(bx, by, bz) & 15) != World.SOLID) return;

			double len = Math.min(h * stretch, h * 3.0) * c.shadowLength;
			double half = w * 0.5;
			double gy = y + 0.02;
			double perpX = -dirZ, perpZ = dirX;

			double endX = x + dirX * len, endZ = z + dirZ * len;
			double minX = Math.min(x, endX) - half - PIXEL, maxX = Math.max(x, endX) + half + PIXEL;
			double minZ = Math.min(z, endZ) - half - PIXEL, maxZ = Math.max(z, endZ) + half + PIXEL;
			double startX = Math.floor(minX / PIXEL) * PIXEL, startZ = Math.floor(minZ / PIXEL) * PIXEL;

			for (double pz = startZ; pz < maxZ; pz += PIXEL) {
				for (double px = startX; px < maxX; px += PIXEL) {
					double rx = px + PIXEL / 2 - x, rz = pz + PIXEL / 2 - z;
					double along = rx * dirX + rz * dirZ;
					double across = Math.abs(rx * perpX + rz * perpZ);
					if (along < -half * 0.6 || along > len) continue;
					double t = len > 1e-3 ? Mx.clamp(along / len, 0, 1) : 0;
					double width = half * (1.0 - 0.55 * t);
					if (across > width) continue;
					float edge = 1f;
					if (c.shadowSoft && across > width * 0.65) edge = 0.6f;
					float a = opacity * edge * (float) (1.0 - 0.55 * t);
					b.flat(px, pz, px + PIXEL, pz + PIXEL, gy, Mx.argb(0.05f, 0.07f, 0.12f, a));
				}
			}
		});
	}
}
