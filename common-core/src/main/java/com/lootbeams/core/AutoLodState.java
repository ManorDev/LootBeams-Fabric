package com.lootbeams.core;

/**
 * Tracks per-frame visible item counts and computes automatic Level-of-Detail (LOD)
 * degradation for high-density scenes (mob farms, broken chests).
 */
public final class AutoLodState {
	public enum Tier {
		FULL,
		NO_PARTICLES,
		NO_NAMETAGS,
		NO_GLOW,
		CAPPED
	}

	private int previousFrameCount = 0;
	private int currentFrameCount = 0;
	private long lastFrameTick = -1L;

	public void beginItem(long frameId) {
		if (frameId != lastFrameTick) {
			previousFrameCount = currentFrameCount;
			currentFrameCount = 0;
			lastFrameTick = frameId;
		}
		currentFrameCount++;
	}

	public int getCurrentCount() {
		return currentFrameCount;
	}

	public Tier evaluateTier(LootBeamConfigData config) {
		if (!config.auto_lod) return Tier.FULL;
		int count = Math.max(previousFrameCount, currentFrameCount);
		if (count >= config.lod_max_beams && currentFrameCount > config.lod_max_beams) {
			return Tier.CAPPED;
		}
		if (count >= config.lod_glow_threshold) {
			return Tier.NO_GLOW;
		}
		if (count >= config.lod_nametag_threshold) {
			return Tier.NO_NAMETAGS;
		}
		if (count >= config.lod_particle_threshold) {
			return Tier.NO_PARTICLES;
		}
		return Tier.FULL;
	}
}
