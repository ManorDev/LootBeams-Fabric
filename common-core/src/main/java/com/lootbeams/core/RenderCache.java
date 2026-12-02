package com.lootbeams.core;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Entity-keyed render cache to prevent per-frame NBT/DataComponent parsing,
 * color resolution, and string formatting. Invalidated on stack/count/config change.
 */
public final class RenderCache {
	public static final class Entry {
		public int stackFingerprint;
		public int count;
		public int configGen;
		public boolean shouldRender;
		public int argbColor;
		public String displayName;
		public long lastSeenTick;
		public long lastLosTick = -100L;
		public boolean lastLosVisible = true;
	}

	private static final int MAX_ENTRIES = 2048;
	private final Map<Integer, Entry> entries = new HashMap<Integer, Entry>(256);

	public Entry getIfValid(int entityId, int stackFingerprint, int count, int configGen, long currentTick) {
		Entry e = entries.get(entityId);
		if (e == null) return null;
		e.lastSeenTick = currentTick;
		if (e.stackFingerprint == stackFingerprint && e.count == count && e.configGen == configGen) {
			return e;
		}
		return null;
	}

	public Entry put(int entityId, int stackFingerprint, int count, int configGen, boolean shouldRender, int argbColor, String displayName, long currentTick) {
		if (entries.size() >= MAX_ENTRIES) {
			evictStale(currentTick);
		}
		Entry e = entries.get(entityId);
		if (e == null) {
			e = new Entry();
			entries.put(entityId, e);
		}
		e.stackFingerprint = stackFingerprint;
		e.count = count;
		e.configGen = configGen;
		e.shouldRender = shouldRender;
		e.argbColor = argbColor;
		e.displayName = displayName;
		e.lastSeenTick = currentTick;
		return e;
	}

	public void evictStale(long currentTick) {
		Iterator<Map.Entry<Integer, Entry>> it = entries.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<Integer, Entry> next = it.next();
			if (currentTick - next.getValue().lastSeenTick > 100L) {
				it.remove();
			}
		}
		if (entries.size() >= MAX_ENTRIES) {
			entries.clear();
		}
	}

	public void clear() {
		entries.clear();
	}
}
