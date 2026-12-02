package com.lootbeams;

import com.lootbeams.core.CompiledRules;
import com.lootbeams.core.ConfigManager;
import com.lootbeams.core.LootBeamConfigData;
import net.minecraftforge.fml.common.Loader;

import java.io.File;

public class LootBeamConfig {
	public static void init() {
		ConfigManager.init(new File(Loader.instance().getConfigDir(), "lootbeams.json"));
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
