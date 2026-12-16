package id.pixelatmos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

/** Streaks of square pixels that glide through the air with the wind: a dashed trail that fades towards its tail. */
final class WindLines {
	private static final int[] COLORS = {0xFFFFFF, 0xD9EDFF, 0xFFF2CC};

	private static final class Line {
		final ArrayDeque<double[]> pts = new ArrayDeque<>();
		double x, y, z, ox, oy, oz;
		int age, life, maxLen;
		double phase, amp, speed;
		boolean ending;
	}

	private final ArrayList<Line> lines = new ArrayList<>();
	private final Random rnd = new Random();
	private final double[] wind = new double[3];

	void clear() { lines.clear(); }

	void tick(Config c, World w, Frame f) {
		if (!c.windLines) { lines.clear(); return; }

		for (Iterator<Line> it = lines.iterator(); it.hasNext(); ) {
			Line l = it.next();
			if (!advance(c, w, f, l)) it.remove();
		}

		if (f.outdoor > 0.5f && !f.underwater) {
			for (int i = 0; i < 2 && lines.size() < c.windLineCount; i++) {
				if (rnd.nextFloat() < 0.12f) lines.add(spawn(c, f));
			}
		}
	}

	private boolean advance(Config c, World w, Frame f, Line l) {
		l.ox = l.x; l.oy = l.y; l.oz = l.z;
		if (l.ending) {
			l.pts.pollFirst();
			return l.pts.size() > 1;
		}
		Wind.at(c, l.x, l.y, l.z, f.time, wind);
		double mag = Math.sqrt(wind[0] * wind[0] + wind[2] * wind[2]);
		double dx = wind[0], dz = wind[2];
		double n = Math.max(1e-6, mag);
		dx /= n; dz /= n;
		double speed = l.speed * c.windLineSpeed * (0.6 + mag * 0.5);
		double side = Math.sin(l.age * 0.14 + l.phase) * 0.07 * l.amp;
		double rise = Math.cos(l.age * 0.11 + l.phase * 0.7) * 0.035 * l.amp + wind[1] * 0.2;
		l.x += dx * speed - dz * side;
		l.z += dz * speed + dx * side;
		l.y += rise;
		l.pts.addLast(new double[] {l.x, l.y, l.z});
		while (l.pts.size() > l.maxLen) l.pts.pollFirst();
		l.age++;
		boolean blocked = (w.block((int) Math.floor(l.x), (int) Math.floor(l.y), (int) Math.floor(l.z)) & 15) == World.SOLID;
		if (l.age >= l.life || blocked) l.ending = true;
		return true;
	}

	private Line spawn(Config c, Frame f) {
		Line l = new Line();
		double upwind = 8 + rnd.nextDouble() * 10;
		double lateral = (rnd.nextDouble() * 2 - 1) * 22;
		l.x = f.playerX - Wind.dirX * upwind - Wind.dirZ * lateral;
		l.z = f.playerZ - Wind.dirZ * upwind + Wind.dirX * lateral;
		l.y = f.playerY + rnd.nextDouble() * 7 - 1.5;
		l.ox = l.x; l.oy = l.y; l.oz = l.z;
		l.life = 36 + rnd.nextInt(44);
		l.maxLen = c.windLineLength;
		l.phase = rnd.nextDouble() * 6.28;
		l.amp = 0.5 + rnd.nextDouble();
		l.speed = 0.22 + rnd.nextDouble() * 0.18;
		l.pts.addLast(new double[] {l.x, l.y, l.z});
		return l;
	}

	void draw(Config c, Buf b, Frame f) {
		if (!c.windLines || lines.isEmpty()) return;
		double ppb = c.pixelsPerBlock;
		double half = 0.5 * c.windLineWidth / ppb;
		int rgb = COLORS[c.windLineColor];
		float a = f.alpha;

		// camera-facing basis, so every pixel is a square on screen like a vanilla particle
		double rx = -f.lookZ, rz = f.lookX;
		double rl = Math.sqrt(rx * rx + rz * rz);
		if (rl < 1e-4) { rx = 1; rz = 0; rl = 1; }
		rx /= rl; rz /= rl;
		double ux = -rz * f.lookY, uy = rz * f.lookX - rx * f.lookZ, uz = rx * f.lookY;
		double ul = Math.sqrt(ux * ux + uy * uy + uz * uz);
		ux /= ul; uy /= ul; uz /= ul;

		for (Line l : lines) {
			int n = l.pts.size();
			if (n < 2) continue;
			float life = Mx.clamp01(l.age / 8f);
			int i = 0;
			for (double[] p : l.pts) {
				i++;
				// every third point is skipped, which leaves the dashed pixel trail
				if (i % 3 == 0) continue;
				double x = p[0], y = p[1], z = p[2];
				if (i == n && !l.ending) {
					x = l.ox + (l.x - l.ox) * a;
					y = l.oy + (l.y - l.oy) * a;
					z = l.oz + (l.z - l.oz) * a;
				}
				if (c.pixelSnap) {
					x = Math.round(x * ppb) / ppb;
					y = Math.round(y * ppb) / ppb;
					z = Math.round(z * ppb) / ppb;
				}
				float t = i / (float) n;
				float alpha = c.windLineOpacity * life * f.outdoor * (float) Math.pow(t, 1.3);
				if (alpha < 0.03f) continue;
				int col = Mx.rgb(rgb, alpha);
				b.quad(x - rx * half - ux * half, y - uy * half, z - rz * half - uz * half,
					x + rx * half - ux * half, y - uy * half, z + rz * half - uz * half,
					x + rx * half + ux * half, y + uy * half, z + rz * half + uz * half,
					x - rx * half + ux * half, y + uy * half, z - rz * half + uz * half, col);
			}
		}
	}
}
