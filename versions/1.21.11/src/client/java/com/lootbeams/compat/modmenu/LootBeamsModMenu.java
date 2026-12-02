package com.lootbeams.compat.modmenu;

import com.lootbeams.gui.LootBeamsConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

public class LootBeamsModMenu implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return LootBeamsConfigScreen::new;
	}
}
