package com.lootbeams.core;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Pure Java 8 primitive-int RGB/ARGB color resolution cascade.
 * Zero heap allocations in the standard hot path.
 */
public final class ColorResolver {
	public static final int WHITE_RGB = 0xFFFFFF;
	public static final int NO_COLOR = -1;

	private ColorResolver() {}

	public static int resolveRgb(
			LootBeamConfigData config,
			CompiledRules rules,
			String itemId,
			String namespace,
			String itemPath,
			Collection<String> itemTags,
			String strippedName,
			String nbtHexColor,
			int potionRgb,
			int dyedRgb,
			int nameColorRgb,
			int vanillaRarityRgb,
			boolean isCommonRarity,
			List<String> loreLines
	) {
		// 1. Config color overrides (item ID, namespace, #tag, regex)
		Integer override = rules.getColorOverrides().resolve(itemId, namespace, itemTags, strippedName);
		if (override != null) return override;

		// 2. Custom rarities (config-defined item/tag/regex rarity colors)
		Integer customRarity = rules.getCustomRarities().resolve(itemId, namespace, itemTags, strippedName);
		if (customRarity != null) return customRarity;

		// 3. Custom NBT / DataComponent color ("lootbeams.color")
		if (nbtHexColor != null && !nbtHexColor.isEmpty()) {
			Integer nbtRgb = CompiledRules.parseHexRgb(nbtHexColor);
			if (nbtRgb != null) return nbtRgb;
		}

		// 4. Potion liquid color
		if (potionRgb != NO_COLOR) {
			return potionRgb & 0xFFFFFF;
		}

		// 5. Dyed armor color
		if (dyedRgb != NO_COLOR) {
			return dyedRgb & 0xFFFFFF;
		}

		// 6. Custom item display name formatting color
		if (config.render_name_color && nameColorRgb != NO_COLOR && (nameColorRgb & 0xFFFFFF) != WHITE_RGB) {
			return nameColorRgb & 0xFFFFFF;
		}

		// 7. Lore rarity lines (for multiplayer RPG/SkyBlock servers)
		if (config.render_lore_rarity && loreLines != null && !loreLines.isEmpty()) {
			int loreRgb = resolveLoreRarityRgb(rules, loreLines);
			if (loreRgb != NO_COLOR) {
				return loreRgb;
			}
		}

		// 8. Vanilla non-common rarity tier
		if (config.render_rarity_color && !isCommonRarity && vanillaRarityRgb != NO_COLOR) {
			return vanillaRarityRgb & 0xFFFFFF;
		}

		// 9. Material keyword matching
		if (itemPath != null) {
			int matRgb = getMaterialColorRgb(itemPath);
			if (matRgb != WHITE_RGB) {
				return matRgb;
			}
		}

		return WHITE_RGB;
	}

	public static int resolveLoreRarityRgb(CompiledRules rules, List<String> loreLines) {
		List<CompiledRules.PatternColor> customLore = rules.getLoreRarities();
		for (int i = loreLines.size() - 1; i >= 0; i--) {
			String rawLine = loreLines.get(i);
			if (rawLine == null || rawLine.isEmpty()) continue;
			String stripped = stripSectionCodes(rawLine).trim();
			if (stripped.isEmpty()) continue;

			for (CompiledRules.PatternColor pc : customLore) {
				if (pc.pattern.matcher(stripped).find()) {
					return pc.rgb;
				}
			}

			String upper = stripped.toUpperCase(Locale.ROOT);
			int legacyCodeColor = extractFirstSectionColorRgb(rawLine);
			if (upper.contains("MYTHIC") || upper.contains("DIVINE") || upper.contains("SPECIAL")) {
				return legacyCodeColor != NO_COLOR ? legacyCodeColor : 0xFF55FF;
			}
			if (upper.contains("LEGENDARY")) {
				return legacyCodeColor != NO_COLOR ? legacyCodeColor : 0xFFAA00;
			}
			if (upper.contains("EPIC")) {
				return legacyCodeColor != NO_COLOR ? legacyCodeColor : 0xAA00AA;
			}
			if (upper.contains("RARE")) {
				return legacyCodeColor != NO_COLOR ? legacyCodeColor : 0x5555FF;
			}
			if (upper.contains("UNCOMMON")) {
				return legacyCodeColor != NO_COLOR ? legacyCodeColor : 0x55FF55;
			}
		}
		return NO_COLOR;
	}

	public static int getMaterialColorRgb(String path) {
		if (path.contains("netherite")) return 0x655E65;
		if (path.contains("diamond")) return 0x4AEDD9;
		if (path.contains("emerald")) return 0x17DD62;
		if (path.contains("gold") || path.contains("gilded")) return 0xFDF55F;
		if (path.contains("copper")) return 0xE77C56;
		if (path.contains("amethyst")) return 0xC78BFA;
		if (path.contains("redstone")) return 0xFF2200;
		if (path.contains("lapis")) return 0x254FC7;
		if (path.contains("iron")) return 0xD8D8D8;
		if (path.contains("ender_pearl") || path.contains("eye_of_ender")) return 0x1B8272;
		if (path.contains("echo_shard") || path.contains("sculk")) return 0x056B7A;
		if (path.contains("blaze")) return 0xFFAA00;
		if (path.contains("slime")) return 0x7AC764;
		if (path.contains("prismarine")) return 0x5B9C8E;
		if (path.contains("glowstone")) return 0xFFBC5E;
		if (path.contains("quartz")) return 0xEAE5DE;
		if (path.contains("coal") || path.contains("charcoal")) return 0x383838;
		if (path.contains("totem")) return 0xE2B024;
		if (path.contains("apple")) return 0xE82323;
		return WHITE_RGB;
	}

	/**
	 * Extracts the first Minecraft section-code color (§0-§f) from a legacy formatted string.
	 */
	public static int extractFirstSectionColorRgb(String text) {
		if (text == null || text.isEmpty()) return NO_COLOR;
		for (int i = 0; i < text.length() - 1; i++) {
			if (text.charAt(i) == '\u00A7') {
				char code = Character.toLowerCase(text.charAt(i + 1));
				int rgb = legacyCodeToRgb(code);
				if (rgb != NO_COLOR) {
					return rgb;
				}
			}
		}
		return NO_COLOR;
	}

	public static String stripSectionCodes(String text) {
		if (text == null || text.indexOf('\u00A7') < 0) return text;
		StringBuilder sb = new StringBuilder(text.length());
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c == '\u00A7' && i + 1 < text.length()) {
				i++;
				continue;
			}
			sb.append(c);
		}
		return sb.toString();
	}

	public static int legacyCodeToRgb(char code) {
		switch (code) {
			case '0': return 0x000000;
			case '1': return 0x0000AA;
			case '2': return 0x00AA00;
			case '3': return 0x00AAAA;
			case '4': return 0xAA0000;
			case '5': return 0xAA00AA;
			case '6': return 0xFFAA00;
			case '7': return 0xAAAAAA;
			case '8': return 0x555555;
			case '9': return 0x5555FF;
			case 'a': return 0x55FF55;
			case 'b': return 0x55FFFF;
			case 'c': return 0xFF5555;
			case 'd': return 0xFF55FF;
			case 'e': return 0xFFFF55;
			case 'f': return 0xFFFFFF;
			default: return NO_COLOR;
		}
	}
}
