package id.pixelatmos;

/**
 * Where effects write their geometry. World coordinates in, the backend subtracts the camera.
 * Every quad is emitted twice (both windings) so it is visible from either side regardless of culling.
 */
abstract class Buf {
	abstract void vertex(double x, double y, double z, int argb);

	final void quad(double x0, double y0, double z0, int c0,
					double x1, double y1, double z1, int c1,
					double x2, double y2, double z2, int c2,
					double x3, double y3, double z3, int c3) {
		vertex(x0, y0, z0, c0); vertex(x1, y1, z1, c1); vertex(x2, y2, z2, c2); vertex(x3, y3, z3, c3);
		vertex(x3, y3, z3, c3); vertex(x2, y2, z2, c2); vertex(x1, y1, z1, c1); vertex(x0, y0, z0, c0);
	}

	final void quad(double x0, double y0, double z0,
					double x1, double y1, double z1,
					double x2, double y2, double z2,
					double x3, double y3, double z3, int c) {
		quad(x0, y0, z0, c, x1, y1, z1, c, x2, y2, z2, c, x3, y3, z3, c);
	}

	/** Axis-aligned flat square lying on the XZ plane at height y. */
	final void flat(double x0, double z0, double x1, double z1, double y, int c) {
		quad(x0, y, z0, x1, y, z0, x1, y, z1, x0, y, z1, c);
	}
}
