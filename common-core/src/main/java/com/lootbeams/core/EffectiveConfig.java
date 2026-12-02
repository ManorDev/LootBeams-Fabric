package com.lootbeams.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Computes the active, non-mutating runtime configuration by clamping user preferences
 * against active ServerRuleOverride entries and client disabled_servers rules.
 * Never mutates LootBeamConfigData on disk.
 */
public final class EffectiveConfig {
	private static final Map<String, ServerRuleOverride> OVERRIDES = new LinkedHashMap<String, ServerRuleOverride>();
	private static volatile String currentServerHost = null;
	private static volatile boolean noticeShownForSession = false;

	private EffectiveConfig() {}

	public static synchronized void setServerHost(String host) {
		currentServerHost = host;
	}

	public static synchronized String getServerHost() {
		return currentServerHost;
	}

	public static synchronized void putOverride(String sourceId, ServerRuleOverride override) {
		if (sourceId == null || sourceId.isEmpty()) return;
		if (override == null) {
			OVERRIDES.remove(sourceId);
		} else {
			OVERRIDES.put(sourceId, override);
		}
	}

	public static synchronized void clearOverride(String sourceId) {
		if (sourceId != null) {
			OVERRIDES.remove(sourceId);
		}
	}

	public static synchronized void clearAllServerOverrides() {
		OVERRIDES.clear();
		currentServerHost = null;
		noticeShownForSession = false;
	}

	public static synchronized boolean hasActiveServerOverride() {
		return !OVERRIDES.isEmpty();
	}

	public static synchronized boolean consumeSessionNoticeFlag() {
		if (noticeShownForSession || OVERRIDES.isEmpty()) {
			return false;
		}
		noticeShownForSession = true;
		return true;
	}

	public static synchronized Map<String, ServerRuleOverride> getOverridesSnapshot() {
		return Collections.unmodifiableMap(new LinkedHashMap<String, ServerRuleOverride>(OVERRIDES));
	}

	public static synchronized String getActiveReasonSummary() {
		for (ServerRuleOverride o : OVERRIDES.values()) {
			if (o.reason != null && !o.reason.isEmpty()) {
				return o.reason;
			}
		}
		return "Server rules active";
	}

	public static synchronized boolean isEnabled(LootBeamConfigData user, CompiledRules rules) {
		if (!user.enabled) return false;
		if (currentServerHost != null && rules.isServerDisabled(currentServerHost)) {
			return false;
		}
		for (ServerRuleOverride o : OVERRIDES.values()) {
			if (o.disabled) return false;
		}
		return true;
	}

	public static synchronized double getRenderDistance(LootBeamConfigData user) {
		double dist = user.render_distance;
		for (ServerRuleOverride o : OVERRIDES.values()) {
			if (o.maxRenderDistance != null) {
				dist = Math.min(dist, o.maxRenderDistance);
			}
		}
		return Math.max(0.0D, dist);
	}

	public static synchronized double getBeamHeight(LootBeamConfigData user) {
		double height = user.beam_height;
		for (ServerRuleOverride o : OVERRIDES.values()) {
			if (o.maxBeamHeight != null) {
				height = Math.min(height, o.maxBeamHeight);
			}
		}
		return Math.max(0.2D, height);
	}

	public static synchronized boolean isLineOfSightRequired(LootBeamConfigData user) {
		if (user.require_line_of_sight) return true;
		for (ServerRuleOverride o : OVERRIDES.values()) {
			if (Boolean.TRUE.equals(o.requireLineOfSight)) {
				return true;
			}
		}
		return false;
	}

	public static synchronized boolean allowNametags(LootBeamConfigData user) {
		if (!user.render_nametags) return false;
		for (ServerRuleOverride o : OVERRIDES.values()) {
			if (Boolean.FALSE.equals(o.allowNametags)) {
				return false;
			}
		}
		return true;
	}

	public static synchronized boolean allowParticles(LootBeamConfigData user) {
		if (!user.render_particles) return false;
		for (ServerRuleOverride o : OVERRIDES.values()) {
			if (Boolean.FALSE.equals(o.allowParticles)) {
				return false;
			}
		}
		return true;
	}

	public static synchronized boolean allowSounds(LootBeamConfigData user) {
		if (!user.play_drop_sound) return false;
		for (ServerRuleOverride o : OVERRIDES.values()) {
			if (Boolean.FALSE.equals(o.allowSounds)) {
				return false;
			}
		}
		return true;
	}
}
