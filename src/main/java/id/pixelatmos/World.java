package id.pixelatmos;

/** Everything the effects need to know about the level. The only implementation that touches Minecraft is McWorld. */
interface World {
	int AIR = 0, SOLID = 1, WATER = 2, LEAVES = 3, PLANT = 4;

	/** Low 4 bits: block kind (AIR..PLANT). Bits 8+: leaf type for LEAVES (see Leaves.TYPE_*). Unloaded chunks read as AIR. */
	int block(int x, int y, int z);

	int seaLevel();

	interface EntitySink {
		void accept(double x, double y, double z, double width, double height, boolean player);
	}

	/** Living entities within radius of (cx, cz), positions already smoothed for the current frame. */
	void entities(double cx, double cz, double radius, double frameAlpha, EntitySink sink);
}
