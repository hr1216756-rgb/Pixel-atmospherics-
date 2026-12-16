package id.pixelatmos;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;

/** Glue between the game and the effects: ticks the simulation, fills the Frame, submits the geometry. */
final class Engine {
	private static final McWorld WORLD = new McWorld();
	private static final Leaves LEAVES = new Leaves();
	private static final WindLines LINES = new WindLines();
	private static final ShoreGrid GRID = new ShoreGrid();
	private static final Frame FRAME = new Frame();
	private static final long START_NANOS = System.nanoTime();

	private static long lastGameTime = Long.MIN_VALUE;
	private static long tickCounter;
	private static long lastTickNanos = System.nanoTime();
	private static boolean ready;
	private static boolean clockBroken;
	private static boolean roofed;

	private Engine() { }

	static void reset() {
		LEAVES.clear();
		LINES.clear();
		GRID.builtTick = Long.MIN_VALUE;
		lastGameTime = Long.MIN_VALUE;
		ready = false;
	}

	private static double seconds() { return (System.nanoTime() - START_NANOS) / 1e9; }

	// ------------------------------------------------------------------ tick

	static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		Player player = mc.player;
		if (level == null || player == null) { ready = false; return; }

		Config c = Config.INSTANCE;
		manageVanillaClouds(mc, c);
		if (!c.enabled) {
			LEAVES.clear();
			LINES.clear();
			ready = false;
			return;
		}

		lastTickNanos = System.nanoTime();
		long gameTime = level.getGameTime();
		if (gameTime == lastGameTime) return; // the game is paused
		lastGameTime = gameTime;
		tickCounter++;

		Frame f = FRAME;
		Vec3 eye = player.getEyePosition();
		f.playerX = eye.x;
		f.playerY = eye.y;
		f.playerZ = eye.z;
		f.feetY = player.getY();
		f.time = seconds();
		f.seaLevel = level.getSeaLevel();
		f.rain = level.getRainLevel(1.0F);
		f.underwater = player.isUnderWater();
		f.viewDist = mc.options.renderDistance().get() * 16.0;

		boolean skyDimension = level.dimensionType().hasSkyLight();
		Sky.compute(f, skyDimension ? dayTicks(level, gameTime) : -1);

		if (tickCounter % 4 == 0) roofed = isRoofed(f);
		float target = (skyDimension && !roofed) ? 1f : 0f;
		f.outdoor += (target - f.outdoor) * 0.1f;

		Wind.update(c, f.time, f.rain);
		LEAVES.tick(c, WORLD, f);
		LINES.tick(c, WORLD, f);

		if (c.waves || c.waterShafts) {
			int px = (int) Math.floor(f.playerX), pz = (int) Math.floor(f.playerZ);
			if (GRID.stale(px, pz, tickCounter)) {
				GRID.rebuild(WORLD, px, pz, Math.max(c.waveRange, 20) + 2, f.seaLevel, tickCounter);
			}
		}
		ready = true;
	}

	private static boolean isRoofed(Frame f) {
		int x = (int) Math.floor(f.playerX), y = (int) Math.floor(f.playerY), z = (int) Math.floor(f.playerZ);
		for (int dy = 2; dy <= 24; dy++) {
			if ((WORLD.block(x, y + dy, z) & 15) == World.SOLID) return true;
		}
		return false;
	}

	// ------------------------------------------------------------------ world clock

	/**
	 * Ticks on the dimension's day clock. The client clock manager is reached by name so a rename in a
	 * later 26.x build degrades to plain game time instead of breaking the whole mod.
	 */
	private static long dayTicks(ClientLevel level, long gameTime) {
		var clock = level.dimensionType().defaultClock();
		if (clock.isEmpty()) return -1;
		if (!clockBroken) {
			try {
				Object manager = invoke(level, "clockManager");
				if (manager == null) manager = invoke(Minecraft.getInstance().getConnection(), "clockManager");
				Object instance = invoke(manager, "getInstance", clock.get());
				Object ticks = invoke(instance, "totalTicks");
				if (ticks instanceof Number n) return n.longValue();
			} catch (ReflectiveOperationException | RuntimeException e) {
				PixelAtmosClient.LOGGER.warn("World clock lookup failed", e);
			}
			clockBroken = true;
			PixelAtmosClient.LOGGER.warn("Falling back to game time for the sun position");
		}
		return gameTime;
	}

	private static Object invoke(Object target, String name, Object... args) throws ReflectiveOperationException {
		if (target == null) return null;
		for (Method m : target.getClass().getMethods()) {
			if (m.getName().equals(name) && m.getParameterCount() == args.length) {
				m.setAccessible(true);
				return m.invoke(target, args);
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ vanilla clouds

	private static void manageVanillaClouds(Minecraft mc, Config c) {
		OptionInstance<CloudStatus> option = mc.options.cloudStatus();
		boolean replace = c.enabled && c.clouds && c.hideVanillaClouds;
		if (replace) {
			if (option.get() != CloudStatus.OFF) {
				c.vanillaCloudBackup = option.get().name();
				ConfigIO.save();
				option.set(CloudStatus.OFF);
			}
		} else {
			restoreVanillaClouds(mc);
		}
	}

	static void restoreVanillaClouds(Minecraft mc) {
		Config c = Config.INSTANCE;
		if (c.vanillaCloudBackup.isEmpty()) return;
		CloudStatus previous;
		try {
			previous = CloudStatus.valueOf(c.vanillaCloudBackup);
		} catch (IllegalArgumentException e) {
			previous = CloudStatus.FANCY;
		}
		mc.options.cloudStatus().set(previous);
		c.vanillaCloudBackup = "";
		ConfigIO.save();
	}

	// ------------------------------------------------------------------ render

	static void submit(LevelRenderContext context) {
		Config c = Config.INSTANCE;
		if (!ready || !c.enabled) return;
		Minecraft mc = Minecraft.getInstance();
		Player player = mc.player;
		if (mc.level == null || player == null) return;

		Frame f = FRAME;
		Vec3 cam = context.levelState().cameraRenderState.pos;
		f.camX = cam.x;
		f.camY = cam.y;
		f.camZ = cam.z;
		Vec3 look = player.getLookAngle();
		f.lookX = look.x;
		f.lookY = look.y;
		f.lookZ = look.z;
		f.time = seconds();
		f.alpha = (float) Mx.clamp((System.nanoTime() - lastTickNanos) / 50_000_000.0, 0.0, 1.0);

		PoseStack poseStack = context.poseStack();
		context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.debugFilledBox(), (pose, buffer) -> {
			McBuf out = new McBuf(pose, buffer, f.camX, f.camY, f.camZ);
			// Far to near, so translucent layers stack correctly whether or not the pipeline writes depth.
			Clouds.draw(c, out, f);
			GodRays.draw(c, out, f);
			Haze.draw(c, out, f);
			Waves.draw(c, out, f, GRID);
			WaterShafts.draw(c, out, f, WORLD, GRID);
			Shadows.draw(c, out, f, WORLD);
			LEAVES.draw(c, out, f);
			LINES.draw(c, out, f);
		});
	}
}
