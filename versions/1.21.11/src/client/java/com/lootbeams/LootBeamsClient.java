package com.lootbeams;

import com.lootbeams.core.ConfigManager;
import com.lootbeams.gui.LootBeamsConfigScreen;
import com.lootbeams.net.LootBeamsNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Item;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class LootBeamsClient implements ClientModInitializer {
	public static final String MODID = "lootbeams";
	public static final Logger LOGGER = LoggerFactory.getLogger(MODID);
	public static final Set<Item> CRASH_BLACKLIST = Collections.synchronizedSet(new HashSet<>());

	private static KeyBinding toggleKey;
	private static KeyBinding configKey;

	@Override
	public void onInitializeClient() {
		LootBeamConfig.init();
		if (FabricLoader.getInstance().isModLoaded("oneconfig")) {
			try {
				com.lootbeams.compat.oneconfig.LootBeamsOneConfig.init();
				LOGGER.info("LootBeams OneConfig integration initialized");
			} catch (Throwable t) {
				LOGGER.warn("Failed to initialize OneConfig integration", t);
			}
		}

		LootBeamsNetworking.register();

		KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(MODID, "main"));
		toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.lootbeams.toggle",
				InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_UNKNOWN,
				category
		));
		configKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.lootbeams.config",
				InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_UNKNOWN,
				category
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (toggleKey.wasPressed()) {
				ConfigManager.getData().enabled = !ConfigManager.getData().enabled;
				ConfigManager.save();
				if (client.player != null) {
					client.player.sendMessage(
							Text.literal("[LootBeams] " + (ConfigManager.getData().enabled ? "Enabled" : "Disabled")),
							true
					);
				}
			}
			while (configKey.wasPressed()) {
				if (client.currentScreen == null) {
					client.setScreen(new LootBeamsConfigScreen(null));
				}
			}
			if (client.world != null && client.world.getTime() % 40L == 0L) {
				LootBeamRenderer.evictStaleCache(client.world.getTime());
			}
		});

		LOGGER.info("LootBeams initialized for Fabric");
	}
}
