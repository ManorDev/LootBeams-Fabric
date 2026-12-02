package com.lootbeams.core;

import com.google.gson.Gson;

/**
 * Immutable server-supplied rule override parsed from lootbeams:server_rules
 * or assets/lootbeams/server_rules.json.
 */
public final class ServerRuleOverride {
	private static final Gson GSON = new Gson();
	public static final int MAX_PAYLOAD_BYTES = 4096;

	public int version = 1;
	public boolean disabled = false;
	public Double maxRenderDistance;
	public Double maxBeamHeight;
	public Boolean requireLineOfSight;
	public Boolean allowNametags;
	public Boolean allowParticles;
	public Boolean allowSounds;
	public String reason;

	public static ServerRuleOverride fromJson(String json) {
		if (json == null || json.isEmpty() || json.length() > MAX_PAYLOAD_BYTES) {
			return null;
		}
		try {
			ServerRuleOverride parsed = GSON.fromJson(json, ServerRuleOverride.class);
			if (parsed == null || parsed.version < 1) {
				return null;
			}
			if (parsed.maxRenderDistance != null && parsed.maxRenderDistance < 0.0D) {
				parsed.maxRenderDistance = 0.0D;
			}
			if (parsed.maxBeamHeight != null && parsed.maxBeamHeight < 0.2D) {
				parsed.maxBeamHeight = 0.2D;
			}
			return parsed;
		} catch (Exception e) {
			return null;
		}
	}
}
