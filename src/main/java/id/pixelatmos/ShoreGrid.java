package id.pixelatmos;

/**
 * A flat map of the sea-level water around the player: which cells are water, which are beach or cliff,
 * and how far each cell is from the other kind. Beach waves and underwater light shafts both read it.
 */
final class ShoreGrid {
	static final byte UNKNOWN = 0, WATER = 1, LOW_LAND = 2, HIGH_LAND = 3;
	private static final float FAR = 99f;

	int originX, originZ, size, radius, seaY;
	byte[] kind;
	float[] top;
	/** Distance from a water cell to the nearest land cell. */
	float[] distLand;
	/** Distance from a land cell to the nearest water cell. */
	float[] distWater;
	private short[] depth;

	int centerX = Integer.MIN_VALUE, centerZ = Integer.MIN_VALUE;
	long builtTick = Long.MIN_VALUE;

	boolean stale(int px, int pz, long tick) {
		return builtTick == Long.MIN_VALUE || tick - builtTick > 40
			|| Math.abs(px - centerX) > 6 || Math.abs(pz - centerZ) > 6;
	}

	void rebuild(World w, int px, int pz, int radius, int seaY, long tick) {
		this.radius = radius;
		this.seaY = seaY;
		this.size = radius * 2 + 1;
		this.originX = px - radius;
		this.originZ = pz - radius;
		this.centerX = px;
		this.centerZ = pz;
		this.builtTick = tick;
		int n = size * size;
		if (kind == null || kind.length != n) {
			kind = new byte[n];
			top = new float[n];
			distLand = new float[n];
			distWater = new float[n];
			depth = new short[n];
		}
		java.util.Arrays.fill(depth, (short) -1);

		for (int j = 0; j < size; j++) {
			for (int i = 0; i < size; i++) {
				int x = originX + i, z = originZ + j;
				byte k = UNKNOWN;
				float t = 0f;
				for (int y = seaY + 1; y >= seaY - 3; y--) {
					int kk = w.block(x, y, z) & 15;
					if (kk == World.WATER) { k = WATER; t = y + 0.889f; break; }
					if (kk == World.SOLID || kk == World.LEAVES) {
						k = (y + 1 <= seaY + 1) ? LOW_LAND : HIGH_LAND;
						t = y + 1;
						break;
					}
				}
				kind[j * size + i] = k;
				top[j * size + i] = t;
			}
		}
		chamfer(distLand, true);
		chamfer(distWater, false);
	}

	/** Chamfer distance transform. landSource picks which cell kinds count as the source. */
	private void chamfer(float[] out, boolean landSource) {
		for (int idx = 0; idx < out.length; idx++) {
			byte k = kind[idx];
			boolean src = landSource ? (k == LOW_LAND || k == HIGH_LAND) : (k == WATER);
			out[idx] = src ? 0f : FAR;
		}
		final float d1 = 1f, d2 = 1.4142f;
		for (int j = 0; j < size; j++) {
			for (int i = 0; i < size; i++) {
				int idx = j * size + i;
				float v = out[idx];
				if (i > 0) v = Math.min(v, out[idx - 1] + d1);
				if (j > 0) {
					v = Math.min(v, out[idx - size] + d1);
					if (i > 0) v = Math.min(v, out[idx - size - 1] + d2);
					if (i < size - 1) v = Math.min(v, out[idx - size + 1] + d2);
				}
				out[idx] = v;
			}
		}
		for (int j = size - 1; j >= 0; j--) {
			for (int i = size - 1; i >= 0; i--) {
				int idx = j * size + i;
				float v = out[idx];
				if (i < size - 1) v = Math.min(v, out[idx + 1] + d1);
				if (j < size - 1) {
					v = Math.min(v, out[idx + size] + d1);
					if (i < size - 1) v = Math.min(v, out[idx + size + 1] + d2);
					if (i > 0) v = Math.min(v, out[idx + size - 1] + d2);
				}
				out[idx] = v;
			}
		}
	}

	boolean inside(int i, int j) { return i >= 0 && j >= 0 && i < size && j < size; }

	/** Water column depth below the surface of a water cell, cached per rebuild. */
	int depthAt(World w, int i, int j) {
		int idx = j * size + i;
		if (depth[idx] >= 0) return depth[idx];
		int x = originX + i, z = originZ + j;
		int y = (int) Math.floor(top[idx]);
		int d = 0;
		while (d < 40 && (w.block(x, y - d, z) & 15) == World.WATER) d++;
		depth[idx] = (short) d;
		return d;
	}
}
