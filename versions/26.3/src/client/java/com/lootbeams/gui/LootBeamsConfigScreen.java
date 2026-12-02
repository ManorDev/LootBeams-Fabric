package com.lootbeams.gui;

import com.lootbeams.core.ConfigManager;
import com.lootbeams.core.EffectiveConfig;
import com.lootbeams.core.LootBeamConfigData;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * Lightweight zero-dependency vanilla configuration screen for LootBeams (Mojmap).
 */
public class LootBeamsConfigScreen extends Screen {
	private final Screen parent;
	private int presetIdx = 0;

	public LootBeamsConfigScreen(Screen parent) {
		super(Component.literal("LootBeams Settings"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		LootBeamConfigData d = ConfigManager.getData();
		int leftCol = this.width / 2 - 155;
		int rightCol = this.width / 2 + 5;
		int y = 42;
		int step = 24;

		this.addRenderableWidget(Button.builder(toggleText("Enabled", d.enabled), btn -> {
			d.enabled = !d.enabled;
			btn.setMessage(toggleText("Enabled", d.enabled));
		}).bounds(leftCol, y, 150, 20).build());

		this.addRenderableWidget(Button.builder(toggleText("All Items", d.all_items), btn -> {
			d.all_items = !d.all_items;
			btn.setMessage(toggleText("All Items", d.all_items));
		}).bounds(rightCol, y, 150, 20).build());

		y += step;
		this.addRenderableWidget(Button.builder(toggleText("Only Rare", d.only_rare), btn -> {
			d.only_rare = !d.only_rare;
			btn.setMessage(toggleText("Only Rare", d.only_rare));
		}).bounds(leftCol, y, 150, 20).build());

		this.addRenderableWidget(Button.builder(toggleText("Only Equipment", d.only_equipment), btn -> {
			d.only_equipment = !d.only_equipment;
			btn.setMessage(toggleText("Only Equipment", d.only_equipment));
		}).bounds(rightCol, y, 150, 20).build());

		y += step;
		this.addRenderableWidget(Button.builder(toggleText("Only On Ground", d.only_on_ground), btn -> {
			d.only_on_ground = !d.only_on_ground;
			btn.setMessage(toggleText("Only On Ground", d.only_on_ground));
		}).bounds(leftCol, y, 150, 20).build());

		this.addRenderableWidget(Button.builder(toggleText("Line of Sight", d.require_line_of_sight), btn -> {
			d.require_line_of_sight = !d.require_line_of_sight;
			btn.setMessage(toggleText("Line of Sight", d.require_line_of_sight));
		}).bounds(rightCol, y, 150, 20).build());

		y += step;
		this.addRenderableWidget(Button.builder(toggleText("Nametags", d.render_nametags), btn -> {
			d.render_nametags = !d.render_nametags;
			btn.setMessage(toggleText("Nametags", d.render_nametags));
		}).bounds(leftCol, y, 150, 20).build());

		this.addRenderableWidget(Button.builder(toggleText("Nametag Look-Only", d.render_nametags_onlook), btn -> {
			d.render_nametags_onlook = !d.render_nametags_onlook;
			btn.setMessage(toggleText("Nametag Look-Only", d.render_nametags_onlook));
		}).bounds(rightCol, y, 150, 20).build());

		y += step;
		this.addRenderableWidget(Button.builder(toggleText("Ground Glow", d.render_ground_glow), btn -> {
			d.render_ground_glow = !d.render_ground_glow;
			btn.setMessage(toggleText("Ground Glow", d.render_ground_glow));
		}).bounds(leftCol, y, 150, 20).build());

		this.addRenderableWidget(Button.builder(toggleText("Particles", d.render_particles), btn -> {
			d.render_particles = !d.render_particles;
			btn.setMessage(toggleText("Particles", d.render_particles));
		}).bounds(rightCol, y, 150, 20).build());

		y += step;
		this.addRenderableWidget(Button.builder(toggleText("Drop Sound", d.play_drop_sound), btn -> {
			d.play_drop_sound = !d.play_drop_sound;
			btn.setMessage(toggleText("Drop Sound", d.play_drop_sound));
		}).bounds(leftCol, y, 150, 20).build());

		this.addRenderableWidget(Button.builder(toggleText("Shader-Friendly", d.shader_friendly_mode), btn -> {
			d.shader_friendly_mode = !d.shader_friendly_mode;
			btn.setMessage(toggleText("Shader-Friendly", d.shader_friendly_mode));
		}).bounds(rightCol, y, 150, 20).build());

		y += step;
		this.addRenderableWidget(makeSlider(leftCol, y, 150, "Height", 0.2D, 5.0D, d.beam_height, v -> d.beam_height = v));
		this.addRenderableWidget(makeSlider(rightCol, y, 150, "Radius", 0.1D, 3.0D, d.beam_radius, v -> d.beam_radius = v));

		y += step;
		this.addRenderableWidget(makeSlider(leftCol, y, 150, "Alpha", 0.1D, 1.0D, d.beam_alpha, v -> d.beam_alpha = v));
		this.addRenderableWidget(makeSlider(rightCol, y, 150, "Distance", 4.0D, 64.0D, d.render_distance, v -> d.render_distance = v));

		int bottomY = this.height - 28;
		LootBeamConfigData.Preset[] presets = LootBeamConfigData.Preset.values();
		this.addRenderableWidget(Button.builder(Component.literal("Preset: " + presets[presetIdx].name()), btn -> {
			presetIdx = (presetIdx + 1) % presets.length;
			d.applyPreset(presets[presetIdx]);
			ConfigManager.save();
			this.rebuildWidgets();
		}).bounds(leftCol, bottomY, 150, 20).build());

		this.addRenderableWidget(Button.builder(Component.literal("Done"), btn -> this.onClose())
				.bounds(rightCol, bottomY, 150, 20).build());
	}

	private static Component toggleText(String label, boolean value) {
		return Component.literal(label + ": " + (value ? "ON" : "OFF"));
	}

	private static AbstractSliderButton makeSlider(int x, int y, int width, String label, double min, double max, double current, Consumer<Double> setter) {
		double norm = Math.max(0.0D, Math.min(1.0D, (current - min) / (max - min)));
		return new AbstractSliderButton(x, y, width, 20, Component.literal(String.format("%s: %.2f", label, current)), norm) {
			@Override
			protected void updateMessage() {
				double val = min + this.value * (max - min);
				this.setMessage(Component.literal(String.format("%s: %.2f", label, val)));
			}

			@Override
			protected void applyValue() {
				setter.accept(min + this.value * (max - min));
			}
		};
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		graphics.centeredText(this.font, this.title, this.width / 2, 14, 0xFFFFFFFF);
		if (EffectiveConfig.hasActiveServerOverride()) {
			graphics.centeredText(
					this.font,
					Component.literal("Server rules active: " + EffectiveConfig.getActiveReasonSummary()),
					this.width / 2,
					27,
					0xFFFFAA00
			);
		}
	}

	@Override
	public void onClose() {
		ConfigManager.save();
		if (this.minecraft != null) {
			this.minecraft.setScreenAndShow(this.parent);
		}
	}
}
