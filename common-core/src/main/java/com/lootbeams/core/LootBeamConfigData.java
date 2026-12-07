package com.lootbeams.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure Java 8 configuration model for LootBeams.
 * Serialized to config/lootbeams.json. Never mutated by server-side rule overrides.
 */
public class LootBeamConfigData {
	public boolean enabled = true;
	public boolean all_items = true;
	public boolean only_rare = false;
	public boolean only_equipment = false;
	public boolean only_on_ground = false;
	public boolean require_line_of_sight = false;

	public double beam_radius = 1.0D;
	public double beam_height = 1.0D;
	public double beam_y_offset = 0.0D;
	public double beam_alpha = 0.85D;
	public double render_distance = 24.0D;

	public boolean render_ground_glow = true;
	public boolean render_particles = true;
	public boolean despawn_pulse = true;
	public boolean shader_friendly_mode = false;

	public boolean play_drop_sound = false;
	public double drop_sound_volume = 0.45D;
	public double drop_sound_pitch = 1.0D;
	public long drop_sound_cooldown_ms = 120L;

	public boolean render_name_color = true;
	public boolean render_rarity_color = true;
	public boolean render_lore_rarity = true;
	public boolean render_nametags = true;
	public boolean render_nametags_onlook = true;
	public boolean render_stackcount = true;
	public boolean render_rarity_label = false;
	public double nametag_look_sensitivity = 0.018D;
	public double nametag_text_alpha = 1.0D;
	public double nametag_background_alpha = 0.5D;
	public double nametag_scale = 1.0D;
	public double nametag_y_offset = 0.75D;
	public boolean borders = true;
	public boolean white_rarities = false;

	public boolean auto_lod = true;
	public int lod_particle_threshold = 100;
	public int lod_nametag_threshold = 150;
	public int lod_glow_threshold = 200;
	public int lod_max_beams = 350;

	public List<String> whitelist = new ArrayList<String>();
	public List<String> blacklist = new ArrayList<String>();
	public List<String> color_overrides = new ArrayList<String>();
	public List<String> custom_rarities = new ArrayList<String>();
	public List<String> lore_rarities = new ArrayList<String>();
	public List<String> disabled_servers = new ArrayList<String>();

	public enum Preset {
		CLASSIC,
		BORDERLANDS,
		MINIMALIST,
		PERFORMANCE
	}

	public void applyPreset(Preset preset) {
		if (preset == null) return;
		switch (preset) {
			case CLASSIC:
				beam_radius = 1.0D;
				beam_height = 1.0D;
				beam_alpha = 0.85D;
				render_ground_glow = true;
				render_particles = true;
				render_nametags = true;
				render_nametags_onlook = true;
				borders = true;
				auto_lod = true;
				break;
			case BORDERLANDS:
				beam_radius = 1.25D;
				beam_height = 1.6D;
				beam_alpha = 0.92D;
				render_ground_glow = true;
				render_particles = true;
				play_drop_sound = true;
				render_nametags = true;
				render_nametags_onlook = true;
				render_rarity_label = true;
				borders = true;
				break;
			case MINIMALIST:
				beam_radius = 0.65D;
				beam_height = 0.75D;
				beam_alpha = 0.65D;
				render_ground_glow = false;
				render_particles = false;
				play_drop_sound = false;
				render_nametags = true;
				render_nametags_onlook = true;
				borders = false;
				break;
			case PERFORMANCE:
				beam_radius = 0.85D;
				beam_height = 0.9D;
				beam_alpha = 0.75D;
				render_ground_glow = false;
				render_particles = false;
				play_drop_sound = false;
				render_nametags = false;
				auto_lod = true;
				lod_max_beams = 150;
				break;
		}
	}

	public void ensureNonNullLists() {
		if (whitelist == null) whitelist = new ArrayList<String>();
		if (blacklist == null) blacklist = new ArrayList<String>();
		if (color_overrides == null) color_overrides = new ArrayList<String>();
		if (custom_rarities == null) custom_rarities = new ArrayList<String>();
		if (lore_rarities == null) lore_rarities = new ArrayList<String>();
		if (disabled_servers == null) disabled_servers = new ArrayList<String>();
	}
}
