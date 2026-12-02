package com.lootbeams;

import com.lootbeams.core.ConfigManager;
import com.lootbeams.gui.LootBeamsConfigScreen;
import com.lootbeams.net.LootBeamsNetworking;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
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

	private static KeyMapping toggleKey;
	private static KeyMapping configKey;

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

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MODID, "main"));
		toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.lootbeams.toggle",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_UNKNOWN,
				category
		));
		configKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.lootbeams.config",
				InputConstants.Type.KEYSYM,
				GLFW.GLFW_KEY_UNKNOWN,
				category
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (toggleKey.consumeClick()) {
				ConfigManager.getData().enabled = !ConfigManager.getData().enabled;
				ConfigManager.save();
				if (client.player != null) {
					client.player.sendOverlayMessage(
							Component.literal("[LootBeams] " + (ConfigManager.getData().enabled ? "Enabled" : "Disabled"))
					);
				}
			}
			while (configKey.consumeClick()) {
				if (client.screen == null) {
					client.setScreen(new LootBeamsConfigScreen(null));
				}
			}
			if (client.level != null && client.level.getGameTime() % 40L == 0L) {
				LootBeamRenderer.evictStaleCache(client.level.getGameTime());
			}
		});

		LOGGER.info("LootBeams initialized for Fabric");
	}
}
