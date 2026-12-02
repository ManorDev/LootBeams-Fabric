package com.lootbeams.core;

/**
 * Hard cooldown and per-tick cap for item drop sound effects
 * so breaking chests with 500+ items never causes audio spam.
 */
public final class AudioThrottler {
	private long lastSoundTimeMs = 0L;
	private long currentTick = -1L;
	private int soundsThisTick = 0;

	public synchronized boolean tryAcquire(long nowMs, long worldTick, long cooldownMs) {
		if (worldTick != currentTick) {
			currentTick = worldTick;
			soundsThisTick = 0;
		}
		if (soundsThisTick >= 2) {
			return false;
		}
		if (nowMs - lastSoundTimeMs < cooldownMs) {
			return false;
		}
		lastSoundTimeMs = nowMs;
		soundsThisTick++;
		return true;
	}

	public synchronized void reset() {
		lastSoundTimeMs = 0L;
		currentTick = -1L;
		soundsThisTick = 0;
	}
}
