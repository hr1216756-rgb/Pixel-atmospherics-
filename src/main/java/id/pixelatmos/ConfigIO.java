package id.pixelatmos;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads and writes .minecraft/config/pixelatmos.json */
final class ConfigIO {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pixelatmos.json");

	private ConfigIO() { }

	static void load() {
		if (Files.exists(FILE)) {
			try {
				Config c = GSON.fromJson(Files.readString(FILE), Config.class);
				if (c != null && c.configVersion >= Config.VERSION) {
					Config.INSTANCE = c;
				} else if (c != null) {
					// older defaults: start fresh, but keep the saved vanilla cloud setting so it can still be restored
					Config.INSTANCE.vanillaCloudBackup = c.vanillaCloudBackup == null ? "" : c.vanillaCloudBackup;
				}
			} catch (IOException | RuntimeException e) {
				PixelAtmosClient.LOGGER.warn("Could not read {}, using defaults", FILE, e);
				Config.INSTANCE = new Config();
			}
		}
		Config.INSTANCE.sanitize();
		save();
	}

	static void save() {
		Config.INSTANCE.sanitize();
		Config.INSTANCE.configVersion = Config.VERSION;
		try {
			Files.writeString(FILE, GSON.toJson(Config.INSTANCE));
		} catch (IOException e) {
			PixelAtmosClient.LOGGER.warn("Could not save {}", FILE, e);
		}
	}
}
