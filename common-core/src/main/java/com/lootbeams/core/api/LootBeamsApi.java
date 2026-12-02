package com.lootbeams.core.api;

import com.lootbeams.core.EffectiveConfig;
import com.lootbeams.core.ServerRuleOverride;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Public version-agnostic API for server rule overrides and beam render events.
 */
public final class LootBeamsApi {
	public static final String SERVER_RULES_CHANNEL = "lootbeams:server_rules";

	public static final class RenderEvent {
		public final String itemId;
		public final int count;
		public int rgbColor;
		public float beamHeight;
		public boolean renderNametag;
		public boolean cancelled = false;

		public RenderEvent(String itemId, int count, int rgbColor, float beamHeight, boolean renderNametag) {
			this.itemId = itemId;
			this.count = count;
			this.rgbColor = rgbColor;
			this.beamHeight = beamHeight;
			this.renderNametag = renderNametag;
		}
	}

	public interface RenderListener {
		void onRenderLootBeam(RenderEvent event);
	}

	private static final List<RenderListener> LISTENERS = new CopyOnWriteArrayList<RenderListener>();

	private LootBeamsApi() {}

	public static void registerServerRuleOverride(String sourceId, ServerRuleOverride override) {
		EffectiveConfig.putOverride(sourceId, override);
	}

	public static void clearServerRuleOverride(String sourceId) {
		EffectiveConfig.clearOverride(sourceId);
	}

	public static boolean hasActiveServerOverride() {
		return EffectiveConfig.hasActiveServerOverride();
	}

	public static void registerRenderListener(RenderListener listener) {
		if (listener != null) {
			LISTENERS.add(listener);
		}
	}

	public static RenderEvent fireRenderEvent(String itemId, int count, int rgbColor, float beamHeight, boolean renderNametag) {
		if (LISTENERS.isEmpty()) return null;
		RenderEvent event = new RenderEvent(itemId, count, rgbColor, beamHeight, renderNametag);
		for (RenderListener listener : LISTENERS) {
			listener.onRenderLootBeam(event);
			if (event.cancelled) break;
		}
		return event;
	}
}
