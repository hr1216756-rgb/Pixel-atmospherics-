package id.pixelatmos;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/** The one place the effects touch the real level. */
final class McWorld implements World {
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

	@Override
	public int block(int x, int y, int z) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) return AIR;
		pos.set(x, y, z);
		BlockState state = level.getBlockState(pos);
		if (state.isAir()) return AIR;
		if (state.is(BlockTags.LEAVES)) return LEAVES | (leafType(state) << 8);
		if (state.getFluidState().is(FluidTags.WATER)) return WATER;
		if (state.isCollisionShapeFullBlock(level, pos)) return SOLID;
		return PLANT;
	}

	private static int leafType(BlockState state) {
		String name = String.valueOf(state.getBlock()).toLowerCase(Locale.ROOT);
		if (name.contains("pale_oak")) return Leaves.TYPE_PALE_OAK;
		if (name.contains("dark_oak")) return Leaves.TYPE_DARK_OAK;
		if (name.contains("birch")) return Leaves.TYPE_BIRCH;
		if (name.contains("spruce")) return Leaves.TYPE_SPRUCE;
		if (name.contains("jungle")) return Leaves.TYPE_JUNGLE;
		if (name.contains("acacia")) return Leaves.TYPE_ACACIA;
		if (name.contains("mangrove")) return Leaves.TYPE_MANGROVE;
		if (name.contains("cherry")) return Leaves.TYPE_CHERRY;
		if (name.contains("azalea")) return Leaves.TYPE_AZALEA;
		return Leaves.TYPE_OAK;
	}

	@Override
	public int seaLevel() {
		ClientLevel level = Minecraft.getInstance().level;
		return level == null ? 63 : level.getSeaLevel();
	}

	@Override
	public void entities(double cx, double cz, double radius, double frameAlpha, EntitySink sink) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) return;
		double r2 = radius * radius;
		for (Entity e : level.entitiesForRendering()) {
			if (!(e instanceof LivingEntity) || e.isInvisible()) continue;
			// Entities move once per tick; step back by the part of the tick that has not happened yet.
			Vec3 motion = e.getDeltaMovement();
			double x = e.getX() - motion.x * (1.0 - frameAlpha);
			double y = e.getY() - motion.y * (1.0 - frameAlpha);
			double z = e.getZ() - motion.z * (1.0 - frameAlpha);
			double dx = x - cx, dz = z - cz;
			if (dx * dx + dz * dz > r2) continue;
			sink.accept(x, y, z, e.getBbWidth(), e.getBbHeight(), e instanceof Player);
		}
	}
}
