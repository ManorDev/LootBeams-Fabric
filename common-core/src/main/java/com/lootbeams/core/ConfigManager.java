package com.lootbeams.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Loads, saves, and hot-reloads LootBeamConfigData from config/lootbeams.json.
 * Rebuilds CompiledRules atomically whenever config changes.
 */
public final class ConfigManager {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final AtomicInteger CONFIG_GENERATION = new AtomicInteger(1);

	private static volatile LootBeamConfigData data = new LootBeamConfigData();
	private static volatile CompiledRules compiledRules = CompiledRules.compile(data);
	private static volatile File configFile;

	private ConfigManager() {}

	public static LootBeamConfigData getData() {
		return data;
	}

	public static CompiledRules getCompiledRules() {
		return compiledRules;
	}

	public static int getGeneration() {
		return CONFIG_GENERATION.get();
	}

	public static void init(File file) {
		configFile = file;
		load();
	}

	public static synchronized void load() {
		if (configFile == null) {
			compiledRules = CompiledRules.compile(data);
			CONFIG_GENERATION.incrementAndGet();
			return;
		}
		try {
			if (configFile.exists()) {
				try (InputStreamReader reader = new InputStreamReader(new FileInputStream(configFile), StandardCharsets.UTF_8)) {
					LootBeamConfigData loaded = GSON.fromJson(reader, LootBeamConfigData.class);
					if (loaded != null) {
						loaded.ensureNonNullLists();
						data = loaded;
					} else {
						data = new LootBeamConfigData();
					}
				}
			} else {
				data = new LootBeamConfigData();
				save();
			}
		} catch (Exception e) {
			System.err.println("[LootBeams] Failed to load config file: " + e.getMessage());
		}
		rebuildRules();
	}

	public static synchronized void save() {
		if (configFile == null) return;
		try {
			File parent = configFile.getParentFile();
			if (parent != null && !parent.exists()) {
				parent.mkdirs();
			}
			try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(configFile), StandardCharsets.UTF_8)) {
				GSON.toJson(data, writer);
			}
		} catch (Exception e) {
			System.err.println("[LootBeams] Failed to save config file: " + e.getMessage());
		}
		rebuildRules();
	}

	public static void rebuildRules() {
		data.ensureNonNullLists();
		compiledRules = CompiledRules.compile(data);
		CONFIG_GENERATION.incrementAndGet();
	}

	public static String joinList(List<String> list) {
		if (list == null || list.isEmpty()) return "";
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < list.size(); i++) {
			if (i > 0) sb.append('\n');
			sb.append(list.get(i));
		}
		return sb.toString();
	}

	public static List<String> parseList(String raw) {
		List<String> result = new ArrayList<String>();
		if (raw == null || raw.trim().isEmpty()) return result;
		String[] parts = raw.split("[\\r\\n,]+");
		for (String part : parts) {
			String trimmed = part.trim();
			if (!trimmed.isEmpty()) {
				result.add(trimmed);
			}
		}
		return result;
	}
}
