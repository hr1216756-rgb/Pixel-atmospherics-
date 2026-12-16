package id.pixelatmos;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PixelAtmosClient implements ClientModInitializer {
	public static final String MOD_ID = "pixelatmos";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static KeyMapping openConfigKey;

	@Override
	public void onInitializeClient() {
		ConfigIO.load();

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		openConfigKey = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.pixelatmos.config", InputConstants.Type.KEYBOARD, InputConstants.KEY_V, category));

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (openConfigKey.consumeClick()) {
				mc.gui.setScreen(new ConfigScreen(mc.gui.screen()));
			}
			Engine.tick(mc);
		});

		LevelRenderEvents.COLLECT_SUBMITS.register(Engine::submit);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> Engine.reset());
		ClientLifecycleEvents.CLIENT_STOPPING.register(Engine::restoreVanillaClouds);

		ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
			if (screen instanceof ConfigScreen cs) {
				ScreenMouseEvents.beforeMouseClick(screen).register((scr, event) -> cs.handleClick(event.x(), event.y(), event.button()));
				return;
			}
			String name = screen.getClass().getSimpleName();
			if (Config.INSTANCE.optionsButton && (name.equals("OptionsScreen") || name.equals("PauseScreen"))) {
				Button button = Button.builder(Component.literal("Pixel Atmosphere"),
						b -> client.gui.setScreen(new ConfigScreen(screen)))
					.bounds(6, h - 26, 110, 20).build();
				Screens.getWidgets(screen).add(button);
			}
		});

		LOGGER.info("Pixel Atmosphere loaded - press V (or use the Options/Pause button) for settings");
	}
}
