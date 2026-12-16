package id.pixelatmos;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

/** Leaves that shake loose from real leaf blocks near the player, tumble in the wind and settle on the ground. */
final class Leaves {
	static final int TYPE_OAK = 0, TYPE_BIRCH = 1, TYPE_SPRUCE = 2, TYPE_JUNGLE = 3, TYPE_ACACIA = 4,
		TYPE_DARK_OAK = 5, TYPE_MANGROVE = 6, TYPE_CHERRY = 7, TYPE_AZALEA = 8, TYPE_PALE_OAK = 9;

	private static final int[][] AUTO = {
		{0x5E9E3A, 0x6DB344, 0x4F8A30, 0x7BC24E},
		{0x9BC254, 0xB5CE58, 0x88B04A},
		{0x3F6B4A, 0x35604A, 0x4A7C55},
		{0x3FBF2A, 0x56D238, 0x2FA024},
		{0x8DA83A, 0x9BB53F, 0x7A9630},
		{0x2F6B2A, 0x3A7A30, 0x285C26},
		{0x4D8F34, 0x5BA040},
		{0xF6B6D2, 0xFFC8DE, 0xEFA2C2, 0xFFD7E6},
		{0x6FA83D, 0xE98FC8},
		{0x8FA08A, 0x9DAF97, 0x7F917B},
	};
	private static final int[] AUTUMN = {0xD9822B, 0xC8501F, 0xE8B535, 0xA83A1C, 0xD9A22B};

	private static final class Leaf {
		double x, y, z, px, py, pz, vx, vy, vz;
		float spin, spinV, phase;
		int age, life, color, color2, groundT, groundLife;
		boolean grounded, onWater;
	}

	private final ArrayList<Leaf> list = new ArrayList<>();
	private final Random rnd = new Random();
	private final double[] wind = new double[3];

	void clear() { list.clear(); }

	void tick(Config c, World w, Frame f) {
		if (!c.leaves) { list.clear(); return; }

		for (Iterator<Leaf> it = list.iterator(); it.hasNext(); ) {
			Leaf l = it.next();
			if (!step(c, w, f, l)) it.remove();
		}
		spawn(c, w, f);
	}

	private boolean step(Config c, World w, Frame f, Leaf l) {
		l.px = l.x; l.py = l.y; l.pz = l.z;
		l.age++;
		double dx = l.x - f.playerX, dz = l.z - f.playerZ;
		if (dx * dx + dz * dz > 70 * 70 || l.y < -70) return false;

		if (l.grounded) {
			l.groundT++;
			return l.groundT < l.groundLife;
		}
		if (l.age > l.life) return false;

		Wind.at(c, l.x, l.y, l.z, f.time, wind);
		double tx = wind[0] * 0.10 + Math.sin(l.age * 0.21 + l.phase) * 0.010;
		double tz = wind[2] * 0.10 + Math.cos(l.age * 0.17 + l.phase * 1.3) * 0.010;
		double ty = -0.026 + wind[1] * 0.05 + Math.sin(l.age * 0.31 + l.phase) * 0.012;
		if (l.onWater) { tx *= 0.25; tz *= 0.25; ty = 0; }
		l.vx += (tx - l.vx) * 0.09;
		l.vy += (ty - l.vy) * 0.10;
		l.vz += (tz - l.vz) * 0.09;

		double nx = l.x + l.vx, ny = l.y + l.vy, nz = l.z + l.vz;
		if (kind(w, nx, l.y, nz) == World.SOLID) {
			l.vx *= -0.3; l.vz *= -0.3;
			nx = l.x; nz = l.z;
		}
		int k = kind(w, nx, ny, nz);
		if (k == World.SOLID) {
			ny = Math.floor(ny) + 1.03;
			l.vx = l.vy = l.vz = 0;
			if (c.leafGround) {
				l.grounded = true;
				l.groundLife = 80 + rnd.nextInt(140);
			} else {
				l.life = Math.min(l.life, l.age + 12);
			}
		} else if (k == World.WATER) {
			l.onWater = true;
			ny = Math.floor(ny) + 0.91;
			l.vy = 0;
		} else {
			l.onWater = false;
		}
		l.x = nx; l.y = ny; l.z = nz;
		return true;
	}

	private static int kind(World w, double x, double y, double z) {
		return w.block((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)) & 15;
	}

	private void spawn(Config c, World w, Frame f) {
		if (list.size() >= c.leafMax || f.outdoor < 0.4f || f.underwater) return;
		float want = 14f * c.leafRate;
		int attempts = (int) want + (rnd.nextFloat() < want - (int) want ? 1 : 0);
		int spawned = 0;
		for (int i = 0; i < attempts && spawned < 4 && list.size() < c.leafMax; i++) {
			double a = rnd.nextDouble() * Math.PI * 2;
			double r = Math.sqrt(rnd.nextDouble()) * c.leafRange;
			int bx = (int) Math.floor(f.playerX + Math.cos(a) * r);
			int bz = (int) Math.floor(f.playerZ + Math.sin(a) * r);
			int by = (int) Math.floor(f.playerY) + rnd.nextInt(24) - 8;
			int code = w.block(bx, by, bz);
			if ((code & 15) != World.LEAVES) continue;
			int below = w.block(bx, by - 1, bz) & 15;
			if (below == World.SOLID || below == World.LEAVES) continue;
			if (rnd.nextFloat() > 0.5f) continue;
			list.add(make(c, bx + rnd.nextDouble(), by - 0.02, bz + rnd.nextDouble(), code >> 8));
			spawned++;
		}
	}

	private Leaf make(Config c, double x, double y, double z, int type) {
		Leaf l = new Leaf();
		l.x = l.px = x; l.y = l.py = y; l.z = l.pz = z;
		l.phase = rnd.nextFloat() * 6.28f;
		l.spin = rnd.nextFloat() * 6.28f;
		l.spinV = (rnd.nextFloat() - 0.5f) * 0.2f;
		l.life = 260 + rnd.nextInt(440);
		int rgb = pick(type, c.leafPalette);
		l.color = rgb;
		l.color2 = Mx.mulRgb(rgb, 0.74f);
		return l;
	}

	private int pick(int type, int palette) {
		switch (palette) {
			case 1: { int[] p = AUTO[TYPE_OAK]; return p[rnd.nextInt(p.length)]; }
			case 2: return AUTUMN[rnd.nextInt(AUTUMN.length)];
			case 3: { int[] p = AUTO[TYPE_CHERRY]; return p[rnd.nextInt(p.length)]; }
			case 4: return java.awt.Color.HSBtoRGB(rnd.nextFloat(), 0.55f, 0.95f) & 0xFFFFFF;
			default: {
				int[] p = AUTO[Mx.clamp(type, 0, AUTO.length - 1)];
				return p[rnd.nextInt(p.length)];
			}
		}
	}

	void draw(Config c, Buf b, Frame f) {
		if (!c.leaves || list.isEmpty()) return;
		double half = 0.1 * c.leafSize;
		double ppb = c.pixelsPerBlock;
		float a = f.alpha;
		for (Leaf l : list) {
			double x = l.px + (l.x - l.px) * a;
			double y = l.py + (l.y - l.py) * a;
			double z = l.pz + (l.z - l.pz) * a;
			float fade = Math.min(1f, l.age / 10f);
			if (l.grounded) fade *= Mx.clamp01((l.groundLife - l.groundT) / 30f);
			else fade *= Mx.clamp01((l.life - l.age) / 30f);
			float alpha = fade * c.leafOpacity;
			if (alpha < 0.02f) continue;

			double spin = l.spin + (l.age + a) * l.spinV * c.leafSpin;
			double tilt = l.grounded ? 0 : 0.9 * Math.sin((l.age + a) * 0.2 + l.phase);
			if (c.pixelSnap) {
				spin = Math.round(spin / (Math.PI / 4)) * (Math.PI / 4);
				tilt = Math.round(tilt / (Math.PI / 6)) * (Math.PI / 6);
				x = Math.round(x * ppb) / ppb;
				y = Math.round(y * ppb) / ppb;
				z = Math.round(z * ppb) / ppb;
			}
			double ux = Math.cos(spin) * half, uz = Math.sin(spin) * half;
			double ct = Math.cos(tilt), st = Math.sin(tilt);
			double vx = -Math.sin(spin) * ct * half * 1.4;
			double vy = st * half * 1.4;
			double vz = Math.cos(spin) * ct * half * 1.4;

			int dark = Mx.rgb(l.color2, alpha);
			int light = Mx.rgb(l.color, alpha);
			b.quad(x - ux - vx, y - vy, z - uz - vz, dark,
				x + ux - vx, y - vy, z + uz - vz, dark,
				x + ux + vx, y + vy, z + uz + vz, light,
				x - ux + vx, y + vy, z - uz + vz, light);
		}
	}
}
