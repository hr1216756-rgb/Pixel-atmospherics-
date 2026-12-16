package id.pixelatmos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

/** Thin streaks that glide through the air with the wind, drawn as pixel-snapped ribbons with a fading tail. */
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
				if (rnd.nextFloat() < 0.3f) lines.add(spawn(c, f));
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
		l.life = 40 + rnd.nextInt(60);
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
		double hw = 0.5 * c.windLineWidth / ppb;
		int rgb = COLORS[c.windLineColor];
		float a = f.alpha;
		double[] prev = new double[3];
		double[] cur = new double[3];

		for (Line l : lines) {
			int n = l.pts.size();
			if (n < 2) continue;
			float life = Mx.clamp01(l.age / 8f);
			int i = 0;
			boolean have = false;
			for (double[] p : l.pts) {
				i++;
				cur[0] = p[0]; cur[1] = p[1]; cur[2] = p[2];
				if (i == n && !l.ending) {
					cur[0] = l.ox + (l.x - l.ox) * a;
					cur[1] = l.oy + (l.y - l.oy) * a;
					cur[2] = l.oz + (l.z - l.oz) * a;
				}
				if (c.pixelSnap) {
					cur[0] = Math.round(cur[0] * ppb) / ppb;
					cur[1] = Math.round(cur[1] * ppb) / ppb;
					cur[2] = Math.round(cur[2] * ppb) / ppb;
				}
				if (have) {
					float t = i / (float) n;
					float tailFade = (float) Math.pow(t, 1.4);
					float alpha = c.windLineOpacity * life * f.outdoor * tailFade;
					if (alpha > 0.01f) ribbon(b, prev, cur, hw, Mx.rgb(rgb, alpha), Mx.rgb(rgb, alpha * 0.85f));
				}
				prev[0] = cur[0]; prev[1] = cur[1]; prev[2] = cur[2];
				have = true;
			}
		}
	}

	/** Two crossed thin quads, so the streak is visible from any angle. */
	private static void ribbon(Buf b, double[] p, double[] q, double hw, int cp, int cq) {
		double dx = q[0] - p[0], dy = q[1] - p[1], dz = q[2] - p[2];
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (len < 1e-6) return;
		dx /= len; dy /= len; dz /= len;
		// n1 = d x up (falls back to x axis when the segment is vertical)
		double n1x = dz, n1y = 0, n1z = -dx;
		double n1l = Math.sqrt(n1x * n1x + n1z * n1z);
		if (n1l < 1e-4) { n1x = 1; n1z = 0; n1l = 1; }
		n1x /= n1l; n1z /= n1l;
		// n2 = d x n1
		double n2x = dy * n1z - dz * n1y;
		double n2y = dz * n1x - dx * n1z;
		double n2z = dx * n1y - dy * n1x;
		double n2l = Math.sqrt(n2x * n2x + n2y * n2y + n2z * n2z);
		n2x /= n2l; n2y /= n2l; n2z /= n2l;

		b.quad(p[0] - n1x * hw, p[1] - n1y * hw, p[2] - n1z * hw, cp,
			q[0] - n1x * hw, q[1] - n1y * hw, q[2] - n1z * hw, cq,
			q[0] + n1x * hw, q[1] + n1y * hw, q[2] + n1z * hw, cq,
			p[0] + n1x * hw, p[1] + n1y * hw, p[2] + n1z * hw, cp);
		b.quad(p[0] - n2x * hw, p[1] - n2y * hw, p[2] - n2z * hw, cp,
			q[0] - n2x * hw, q[1] - n2y * hw, q[2] - n2z * hw, cq,
			q[0] + n2x * hw, q[1] + n2y * hw, q[2] + n2z * hw, cq,
			p[0] + n2x * hw, p[1] + n2y * hw, p[2] + n2z * hw, cp);
	}
}
