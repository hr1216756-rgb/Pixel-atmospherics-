package id.pixelatmos;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.MouseHandler;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Settings screen. Drawn by hand and driven by polling the mouse state plus the Fabric click event
 * (same approach as the Soft Chime menu), which keeps taps working on touch launchers.
 * The panel sits on the left so the effects stay visible while you tune them.
 */
final class ConfigScreen extends Screen {
	private static final int ROW_H = 20;
	private static final int BAR_W = 10;

	private static final int BG = 0xD0101420, TAB = 0xFF283048, TAB_ON = 0xFF3A5FA8, HOVER = 0x30FFFFFF,
		ON = 0xFF4CAF50, OFF = 0xFF555B68, TRACK = 0xFF2A3040, FILL = 0xFF4F86E0, WHITE = 0xFFFFFFFF, DIM = 0xFFB8C0D0;

	// ---------------------------------------------------------------- option model

	private abstract static class Opt {
		final String label;
		Opt(String label) { this.label = label; }
		abstract String text();
		/** Fraction 0..1 for sliders, or -1 when this option is not a slider. */
		double fraction() { return -1; }
		void setFraction(double t) { }
		void click(boolean forward) { }
		abstract void reset();
		boolean isOn() { return false; }
		boolean isToggle() { return false; }
	}

	private static Opt toggle(String label, Function<Config, Boolean> get, BiConsumer<Config, Boolean> set) {
		final boolean def = get.apply(new Config());
		return new Opt(label) {
			String text() { return get.apply(Config.INSTANCE) ? "ON" : "OFF"; }
			void click(boolean f) { set.accept(Config.INSTANCE, !get.apply(Config.INSTANCE)); }
			void reset() { set.accept(Config.INSTANCE, def); }
			boolean isOn() { return get.apply(Config.INSTANCE); }
			boolean isToggle() { return true; }
		};
	}

	private static Opt decimal(String label, double min, double max, double step,
							   Function<Config, Float> get, BiConsumer<Config, Float> set) {
		final float def = get.apply(new Config());
		return new Opt(label) {
			String text() { return String.format(java.util.Locale.ROOT, "%.2f", get.apply(Config.INSTANCE)); }
			double fraction() { return (get.apply(Config.INSTANCE) - min) / (max - min); }
			void setFraction(double t) {
				double v = min + Mx.clamp(t, 0, 1) * (max - min);
				set.accept(Config.INSTANCE, (float) (Math.round(v / step) * step));
			}
			void click(boolean f) { }
			void reset() { set.accept(Config.INSTANCE, def); }
		};
	}

	private static Opt whole(String label, int min, int max,
							 Function<Config, Integer> get, BiConsumer<Config, Integer> set) {
		final int def = get.apply(new Config());
		return new Opt(label) {
			String text() { return Integer.toString(get.apply(Config.INSTANCE)); }
			double fraction() { return (get.apply(Config.INSTANCE) - min) / (double) (max - min); }
			void setFraction(double t) { set.accept(Config.INSTANCE, (int) Math.round(min + Mx.clamp(t, 0, 1) * (max - min))); }
			void reset() { set.accept(Config.INSTANCE, def); }
		};
	}

	private static Opt pick(String label, String[] names, Function<Config, Integer> get, BiConsumer<Config, Integer> set) {
		final int def = get.apply(new Config());
		return new Opt(label) {
			String text() { return names[Mx.clamp(get.apply(Config.INSTANCE), 0, names.length - 1)]; }
			void click(boolean f) {
				int n = names.length;
				set.accept(Config.INSTANCE, (get.apply(Config.INSTANCE) + (f ? 1 : n - 1)) % n);
			}
			void reset() { set.accept(Config.INSTANCE, def); }
		};
	}

	private static Opt preset() {
		final String[] names = {"Low (phones)", "Medium", "High"};
		final int[] current = {1};
		return new Opt("Quality preset") {
			String text() { return names[current[0]]; }
			void click(boolean f) {
				current[0] = (current[0] + (f ? 1 : names.length - 1)) % names.length;
				applyPreset(current[0]);
			}
			void reset() { current[0] = 1; applyPreset(1); }
		};
	}

	private static void applyPreset(int level) {
		Config d = new Config();
		Config c = Config.INSTANCE;
		switch (level) {
			case 0 -> {
				c.leafMax = 80; c.leafRange = 14; c.windLineCount = 14; c.windLineLength = 8;
				c.godRayCount = 12; c.shaftCount = 14; c.waveRes = 2; c.waveRange = 16;
				c.hazeLayers = 3; c.cloudCell = 20; c.cloudRadius = 220; c.shadows = false;
			}
			case 1 -> {
				c.leafMax = d.leafMax; c.leafRange = d.leafRange; c.windLineCount = d.windLineCount; c.windLineLength = d.windLineLength;
				c.godRayCount = d.godRayCount; c.shaftCount = d.shaftCount; c.waveRes = d.waveRes; c.waveRange = d.waveRange;
				c.hazeLayers = d.hazeLayers; c.cloudCell = d.cloudCell; c.cloudRadius = d.cloudRadius; c.shadows = d.shadows;
			}
			default -> {
				c.leafMax = 420; c.leafRange = 28; c.windLineCount = 70; c.windLineLength = 18;
				c.godRayCount = 34; c.shaftCount = 64; c.waveRes = 4; c.waveRange = 32;
				c.hazeLayers = 8; c.cloudCell = 10; c.cloudRadius = 480; c.shadows = true;
			}
		}
	}

	private record Page(String name, List<Opt> opts) { }

	private static List<Page> buildPages() {
		List<Page> p = new ArrayList<>();
		p.add(new Page("General", List.of(
			toggle("Mod enabled", c -> c.enabled, (c, v) -> c.enabled = v),
			preset(),
			toggle("Pixel snapping", c -> c.pixelSnap, (c, v) -> c.pixelSnap = v),
			pick("Pixel size", new String[] {"Chunky 8", "Normal 16", "Fine 32"},
				c -> c.pixelsPerBlock <= 8 ? 0 : (c.pixelsPerBlock >= 32 ? 2 : 1),
				(c, v) -> c.pixelsPerBlock = v == 0 ? 8 : (v == 2 ? 32 : 16)),
			toggle("Button in Options/Pause", c -> c.optionsButton, (c, v) -> c.optionsButton = v))));
		p.add(new Page("Wind", List.of(
			toggle("Wind lines", c -> c.windLines, (c, v) -> c.windLines = v),
			toggle("Auto wind direction", c -> c.windAuto, (c, v) -> c.windAuto = v),
			whole("Wind angle (deg)", 0, 360, c -> Math.round(c.windAngle) % 361, (c, v) -> c.windAngle = v),
			decimal("Wind strength", 0, 3, 0.05, c -> c.windStrength, (c, v) -> c.windStrength = v),
			decimal("Gustiness", 0, 3, 0.05, c -> c.windGust, (c, v) -> c.windGust = v),
			decimal("Turbulence", 0, 3, 0.05, c -> c.windTurbulence, (c, v) -> c.windTurbulence = v),
			whole("Line count", 0, 150, c -> c.windLineCount, (c, v) -> c.windLineCount = v),
			whole("Line length", 3, 24, c -> c.windLineLength, (c, v) -> c.windLineLength = v),
			decimal("Line speed", 0.1, 4, 0.05, c -> c.windLineSpeed, (c, v) -> c.windLineSpeed = v),
			decimal("Line opacity", 0, 1, 0.05, c -> c.windLineOpacity, (c, v) -> c.windLineOpacity = v),
			whole("Line width (px)", 1, 4, c -> c.windLineWidth, (c, v) -> c.windLineWidth = v),
			pick("Line colour", new String[] {"White", "Sky blue", "Warm"}, c -> c.windLineColor, (c, v) -> c.windLineColor = v))));
		p.add(new Page("Leaves", List.of(
			toggle("Falling leaves", c -> c.leaves, (c, v) -> c.leaves = v),
			whole("Max leaves", 0, 800, c -> c.leafMax, (c, v) -> c.leafMax = v),
			decimal("Spawn rate", 0, 4, 0.05, c -> c.leafRate, (c, v) -> c.leafRate = v),
			decimal("Leaf size", 0.3, 3, 0.05, c -> c.leafSize, (c, v) -> c.leafSize = v),
			whole("Spawn range", 6, 40, c -> c.leafRange, (c, v) -> c.leafRange = v),
			pick("Colours", new String[] {"By leaf block", "Green", "Autumn", "Cherry pink", "Rainbow"}, c -> c.leafPalette, (c, v) -> c.leafPalette = v),
			toggle("Rest on ground", c -> c.leafGround, (c, v) -> c.leafGround = v),
			decimal("Spin", 0, 3, 0.05, c -> c.leafSpin, (c, v) -> c.leafSpin = v),
			decimal("Opacity", 0, 1, 0.05, c -> c.leafOpacity, (c, v) -> c.leafOpacity = v))));
		p.add(new Page("God rays", List.of(
			toggle("God rays", c -> c.godRays, (c, v) -> c.godRays = v),
			decimal("Intensity", 0, 3, 0.05, c -> c.godRayIntensity, (c, v) -> c.godRayIntensity = v),
			whole("Ray count", 4, 64, c -> c.godRayCount, (c, v) -> c.godRayCount = v),
			decimal("Ray length", 0.3, 2.5, 0.05, c -> c.godRayLength, (c, v) -> c.godRayLength = v),
			decimal("Warm sunset colour", 0, 1, 0.05, c -> c.godRayWarmth, (c, v) -> c.godRayWarmth = v),
			toggle("Sun glow", c -> c.sunGlow, (c, v) -> c.sunGlow = v),
			toggle("Shimmer", c -> c.godRayShimmer, (c, v) -> c.godRayShimmer = v))));
		p.add(new Page("Water", List.of(
			toggle("Underwater light shafts", c -> c.waterShafts, (c, v) -> c.waterShafts = v),
			whole("Shaft count", 0, 120, c -> c.shaftCount, (c, v) -> c.shaftCount = v),
			decimal("Intensity", 0, 3, 0.05, c -> c.shaftIntensity, (c, v) -> c.shaftIntensity = v),
			whole("Shaft length", 3, 40, c -> c.shaftLength, (c, v) -> c.shaftLength = v),
			decimal("Shaft width", 0.3, 4, 0.05, c -> c.shaftWidth, (c, v) -> c.shaftWidth = v),
			decimal("Sway", 0, 3, 0.05, c -> c.shaftSway, (c, v) -> c.shaftSway = v))));
		p.add(new Page("Waves", List.of(
			toggle("Beach waves", c -> c.waves, (c, v) -> c.waves = v),
			whole("Range (blocks)", 8, 48, c -> c.waveRange, (c, v) -> c.waveRange = v),
			whole("Reach from shore", 2, 16, c -> c.waveReach, (c, v) -> c.waveReach = v),
			decimal("Speed", 0.1, 4, 0.05, c -> c.waveSpeed, (c, v) -> c.waveSpeed = v),
			decimal("Wave spacing", 1, 8, 0.1, c -> c.waveSpacing, (c, v) -> c.waveSpacing = v),
			decimal("Foam opacity", 0, 1, 0.05, c -> c.waveOpacity, (c, v) -> c.waveOpacity = v),
			whole("Foam pixels per block", 2, 6, c -> c.waveRes, (c, v) -> c.waveRes = v),
			toggle("Foam on sand", c -> c.waveSwash, (c, v) -> c.waveSwash = v),
			toggle("Wet sand", c -> c.wetSand, (c, v) -> c.wetSand = v))));
		p.add(new Page("Haze", List.of(
			toggle("Haze / fog", c -> c.haze, (c, v) -> c.haze = v),
			decimal("Density", 0, 3, 0.05, c -> c.hazeDensity, (c, v) -> c.hazeDensity = v),
			whole("Start distance", 8, 300, c -> c.hazeStart, (c, v) -> c.hazeStart = v),
			decimal("Height (ground-hugging to tall)", 0, 1, 0.05, c -> c.hazeHeight, (c, v) -> c.hazeHeight = v),
			whole("Layers (smoothness)", 2, 12, c -> c.hazeLayers, (c, v) -> c.hazeLayers = v),
			pick("Tint", new String[] {"Auto (sky)", "White", "Warm", "Cool"}, c -> c.hazeTint, (c, v) -> c.hazeTint = v),
			toggle("Thicker at dawn/dusk", c -> c.hazeDawnBoost, (c, v) -> c.hazeDawnBoost = v),
			toggle("Thicker in rain", c -> c.hazeRainBoost, (c, v) -> c.hazeRainBoost = v))));
		p.add(new Page("Clouds", List.of(
			toggle("Pixel Ghibli clouds", c -> c.clouds, (c, v) -> c.clouds = v),
			toggle("Hide vanilla clouds", c -> c.hideVanillaClouds, (c, v) -> c.hideVanillaClouds = v),
			whole("Height", 70, 400, c -> c.cloudHeight, (c, v) -> c.cloudHeight = v),
			decimal("Coverage", 0, 1, 0.02, c -> c.cloudCoverage, (c, v) -> c.cloudCoverage = v),
			decimal("Cloud size", 0.4, 3, 0.05, c -> c.cloudScale, (c, v) -> c.cloudScale = v),
			decimal("Thickness", 0.4, 2, 0.05, c -> c.cloudThickness, (c, v) -> c.cloudThickness = v),
			whole("Pixel block size", 6, 32, c -> c.cloudCell, (c, v) -> c.cloudCell = v),
			whole("Draw radius", 100, 700, c -> c.cloudRadius, (c, v) -> c.cloudRadius = v),
			decimal("Drift speed", 0, 5, 0.05, c -> c.cloudSpeed, (c, v) -> c.cloudSpeed = v),
			decimal("Opacity", 0, 1, 0.05, c -> c.cloudOpacity, (c, v) -> c.cloudOpacity = v),
			decimal("Shading contrast", 0, 1.5, 0.05, c -> c.cloudShade, (c, v) -> c.cloudShade = v))));
		p.add(new Page("Shadows", List.of(
			toggle("Sun shadows", c -> c.shadows, (c, v) -> c.shadows = v),
			decimal("Opacity", 0, 1, 0.05, c -> c.shadowOpacity, (c, v) -> c.shadowOpacity = v),
			decimal("Length", 0, 3, 0.05, c -> c.shadowLength, (c, v) -> c.shadowLength = v),
			toggle("Players", c -> c.shadowPlayers, (c, v) -> c.shadowPlayers = v),
			toggle("Mobs and animals", c -> c.shadowMobs, (c, v) -> c.shadowMobs = v),
			toggle("Soft edges", c -> c.shadowSoft, (c, v) -> c.shadowSoft = v))));
		return p;
	}

	// ---------------------------------------------------------------- state

	private final Screen parent;
	private final List<Page> pages = buildPages();
	private int page;
	private double scroll;
	private Opt dragging;
	private boolean dragBar;
	private boolean wasDown;
	private long lastClickNanos;

	// layout, recomputed every frame
	private int panelX, panelW, listTop, listBottom, footerY, ctrlX, ctrlW;
	private final List<int[]> tabRects = new ArrayList<>();

	ConfigScreen(Screen parent) {
		super(Component.literal("Pixel Atmosphere"));
		this.parent = parent;
	}

	@Override
	public boolean isPauseScreen() { return false; }

	@Override
	public void onClose() {
		ConfigIO.save();
		Minecraft.getInstance().gui.setScreen(parent);
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (e.key() == 256) { onClose(); return true; }
		return super.keyPressed(e);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		scroll = clampScroll(scroll - scrollY * ROW_H * 1.5);
		return true;
	}

	// ---------------------------------------------------------------- layout and input

	private List<Opt> opts() { return pages.get(page).opts(); }

	private double maxScroll() { return Math.max(0, opts().size() * ROW_H - (listBottom - listTop)); }

	private double clampScroll(double v) { return Mx.clamp(v, 0, maxScroll()); }

	private void layout() {
		Font font = Minecraft.getInstance().font;
		panelX = 6;
		panelW = Math.min(this.width - 12, 340);
		tabRects.clear();
		int x = panelX + 4, y = 24;
		for (Page pg : pages) {
			int w = font.width(pg.name()) + 12;
			if (x + w > panelX + panelW - 4) { x = panelX + 4; y += 17; }
			tabRects.add(new int[] {x, y, w, 15});
			x += w + 3;
		}
		listTop = y + 21;
		listBottom = this.height - 32;
		footerY = this.height - 26;
		ctrlW = Math.min(150, panelW / 2 - 8);
		ctrlX = panelX + panelW - BAR_W - 10 - ctrlW;
		scroll = clampScroll(scroll);
	}

	private static boolean in(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	/** Called for every click, from the Fabric event and from the polling path; repeats within 150 ms are ignored. */
	void handleClick(double mx, double my, int button) {
		long now = System.nanoTime();
		if (now - lastClickNanos < 150_000_000L) return;
		lastClickNanos = now;
		layout();
		boolean forward = button != 1;

		for (int i = 0; i < tabRects.size(); i++) {
			int[] r = tabRects.get(i);
			if (in(mx, my, r[0], r[1], r[2], r[3])) { page = i; scroll = 0; return; }
		}
		if (in(mx, my, panelX + 8, footerY, 110, 18)) {
			for (Opt o : opts()) o.reset();
			ConfigIO.save();
			return;
		}
		if (in(mx, my, panelX + panelW - 118, footerY, 110, 18)) { onClose(); return; }

		int barX = panelX + panelW - BAR_W - 4;
		if (in(mx, my, barX, listTop, BAR_W, listBottom - listTop)) { dragBar = true; scrollFromY(my); return; }

		List<Opt> list = opts();
		for (int i = 0; i < list.size(); i++) {
			int ry = listTop + i * ROW_H - (int) scroll;
			if (ry < listTop || ry + ROW_H > listBottom) continue;
			if (!in(mx, my, panelX + 6, ry, panelW - BAR_W - 14, ROW_H)) continue;
			Opt o = list.get(i);
			if (o.fraction() >= 0) {
				if (mx >= ctrlX && mx <= ctrlX + ctrlW - 34) { dragging = o; o.setFraction((mx - ctrlX) / (ctrlW - 34.0)); }
			} else if (mx >= ctrlX) {
				o.click(forward);
				ConfigIO.save();
			}
			return;
		}
	}

	private void scrollFromY(double my) {
		double t = (my - listTop) / (double) (listBottom - listTop);
		scroll = clampScroll(t * (maxScroll() + (listBottom - listTop)) - (listBottom - listTop) / 2.0);
	}

	private static boolean anyPressed() {
		MouseHandler mh = Minecraft.getInstance().mouseHandler;
		return mh.isLeftPressed() || mh.isRightPressed() || mh.isMiddlePressed();
	}

	private void poll(int mx, int my) {
		boolean down = anyPressed();
		if (down && !wasDown) handleClick(mx, my, Minecraft.getInstance().mouseHandler.isRightPressed() ? 1 : 0);
		if (down) {
			if (dragging != null) dragging.setFraction((mx - ctrlX) / (ctrlW - 34.0));
			if (dragBar) scrollFromY(my);
		} else if (dragging != null || dragBar) {
			dragging = null;
			dragBar = false;
			ConfigIO.save();
		}
		wasDown = down;
	}

	// ---------------------------------------------------------------- drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
		layout();
		g.fill(panelX, 6, panelX + panelW, this.height - 6, BG);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		poll(mx, my);
		extractBackground(g, mx, my, delta);
		Font font = Minecraft.getInstance().font;

		g.text(font, "Pixel Atmosphere", panelX + 8, 11, WHITE);
		for (int i = 0; i < tabRects.size(); i++) {
			int[] r = tabRects.get(i);
			g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], i == page ? TAB_ON : TAB);
			g.text(font, pages.get(i).name(), r[0] + 6, r[1] + 4, WHITE);
		}

		List<Opt> list = opts();
		for (int i = 0; i < list.size(); i++) {
			int ry = listTop + i * ROW_H - (int) scroll;
			if (ry < listTop || ry + ROW_H > listBottom) continue;
			Opt o = list.get(i);
			if (in(mx, my, panelX + 6, ry, panelW - BAR_W - 14, ROW_H)) g.fill(panelX + 6, ry, panelX + panelW - BAR_W - 8, ry + ROW_H, HOVER);
			g.text(font, o.label, panelX + 10, ry + 6, WHITE);
			drawControl(g, font, o, ry);
		}

		// scrollbar
		int barX = panelX + panelW - BAR_W - 4;
		g.fill(barX, listTop, barX + BAR_W, listBottom, TRACK);
		double ms = maxScroll();
		if (ms > 0) {
			int span = listBottom - listTop;
			int thumb = Math.max(18, (int) (span * span / (ms + span)));
			int ty = listTop + (int) ((span - thumb) * (scroll / ms));
			g.fill(barX, ty, barX + BAR_W, ty + thumb, FILL);
		}

		g.fill(panelX + 8, footerY, panelX + 118, footerY + 18, TAB);
		g.text(font, "Reset this page", panelX + 14, footerY + 5, WHITE);
		g.fill(panelX + panelW - 118, footerY, panelX + panelW - 8, footerY + 18, TAB_ON);
		g.text(font, "Done", panelX + panelW - 118 + 55 - font.width("Done") / 2, footerY + 5, WHITE);
	}

	private void drawControl(GuiGraphicsExtractor g, Font font, Opt o, int ry) {
		if (o.isToggle()) {
			int px = ctrlX + ctrlW - 30, py = ry + 4;
			g.fill(px, py, px + 28, py + 12, o.isOn() ? ON : OFF);
			int kx = o.isOn() ? px + 16 : px + 2;
			g.fill(kx, py + 2, kx + 10, py + 10, WHITE);
			return;
		}
		double frac = o.fraction();
		if (frac >= 0) {
			int trackW = ctrlW - 34;
			g.fill(ctrlX, ry + 8, ctrlX + trackW, ry + 12, TRACK);
			int filled = (int) (trackW * Mx.clamp(frac, 0, 1));
			g.fill(ctrlX, ry + 8, ctrlX + filled, ry + 12, FILL);
			g.fill(ctrlX + filled - 2, ry + 4, ctrlX + filled + 2, ry + 16, WHITE);
			String t = o.text();
			g.text(font, t, ctrlX + ctrlW - font.width(t), ry + 6, DIM);
			return;
		}
		g.fill(ctrlX, ry + 2, ctrlX + ctrlW, ry + ROW_H - 2, TAB);
		String t = o.text();
		g.text(font, t, ctrlX + ctrlW / 2 - font.width(t) / 2, ry + 6, WHITE);
	}
}
