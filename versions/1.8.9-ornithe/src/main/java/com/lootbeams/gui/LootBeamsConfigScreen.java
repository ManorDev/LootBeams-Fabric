package com.lootbeams.gui;

import com.lootbeams.core.ConfigManager;
import com.lootbeams.core.EffectiveConfig;
import com.lootbeams.core.LootBeamConfigData;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;

public class LootBeamsConfigScreen extends Screen {
	private final Screen parent;
	private int presetIdx = 0;

	public LootBeamsConfigScreen(Screen parent) {
		this.parent = parent;
	}

	@Override
	public void init() {
		this.buttons.clear();
		LootBeamConfigData d = ConfigManager.getData();
		int leftCol = this.width / 2 - 155;
		int rightCol = this.width / 2 + 5;
		int y = 42;
		int step = 24;

		this.buttons.add(new ButtonWidget(1, leftCol, y, 150, 20, toggleText("Enabled", d.enabled)));
		this.buttons.add(new ButtonWidget(2, rightCol, y, 150, 20, toggleText("All Items", d.all_items)));
		y += step;
		this.buttons.add(new ButtonWidget(3, leftCol, y, 150, 20, toggleText("Only Rare", d.only_rare)));
		this.buttons.add(new ButtonWidget(4, rightCol, y, 150, 20, toggleText("Only Equipment", d.only_equipment)));
		y += step;
		this.buttons.add(new ButtonWidget(5, leftCol, y, 150, 20, toggleText("Only On Ground", d.only_on_ground)));
		this.buttons.add(new ButtonWidget(6, rightCol, y, 150, 20, toggleText("Line of Sight", d.require_line_of_sight)));
		y += step;
		this.buttons.add(new ButtonWidget(7, leftCol, y, 150, 20, toggleText("Nametags", d.render_nametags)));
		this.buttons.add(new ButtonWidget(8, rightCol, y, 150, 20, toggleText("Nametag Look-Only", d.render_nametags_onlook)));
		y += step;
		this.buttons.add(new ButtonWidget(9, leftCol, y, 150, 20, toggleText("Ground Glow", d.render_ground_glow)));
		this.buttons.add(new ButtonWidget(10, rightCol, y, 150, 20, toggleText("Drop Sound", d.play_drop_sound)));
		y += step;
		this.buttons.add(new ButtonWidget(11, leftCol, y, 150, 20, toggleText("Auto LOD", d.auto_lod)));
		this.buttons.add(new ButtonWidget(12, rightCol, y, 150, 20, toggleText("Borders", d.borders)));

		int bottomY = this.height - 28;
		LootBeamConfigData.Preset[] presets = LootBeamConfigData.Preset.values();
		this.buttons.add(new ButtonWidget(13, leftCol, bottomY, 150, 20, "Preset: " + presets[presetIdx].name()));
		this.buttons.add(new ButtonWidget(14, rightCol, bottomY, 150, 20, "Done"));
	}

	private static String toggleText(String label, boolean val) {
		return label + ": " + (val ? "ON" : "OFF");
	}

	@Override
	protected void buttonClicked(ButtonWidget button) {
		LootBeamConfigData d = ConfigManager.getData();
		switch (button.id) {
			case 1: d.enabled = !d.enabled; break;
			case 2: d.all_items = !d.all_items; break;
			case 3: d.only_rare = !d.only_rare; break;
			case 4: d.only_equipment = !d.only_equipment; break;
			case 5: d.only_on_ground = !d.only_on_ground; break;
			case 6: d.require_line_of_sight = !d.require_line_of_sight; break;
			case 7: d.render_nametags = !d.render_nametags; break;
			case 8: d.render_nametags_onlook = !d.render_nametags_onlook; break;
			case 9: d.render_ground_glow = !d.render_ground_glow; break;
			case 10: d.play_drop_sound = !d.play_drop_sound; break;
			case 11: d.auto_lod = !d.auto_lod; break;
			case 12: d.borders = !d.borders; break;
			case 13:
				LootBeamConfigData.Preset[] presets = LootBeamConfigData.Preset.values();
				presetIdx = (presetIdx + 1) % presets.length;
				d.applyPreset(presets[presetIdx]);
				break;
			case 14:
				ConfigManager.save();
				this.minecraft.openScreen(this.parent);
				return;
		}
		ConfigManager.save();
		this.init();
	}

	@Override
	public void render(int mouseX, int mouseY, float tickDelta) {
		this.renderBackground();
		this.drawCenteredString(this.textRenderer, "LootBeams Settings", this.width / 2, 14, 0xFFFFFF);
		if (EffectiveConfig.hasActiveServerOverride()) {
			this.drawCenteredString(this.textRenderer, "Server rules active: " + EffectiveConfig.getActiveReasonSummary(), this.width / 2, 27, 0xFFAA00);
		}
		super.render(mouseX, mouseY, tickDelta);
	}

	@Override
	public void removed() {
		ConfigManager.save();
	}
}
