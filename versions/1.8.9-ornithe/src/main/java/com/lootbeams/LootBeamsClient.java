package com.lootbeams;

import com.lootbeams.compat.oneconfig.LootBeamsOneConfig;
import com.lootbeams.core.ConfigManager;
import com.lootbeams.core.EffectiveConfig;
import com.lootbeams.gui.LootBeamsConfigScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.options.KeyBinding;
import net.minecraft.client.options.ServerListEntry;
import net.minecraft.text.LiteralText;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

public class LootBeamsClient implements ClientModInitializer {
	public static final String MODID = "lootbeams";
	public static final Logger LOGGER = LogManager.getLogger(MODID);

	public static final KeyBinding TOGGLE_KEY = new KeyBinding("key.lootbeams.toggle", Keyboard.KEY_NONE, "category.lootbeams");
	public static final KeyBinding CONFIG_KEY = new KeyBinding("key.lootbeams.config", Keyboard.KEY_NONE, "category.lootbeams");

	@Override
	public void onInitializeClient() {
		LootBeamConfig.init();

		if (FabricLoader.getInstance().isModLoaded("oneconfig")) {
			try {
				LootBeamsOneConfig.init();
			} catch (Throwable t) {
				LOGGER.error("Failed to initialize OneConfig integration: ", t);
			}
		}

		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.options != null) {
			KeyBinding[] existing = mc.options.keyBindings;
			KeyBinding[] updated = new KeyBinding[existing.length + 2];
			System.arraycopy(existing, 0, updated, 0, existing.length);
			updated[existing.length] = TOGGLE_KEY;
			updated[existing.length + 1] = CONFIG_KEY;
			mc.options.keyBindings = updated;
		}
	}

	public static void onClientTick(Minecraft mc) {
		if (mc.player != null) {
			ServerListEntry entry = mc.getCurrentServerEntry();
			if (entry != null && entry.ip != null && EffectiveConfig.getServerHost() == null) {
				EffectiveConfig.setServerHost(entry.ip);
			}
			if (EffectiveConfig.consumeSessionNoticeFlag()) {
				mc.player.sendMessage(new LiteralText("[LootBeams] Server rules active: " + EffectiveConfig.getActiveReasonSummary()));
			}
		}

		while (TOGGLE_KEY.consumeClick()) {
			ConfigManager.getData().enabled = !ConfigManager.getData().enabled;
			ConfigManager.save();
			if (mc.player != null) {
				mc.player.sendMessage(new LiteralText("[LootBeams] " + (ConfigManager.getData().enabled ? "Enabled" : "Disabled")));
			}
		}
		while (CONFIG_KEY.consumeClick()) {
			if (mc.screen == null) {
				mc.openScreen(new LootBeamsConfigScreen(null));
			}
		}
		if (mc.world != null && mc.world.getTime() % 40L == 0L) {
			LootBeamRenderer.evictStaleCache(mc.world.getTime());
		}
	}
}
