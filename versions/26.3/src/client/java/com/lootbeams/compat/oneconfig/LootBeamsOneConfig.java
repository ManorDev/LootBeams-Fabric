package com.lootbeams.compat.oneconfig;

import com.lootbeams.core.ConfigManager;
import com.lootbeams.core.LootBeamConfigData;
import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider;
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch;

public class LootBeamsOneConfig extends Config {
	public static final LootBeamsOneConfig INSTANCE = new LootBeamsOneConfig();

	@Switch(title = "Enable LootBeams", description = "Master switch to enable or disable loot beams and nametags")
	public static boolean enabled = true;

	@Switch(title = "All Items", description = "Render loot beams for all dropped items")
	public static boolean allItems = true;

	@Switch(title = "Only Rare Items", description = "Only render loot beams for rare items")
	public static boolean onlyRare = false;

	@Switch(title = "Only Equipment", description = "Only render loot beams for equipment items")
	public static boolean onlyEquipment = false;

	@Switch(title = "Only On Ground", description = "Only render beams after dropped items touch the ground")
	public static boolean onlyOnGround = false;

	@Switch(title = "Require Line of Sight", description = "Hide beams behind solid blocks")
	public static boolean requireLineOfSight = false;

	@Slider(title = "Beam Radius", description = "Width and scale of the beam cylinder", min = 0.1f, max = 3.0f, step = 0.05f)
	public static float beamRadius = 1.0f;

	@Slider(title = "Beam Height", description = "Height multiplier of the beam", min = 0.2f, max = 5.0f, step = 0.1f)
	public static float beamHeight = 1.0f;

	@Slider(title = "Beam Alpha", description = "Maximum opacity of the beam", min = 0.1f, max = 1.0f, step = 0.05f)
	public static float beamAlpha = 0.85f;

	@Slider(title = "Render Distance", description = "Maximum distance in blocks to render beams and nametags", min = 4.0f, max = 64.0f, step = 1.0f)
	public static float renderDistance = 24.0f;

	@Switch(title = "Ground Glow", description = "Render a soft radial glow disc beneath dropped items")
	public static boolean renderGroundGlow = true;

	@Switch(title = "Beam Particles", description = "Spawn subtle rising particles synced to beam color")
	public static boolean renderParticles = true;

	@Switch(title = "Drop Sound", description = "Play a subtle chime when loot lands (cooldown-throttled)")
	public static boolean playDropSound = true;

	@Switch(title = "Render Nametags", description = "Render floating item name above dropped items")
	public static boolean renderNametags = true;

	@Switch(title = "Nametags Only On Look", description = "Only show nametags when looking towards the item")
	public static boolean renderNametagsOnLook = true;

	@Switch(title = "Render Stack Count", description = "Show item stack count in the nametag")
	public static boolean renderStackCount = true;

	@Switch(title = "Borders", description = "Render colored borders on the nametag")
	public static boolean borders = true;

	@Switch(title = "Auto LOD", description = "Automatically reduce visual density near large item piles")
	public static boolean autoLod = true;

	@Switch(title = "Shader-Friendly Mode", description = "Use translucent entity layer for improved Iris/OptiFine shader compatibility")
	public static boolean shaderFriendlyMode = false;

	public LootBeamsOneConfig() {
		super("lootbeams-oneconfig.json", "/assets/lootbeams/icon.png", "LootBeams", Category.VISUALS);
		String[] keys = {
				"enabled", "allItems", "onlyRare", "onlyEquipment", "onlyOnGround",
				"requireLineOfSight", "beamRadius", "beamHeight", "beamAlpha", "renderDistance",
				"renderGroundGlow", "renderParticles", "playDropSound", "renderNametags",
				"renderNametagsOnLook", "renderStackCount", "borders", "autoLod", "shaderFriendlyMode"
		};
		for (String k : keys) {
			addCallback(k, LootBeamsOneConfig::syncToModConfig);
		}
	}

	public static void init() {
		syncFromModConfig();
	}

	public static void syncFromModConfig() {
		LootBeamConfigData d = ConfigManager.getData();
		enabled = d.enabled;
		allItems = d.all_items;
		onlyRare = d.only_rare;
		onlyEquipment = d.only_equipment;
		onlyOnGround = d.only_on_ground;
		requireLineOfSight = d.require_line_of_sight;
		beamRadius = (float) d.beam_radius;
		beamHeight = (float) d.beam_height;
		beamAlpha = (float) d.beam_alpha;
		renderDistance = (float) d.render_distance;
		renderGroundGlow = d.render_ground_glow;
		renderParticles = d.render_particles;
		playDropSound = d.play_drop_sound;
		renderNametags = d.render_nametags;
		renderNametagsOnLook = d.render_nametags_onlook;
		renderStackCount = d.render_stackcount;
		borders = d.borders;
		autoLod = d.auto_lod;
		shaderFriendlyMode = d.shader_friendly_mode;
	}

	public static void syncToModConfig() {
		LootBeamConfigData d = ConfigManager.getData();
		d.enabled = enabled;
		d.all_items = allItems;
		d.only_rare = onlyRare;
		d.only_equipment = onlyEquipment;
		d.only_on_ground = onlyOnGround;
		d.require_line_of_sight = requireLineOfSight;
		d.beam_radius = beamRadius;
		d.beam_height = beamHeight;
		d.beam_alpha = beamAlpha;
		d.render_distance = renderDistance;
		d.render_ground_glow = renderGroundGlow;
		d.render_particles = renderParticles;
		d.play_drop_sound = playDropSound;
		d.render_nametags = renderNametags;
		d.render_nametags_onlook = renderNametagsOnLook;
		d.render_stackcount = renderStackCount;
		d.borders = borders;
		d.auto_lod = autoLod;
		d.shader_friendly_mode = shaderFriendlyMode;
		ConfigManager.save();
	}
}
