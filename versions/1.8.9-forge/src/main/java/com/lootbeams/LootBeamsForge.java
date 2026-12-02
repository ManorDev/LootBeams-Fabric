package com.lootbeams;

import com.lootbeams.compat.oneconfig.LootBeamsOneConfig;
import com.lootbeams.core.ConfigManager;
import com.lootbeams.core.EffectiveConfig;
import com.lootbeams.gui.LootBeamsConfigScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

@Mod(modid = LootBeamsForge.MODID, name = "LootBeams", version = "1.0.0", clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class LootBeamsForge {
	public static final String MODID = "lootbeams";
	public static final Logger LOGGER = LogManager.getLogger(MODID);

	public static final KeyBinding TOGGLE_KEY = new KeyBinding("key.lootbeams.toggle", Keyboard.KEY_NONE, "category.lootbeams");
	public static final KeyBinding CONFIG_KEY = new KeyBinding("key.lootbeams.config", Keyboard.KEY_NONE, "category.lootbeams");

	@Mod.EventHandler
	public void init(FMLInitializationEvent event) {
		LootBeamConfig.init();

		if (Loader.isModLoaded("oneconfig")) {
			try {
				LootBeamsOneConfig.init();
			} catch (Throwable t) {
				LOGGER.error("Failed to initialize OneConfig integration: ", t);
			}
		}

		ClientRegistry.registerKeyBinding(TOGGLE_KEY);
		ClientRegistry.registerKeyBinding(CONFIG_KEY);
		MinecraftForge.EVENT_BUS.register(this);
	}

	@SubscribeEvent
	public void onClientTick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc == null) return;

		if (mc.thePlayer != null) {
			ServerData entry = mc.getCurrentServerData();
			if (entry != null && entry.serverIP != null && EffectiveConfig.getServerHost() == null) {
				EffectiveConfig.setServerHost(entry.serverIP);
			}
			if (EffectiveConfig.consumeSessionNoticeFlag()) {
				mc.thePlayer.addChatMessage(new ChatComponentText("[LootBeams] Server rules active: " + EffectiveConfig.getActiveReasonSummary()));
			}
		}

		while (TOGGLE_KEY.isPressed()) {
			ConfigManager.getData().enabled = !ConfigManager.getData().enabled;
			ConfigManager.save();
			if (mc.thePlayer != null) {
				mc.thePlayer.addChatMessage(new ChatComponentText("[LootBeams] " + (ConfigManager.getData().enabled ? "Enabled" : "Disabled")));
			}
		}
		while (CONFIG_KEY.isPressed()) {
			if (mc.currentScreen == null) {
				mc.displayGuiScreen(new LootBeamsConfigScreen(null));
			}
		}
		if (mc.theWorld != null && mc.theWorld.getTotalWorldTime() % 40L == 0L) {
			LootBeamRenderer.evictStaleCache(mc.theWorld.getTotalWorldTime());
		}
	}

	@SubscribeEvent
	public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
		EffectiveConfig.clearAllServerOverrides();
		LootBeamRenderer.clearRuntimeState();
	}
}
