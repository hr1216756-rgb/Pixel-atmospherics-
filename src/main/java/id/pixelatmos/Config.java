package id.pixelatmos;

/** Every user-tweakable value. Plain public fields so Gson can read and write them directly. */
public final class Config {
	public static Config INSTANCE = new Config();

	/** Bumped when defaults change enough that an older saved file should be replaced. */
	static final int VERSION = 2;
	/** 0 until written by ConfigIO.save, so a file from before versioning reads as old. */
	public int configVersion;

	// ---- general
	public boolean enabled = true;
	/** Snap positions and rotations to a pixel grid so everything looks like pixel art. */
	public boolean pixelSnap = true;
	/** Pixels per block used by the snapping (8, 16 or 32). */
	public int pixelsPerBlock = 16;
	public boolean optionsButton = true;

	// ---- wind
	public boolean windAuto = true;
	public float windAngle = 40f;
	public float windStrength = 1f;
	public float windGust = 1f;
	public float windTurbulence = 1f;

	// ---- wind lines
	public boolean windLines = true;
	public int windLineCount = 10;
	public int windLineLength = 14;
	public float windLineSpeed = 1f;
	public float windLineOpacity = 0.75f;
	public int windLineWidth = 2;
	public int windLineColor = 0;

	// ---- leaves
	public boolean leaves = true;
	public int leafMax = 260;
	public float leafRate = 1f;
	public float leafSize = 1f;
	public int leafRange = 20;
	/** 0 auto (by leaf block), 1 green, 2 autumn, 3 cherry pink, 4 rainbow */
	public int leafPalette = 0;
	public boolean leafGround = true;
	public float leafSpin = 1f;
	public float leafOpacity = 1f;

	// ---- god rays
	public boolean godRays = true;
	public float godRayIntensity = 1f;
	public int godRayCount = 22;
	public float godRayLength = 1f;
	public float godRayWarmth = 0.5f;
	public boolean sunGlow = true;
	public boolean godRayShimmer = true;

	// ---- sunlight in water
	public boolean waterShafts = true;
	public int shaftCount = 24;
	public float shaftIntensity = 1f;
	public int shaftLength = 16;
	public float shaftWidth = 1f;
	public float shaftSway = 1f;

	// ---- beach waves
	public boolean waves = true;
	public int waveRange = 24;
	public float waveSpeed = 1f;
	public float waveSpacing = 2.5f;
	public float waveOpacity = 0.5f;
	public int waveReach = 8;
	public boolean waveSwash = true;
	public boolean wetSand = true;
	/** Foam pixels per block. */
	public int waveRes = 4;

	// ---- haze / fog
	public boolean haze = true;
	public float hazeDensity = 1f;
	public int hazeStart = 50;
	public float hazeHeight = 0.4f;
	public int hazeLayers = 4;
	/** 0 auto, 1 white, 2 warm, 3 cool */
	public int hazeTint = 0;
	public boolean hazeDawnBoost = true;
	public boolean hazeRainBoost = true;

	// ---- clouds
	public boolean clouds = true;
	public int cloudHeight = 150;
	public float cloudCoverage = 0.5f;
	public float cloudScale = 1f;
	public float cloudSpeed = 1f;
	public float cloudThickness = 1f;
	public int cloudCell = 12;
	public int cloudRadius = 420;
	public float cloudOpacity = 1f;
	public float cloudShade = 1f;
	public boolean hideVanillaClouds = true;
	/** Remembers the vanilla cloud setting while ours replaces it. Not shown in the menu. */
	public String vanillaCloudBackup = "";

	// ---- shadows
	public boolean shadows = true;
	public float shadowOpacity = 0.35f;
	public float shadowLength = 1f;
	public boolean shadowPlayers = true;
	public boolean shadowMobs = true;
	public boolean shadowSoft = true;

	/** Fail closed: a hand-edited or corrupt file can never push a loop bound or radius to something absurd. */
	void sanitize() {
		pixelsPerBlock = pixelsPerBlock <= 8 ? 8 : (pixelsPerBlock >= 32 ? 32 : 16);

		windAngle = (float) Mx.clamp(windAngle, -720, 720);
		windStrength = (float) Mx.clamp(windStrength, 0, 3);
		windGust = (float) Mx.clamp(windGust, 0, 3);
		windTurbulence = (float) Mx.clamp(windTurbulence, 0, 3);

		windLineCount = Mx.clamp(windLineCount, 0, 60);
		windLineLength = Mx.clamp(windLineLength, 3, 24);
		windLineSpeed = (float) Mx.clamp(windLineSpeed, 0.1, 4);
		windLineOpacity = (float) Mx.clamp(windLineOpacity, 0, 1);
		windLineWidth = Mx.clamp(windLineWidth, 1, 4);
		windLineColor = Mx.clamp(windLineColor, 0, 2);

		leafMax = Mx.clamp(leafMax, 0, 800);
		leafRate = (float) Mx.clamp(leafRate, 0, 4);
		leafSize = (float) Mx.clamp(leafSize, 0.3, 3);
		leafRange = Mx.clamp(leafRange, 6, 40);
		leafPalette = Mx.clamp(leafPalette, 0, 4);
		leafSpin = (float) Mx.clamp(leafSpin, 0, 3);
		leafOpacity = (float) Mx.clamp(leafOpacity, 0, 1);

		godRayIntensity = (float) Mx.clamp(godRayIntensity, 0, 3);
		godRayCount = Mx.clamp(godRayCount, 4, 64);
		godRayLength = (float) Mx.clamp(godRayLength, 0.3, 2.5);
		godRayWarmth = (float) Mx.clamp(godRayWarmth, 0, 1);

		shaftCount = Mx.clamp(shaftCount, 0, 120);
		shaftIntensity = (float) Mx.clamp(shaftIntensity, 0, 3);
		shaftLength = Mx.clamp(shaftLength, 3, 40);
		shaftWidth = (float) Mx.clamp(shaftWidth, 0.3, 4);
		shaftSway = (float) Mx.clamp(shaftSway, 0, 3);

		waveRange = Mx.clamp(waveRange, 8, 48);
		waveSpeed = (float) Mx.clamp(waveSpeed, 0.1, 4);
		waveSpacing = (float) Mx.clamp(waveSpacing, 1, 8);
		waveOpacity = (float) Mx.clamp(waveOpacity, 0, 1);
		waveReach = Mx.clamp(waveReach, 2, 16);
		waveRes = Mx.clamp(waveRes, 2, 6);

		hazeDensity = (float) Mx.clamp(hazeDensity, 0, 3);
		hazeStart = Mx.clamp(hazeStart, 8, 300);
		hazeHeight = (float) Mx.clamp(hazeHeight, 0, 1);
		hazeLayers = Mx.clamp(hazeLayers, 2, 12);
		hazeTint = Mx.clamp(hazeTint, 0, 3);

		cloudHeight = Mx.clamp(cloudHeight, 70, 400);
		cloudCoverage = (float) Mx.clamp(cloudCoverage, 0, 1);
		cloudScale = (float) Mx.clamp(cloudScale, 0.4, 3);
		cloudSpeed = (float) Mx.clamp(cloudSpeed, 0, 5);
		cloudThickness = (float) Mx.clamp(cloudThickness, 0.4, 2);
		cloudCell = Mx.clamp(cloudCell, 6, 32);
		cloudRadius = Mx.clamp(cloudRadius, 100, 700);
		cloudOpacity = (float) Mx.clamp(cloudOpacity, 0, 1);
		cloudShade = (float) Mx.clamp(cloudShade, 0, 1.5);
		if (vanillaCloudBackup == null) vanillaCloudBackup = "";

		shadowOpacity = (float) Mx.clamp(shadowOpacity, 0, 1);
		shadowLength = (float) Mx.clamp(shadowLength, 0, 3);
	}
}
