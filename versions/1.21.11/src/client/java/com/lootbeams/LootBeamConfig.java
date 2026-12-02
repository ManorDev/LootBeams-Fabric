package com.lootbeams;

import com.lootbeams.core.CompiledRules;
import com.lootbeams.core.ConfigManager;
import com.lootbeams.core.LootBeamConfigData;
import net.fabricmc.loader.api.FabricLoader;

import java.io.File;

public class LootBeamConfig {
	public static void init() {
		ConfigManager.init(new File(FabricLoader.getInstance().getConfigDir().toFile(), "lootbeams.json"));
	}

	public static LootBeamConfigData data() {
		return ConfigManager.getData();
	}

	public static CompiledRules rules() {
		return ConfigManager.getCompiledRules();
	}

	public static void save() {
		ConfigManager.save();
	}
}
