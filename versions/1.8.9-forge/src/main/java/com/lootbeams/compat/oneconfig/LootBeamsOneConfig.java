package com.lootbeams.compat.oneconfig;

import com.lootbeams.core.ConfigManager;
import com.lootbeams.core.LootBeamConfigData;
import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown;
import org.polyfrost.oneconfig.api.config.v1.annotations.Number;
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider;
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch;
import org.polyfrost.oneconfig.api.config.v1.annotations.Text;

public class LootBeamsOneConfig extends Config {
	public static final LootBeamsOneConfig INSTANCE = new LootBeamsOneConfig();
	private static volatile boolean syncing = false;

	// ==================== GENERAL ====================
	@Switch(title = "Enable LootBeams", description = "Master switch to enable or disable loot beams and nametags", category = "General")
	public static boolean enabled = true;

	@Dropdown(title = "Visual Preset", description = "Apply a built-in visual preset (updates sliders and toggles)", category = "General", options = {"Custom", "Classic", "Borderlands", "Minimalist", "Performance"})
	public static int presetIndex = 0;

	@Switch(title = "All Items", description = "Render loot beams for all dropped items", category = "General", subcategory = "Item Filtering")
	public static boolean allItems = true;

	@Switch(title = "Only Rare Items", description = "Only render loot beams for rare items", category = "General", subcategory = "Item Filtering")
	public static boolean onlyRare = false;

	@Switch(title = "Only Equipment", description = "Only render loot beams for equipment items", category = "General", subcategory = "Item Filtering")
	public static boolean onlyEquipment = false;

	@Switch(title = "Only On Ground", description = "Only render beams after dropped items touch the ground", category = "General", subcategory = "Visibility")
	public static boolean onlyOnGround = false;

	@Switch(title = "Require Line of Sight", description = "Hide beams behind solid blocks", category = "General", subcategory = "Visibility")
	public static boolean requireLineOfSight = false;

	// ==================== BEAM GEOMETRY & VISUALS ====================
	@Slider(title = "Beam Radius", description = "Width and scale of the beam cylinder", category = "Beam", min = 0.1f, max = 3.0f, step = 0.05f)
	public static float beamRadius = 1.0f;

	@Slider(title = "Beam Height", description = "Height multiplier of the beam", category = "Beam", min = 0.2f, max = 5.0f, step = 0.1f)
	public static float beamHeight = 1.0f;

	@Slider(title = "Beam Y Offset", description = "Vertical offset of the beam relative to the item", category = "Beam", min = -1.0f, max = 2.0f, step = 0.05f)
	public static float beamYOffset = 0.0f;

	@Slider(title = "Beam Alpha", description = "Maximum opacity of the beam", category = "Beam", min = 0.1f, max = 1.0f, step = 0.05f)
	public static float beamAlpha = 0.85f;

	@Slider(title = "Render Distance", description = "Maximum distance in blocks to render beams and nametags", category = "Beam", min = 4.0f, max = 64.0f, step = 1.0f)
	public static float renderDistance = 24.0f;

	@Switch(title = "Ground Glow", description = "Render a soft radial glow disc beneath dropped items", category = "Beam", subcategory = "Effects")
	public static boolean renderGroundGlow = true;

	@Switch(title = "Beam Particles", description = "Spawn subtle rising particles synced to beam color", category = "Beam", subcategory = "Effects")
	public static boolean renderParticles = true;

	@Switch(title = "Despawn Warning Pulse", description = "Pulse beam opacity when an item is close to despawning", category = "Beam", subcategory = "Effects")
	public static boolean despawnPulse = true;

	@Switch(title = "Shader-Friendly Mode", description = "Use translucent entity layer for improved Iris/OptiFine shader compatibility", category = "Beam", subcategory = "Effects")
	public static boolean shaderFriendlyMode = false;

	// ==================== NAMETAGS ====================
	@Switch(title = "Render Nametags", description = "Render floating item name above dropped items", category = "Nametags")
	public static boolean renderNametags = true;

	@Switch(title = "Nametags Only On Look", description = "Only show nametags when looking towards the item", category = "Nametags")
	public static boolean renderNametagsOnLook = true;

	@Switch(title = "Render Stack Count", description = "Show item stack count in the nametag", category = "Nametags")
	public static boolean renderStackCount = true;

	@Switch(title = "Render Rarity Label", description = "Append rarity tier label to non-common item nametags", category = "Nametags")
	public static boolean renderRarityLabel = false;

	@Switch(title = "Borders", description = "Render colored borders on the nametag", category = "Nametags")
	public static boolean borders = true;

	@Slider(title = "Nametag Scale", description = "Scale multiplier for floating nametags", category = "Nametags", subcategory = "Appearance", min = 0.25f, max = 2.5f, step = 0.05f)
	public static float nametagScale = 1.0f;

	@Slider(title = "Nametag Y Offset", description = "Vertical offset for floating nametags", category = "Nametags", subcategory = "Appearance", min = 0.0f, max = 2.5f, step = 0.05f)
	public static float nametagYOffset = 0.75f;

	@Slider(title = "Nametag Text Alpha", description = "Opacity of nametag text", category = "Nametags", subcategory = "Appearance", min = 0.1f, max = 1.0f, step = 0.05f)
	public static float nametagTextAlpha = 1.0f;

	@Slider(title = "Nametag Background Alpha", description = "Opacity of nametag background", category = "Nametags", subcategory = "Appearance", min = 0.0f, max = 1.0f, step = 0.05f)
	public static float nametagBackgroundAlpha = 0.5f;

	@Slider(title = "Look Sensitivity", description = "Cone tolerance for look-only nametags", category = "Nametags", subcategory = "Appearance", min = 0.005f, max = 0.1f, step = 0.002f)
	public static float nametagLookSensitivity = 0.018f;

	// ==================== COLORS & RARITIES ====================
	@Switch(title = "Use Display Name Color", description = "Use custom formatting color from item display names", category = "Colors")
	public static boolean renderNameColor = true;

	@Switch(title = "Use Rarity Color", description = "Use item rarity tier color", category = "Colors")
	public static boolean renderRarityColor = true;

	@Switch(title = "Use Lore Rarity", description = "Parse custom lore rarity lines on multiplayer RPG/SkyBlock servers", category = "Colors")
	public static boolean renderLoreRarity = true;

	@Switch(title = "Allow White Rarities", description = "Keep white beams in Only-Rare mode for common items", category = "Colors")
	public static boolean whiteRarities = false;

	@Text(title = "Color Overrides", description = "One per line or comma-separated: item_id=#HEX, namespace=#HEX, #tag=#HEX, or regex:pattern=#HEX", category = "Colors", multiline = true, placeholder = "minecraft:diamond=#4AEDD9")
	public static String colorOverridesText = "";

	@Text(title = "Custom Rarities", description = "Custom rarity color mappings: item_id=#HEX or #tag=#HEX", category = "Colors", multiline = true, placeholder = "#c:gems=#17DD62")
	public static String customRaritiesText = "";

	@Text(title = "Lore Rarity Rules", description = "Custom lore regex color mappings: PATTERN=#HEX", category = "Colors", multiline = true, placeholder = "MYTHIC=#FF55FF")
	public static String loreRaritiesText = "";

	// ==================== FILTERS & SERVERS ====================
	@Text(title = "Whitelist", description = "Item IDs, namespaces, #tags, or regex:patterns to always show", category = "Filters", multiline = true, placeholder = "minecraft:diamond_sword")
	public static String whitelistText = "";

	@Text(title = "Blacklist", description = "Item IDs, namespaces, #tags, or regex:patterns to always hide", category = "Filters", multiline = true, placeholder = "minecraft:cobblestone")
	public static String blacklistText = "";

	@Text(title = "Disabled Servers", description = "Server hosts or wildcards (*.example.com) where LootBeams auto-disables", category = "Filters", multiline = true, placeholder = "*.hypixel.net")
	public static String disabledServersText = "";

	// ==================== AUDIO & PERFORMANCE ====================
	@Switch(title = "Play Drop Sound", description = "Play a subtle chime when loot lands (cooldown-throttled)", category = "Performance", subcategory = "Audio")
	public static boolean playDropSound = false;

	@Slider(title = "Drop Sound Volume", description = "Volume of the drop chime", category = "Performance", subcategory = "Audio", min = 0.0f, max = 1.0f, step = 0.05f)
	public static float dropSoundVolume = 0.45f;

	@Slider(title = "Drop Sound Pitch", description = "Pitch of the drop chime", category = "Performance", subcategory = "Audio", min = 0.5f, max = 2.0f, step = 0.05f)
	public static float dropSoundPitch = 1.0f;

	@Number(title = "Drop Sound Cooldown (ms)", description = "Minimum milliseconds between drop sounds", category = "Performance", subcategory = "Audio", min = 0.0f, max = 5000.0f)
	public static int dropSoundCooldownMs = 120;

	@Switch(title = "Auto LOD", description = "Automatically reduce visual density near large item piles", category = "Performance", subcategory = "Auto-LOD")
	public static boolean autoLod = true;

	@Number(title = "LOD Particle Threshold", description = "Disable beam particles above this many visible items", category = "Performance", subcategory = "Auto-LOD", min = 10.0f, max = 1000.0f)
	public static int lodParticleThreshold = 100;

	@Number(title = "LOD Nametag Threshold", description = "Disable nametags above this many visible items", category = "Performance", subcategory = "Auto-LOD", min = 20.0f, max = 1000.0f)
	public static int lodNametagThreshold = 150;

	@Number(title = "LOD Glow Threshold", description = "Disable outer glow & ground disc above this many visible items", category = "Performance", subcategory = "Auto-LOD", min = 20.0f, max = 1000.0f)
	public static int lodGlowThreshold = 200;

	@Number(title = "Max Rendered Beams", description = "Hard cap on simultaneous rendered beams per frame", category = "Performance", subcategory = "Auto-LOD", min = 50.0f, max = 2000.0f)
	public static int lodMaxBeams = 350;

	public LootBeamsOneConfig() {
		super("lootbeams-oneconfig.json", "/assets/lootbeams/icon.png", "LootBeams", Category.VISUALS);
		addCallback("presetIndex", LootBeamsOneConfig::onPresetChanged);
		String[] keys = {
				"enabled", "allItems", "onlyRare", "onlyEquipment", "onlyOnGround", "requireLineOfSight",
				"beamRadius", "beamHeight", "beamYOffset", "beamAlpha", "renderDistance",
				"renderGroundGlow", "renderParticles", "despawnPulse", "shaderFriendlyMode",
				"renderNametags", "renderNametagsOnLook", "renderStackCount", "renderRarityLabel", "borders",
				"nametagScale", "nametagYOffset", "nametagTextAlpha", "nametagBackgroundAlpha", "nametagLookSensitivity",
				"renderNameColor", "renderRarityColor", "renderLoreRarity", "whiteRarities",
				"colorOverridesText", "customRaritiesText", "loreRaritiesText",
				"whitelistText", "blacklistText", "disabledServersText",
				"playDropSound", "dropSoundVolume", "dropSoundPitch", "dropSoundCooldownMs",
				"autoLod", "lodParticleThreshold", "lodNametagThreshold", "lodGlowThreshold", "lodMaxBeams"
		};
		for (String k : keys) {
			addCallback(k, LootBeamsOneConfig::syncToModConfig);
		}
	}

	public static void init() {
		INSTANCE.preload();
		syncFromModConfig();
		INSTANCE.save();
	}

	private static void onPresetChanged() {
		if (syncing) return;
		if (presetIndex > 0 && presetIndex <= LootBeamConfigData.Preset.values().length) {
			LootBeamConfigData.Preset preset = LootBeamConfigData.Preset.values()[presetIndex - 1];
			ConfigManager.getData().applyPreset(preset);
			ConfigManager.save();
			syncFromModConfig();
			INSTANCE.save();
		}
	}

	public static void syncFromModConfigAndSave() {
		syncFromModConfig();
		INSTANCE.save();
	}

	public static void syncFromModConfig() {
		syncing = true;
		try {
			LootBeamConfigData d = ConfigManager.getData();
			enabled = d.enabled;
			allItems = d.all_items;
			onlyRare = d.only_rare;
			onlyEquipment = d.only_equipment;
			onlyOnGround = d.only_on_ground;
			requireLineOfSight = d.require_line_of_sight;

			beamRadius = (float) d.beam_radius;
			beamHeight = (float) d.beam_height;
			beamYOffset = (float) d.beam_y_offset;
			beamAlpha = (float) d.beam_alpha;
			renderDistance = (float) d.render_distance;
			renderGroundGlow = d.render_ground_glow;
			renderParticles = d.render_particles;
			despawnPulse = d.despawn_pulse;
			shaderFriendlyMode = d.shader_friendly_mode;

			renderNametags = d.render_nametags;
			renderNametagsOnLook = d.render_nametags_onlook;
			renderStackCount = d.render_stackcount;
			renderRarityLabel = d.render_rarity_label;
			borders = d.borders;
			nametagScale = (float) d.nametag_scale;
			nametagYOffset = (float) d.nametag_y_offset;
			nametagTextAlpha = (float) d.nametag_text_alpha;
			nametagBackgroundAlpha = (float) d.nametag_background_alpha;
			nametagLookSensitivity = (float) d.nametag_look_sensitivity;

			renderNameColor = d.render_name_color;
			renderRarityColor = d.render_rarity_color;
			renderLoreRarity = d.render_lore_rarity;
			whiteRarities = d.white_rarities;
			colorOverridesText = ConfigManager.joinList(d.color_overrides);
			customRaritiesText = ConfigManager.joinList(d.custom_rarities);
			loreRaritiesText = ConfigManager.joinList(d.lore_rarities);

			whitelistText = ConfigManager.joinList(d.whitelist);
			blacklistText = ConfigManager.joinList(d.blacklist);
			disabledServersText = ConfigManager.joinList(d.disabled_servers);

			playDropSound = d.play_drop_sound;
			dropSoundVolume = (float) d.drop_sound_volume;
			dropSoundPitch = (float) d.drop_sound_pitch;
			dropSoundCooldownMs = (int) d.drop_sound_cooldown_ms;
			autoLod = d.auto_lod;
			lodParticleThreshold = d.lod_particle_threshold;
			lodNametagThreshold = d.lod_nametag_threshold;
			lodGlowThreshold = d.lod_glow_threshold;
			lodMaxBeams = d.lod_max_beams;
		} finally {
			syncing = false;
		}
	}

	public static void syncToModConfig() {
		if (syncing) return;
		LootBeamConfigData d = ConfigManager.getData();
		d.enabled = enabled;
		d.all_items = allItems;
		d.only_rare = onlyRare;
		d.only_equipment = onlyEquipment;
		d.only_on_ground = onlyOnGround;
		d.require_line_of_sight = requireLineOfSight;

		d.beam_radius = beamRadius;
		d.beam_height = beamHeight;
		d.beam_y_offset = beamYOffset;
		d.beam_alpha = beamAlpha;
		d.render_distance = renderDistance;
		d.render_ground_glow = renderGroundGlow;
		d.render_particles = renderParticles;
		d.despawn_pulse = despawnPulse;
		d.shader_friendly_mode = shaderFriendlyMode;

		d.render_nametags = renderNametags;
		d.render_nametags_onlook = renderNametagsOnLook;
		d.render_stackcount = renderStackCount;
		d.render_rarity_label = renderRarityLabel;
		d.borders = borders;
		d.nametag_scale = nametagScale;
		d.nametag_y_offset = nametagYOffset;
		d.nametag_text_alpha = nametagTextAlpha;
		d.nametag_background_alpha = nametagBackgroundAlpha;
		d.nametag_look_sensitivity = nametagLookSensitivity;

		d.render_name_color = renderNameColor;
		d.render_rarity_color = renderRarityColor;
		d.render_lore_rarity = renderLoreRarity;
		d.white_rarities = whiteRarities;
		d.color_overrides = ConfigManager.parseList(colorOverridesText);
		d.custom_rarities = ConfigManager.parseList(customRaritiesText);
		d.lore_rarities = ConfigManager.parseList(loreRaritiesText);

		d.whitelist = ConfigManager.parseList(whitelistText);
		d.blacklist = ConfigManager.parseList(blacklistText);
		d.disabled_servers = ConfigManager.parseList(disabledServersText);

		d.play_drop_sound = playDropSound;
		d.drop_sound_volume = dropSoundVolume;
		d.drop_sound_pitch = dropSoundPitch;
		d.drop_sound_cooldown_ms = Math.max(0L, (long) dropSoundCooldownMs);
		d.auto_lod = autoLod;
		d.lod_particle_threshold = lodParticleThreshold;
		d.lod_nametag_threshold = lodNametagThreshold;
		d.lod_glow_threshold = lodGlowThreshold;
		d.lod_max_beams = lodMaxBeams;

		presetIndex = 0;
		ConfigManager.save();
	}
}
