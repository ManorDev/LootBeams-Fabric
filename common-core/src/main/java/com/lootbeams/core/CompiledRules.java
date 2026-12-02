package com.lootbeams.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Pre-compiled lookup structures for whitelist, blacklist, color overrides,
 * custom rarities, lore rarities, and disabled server hosts.
 * Eliminates per-frame String.split and regex compilation in render hot paths.
 */
public final class CompiledRules {
	public static final class FilterSet {
		private final Set<String> exactIds = new HashSet<String>();
		private final Set<String> namespaces = new HashSet<String>();
		private final Set<String> tagIds = new HashSet<String>();
		private final List<Pattern> namePatterns = new ArrayList<Pattern>();

		public boolean isEmpty() {
			return exactIds.isEmpty() && namespaces.isEmpty() && tagIds.isEmpty() && namePatterns.isEmpty();
		}

		public boolean matches(String itemId, String namespace, Collection<String> itemTags, String strippedDisplayName) {
			if (isEmpty()) return false;
			if (itemId != null && exactIds.contains(itemId)) return true;
			if (namespace != null && namespaces.contains(namespace)) return true;
			if (itemTags != null && !tagIds.isEmpty()) {
				for (String tag : itemTags) {
					if (tagIds.contains(tag)) return true;
				}
			}
			if (strippedDisplayName != null && !namePatterns.isEmpty()) {
				for (Pattern p : namePatterns) {
					if (p.matcher(strippedDisplayName).find()) return true;
				}
			}
			return false;
		}
	}

	public static final class ColorRuleSet {
		private final Map<String, Integer> exactIdColors = new HashMap<String, Integer>();
		private final Map<String, Integer> namespaceColors = new HashMap<String, Integer>();
		private final Map<String, Integer> tagColors = new HashMap<String, Integer>();
		private final List<PatternColor> regexColors = new ArrayList<PatternColor>();

		public Integer resolve(String itemId, String namespace, Collection<String> itemTags, String strippedDisplayName) {
			if (itemId != null) {
				Integer c = exactIdColors.get(itemId);
				if (c != null) return c;
			}
			if (namespace != null) {
				Integer c = namespaceColors.get(namespace);
				if (c != null) return c;
			}
			if (itemTags != null && !tagColors.isEmpty()) {
				for (String tag : tagIdsOrKeys(tagColors.keySet(), itemTags)) {
					Integer c = tagColors.get(tag);
					if (c != null) return c;
				}
			}
			if (strippedDisplayName != null && !regexColors.isEmpty()) {
				for (PatternColor pc : regexColors) {
					if (pc.pattern.matcher(strippedDisplayName).find()) {
						return pc.rgb;
					}
				}
			}
			return null;
		}

		private static List<String> tagIdsOrKeys(Set<String> keys, Collection<String> itemTags) {
			List<String> matched = new ArrayList<String>(1);
			for (String t : itemTags) {
				if (keys.contains(t)) {
					matched.add(t);
				}
			}
			return matched;
		}
	}

	public static final class PatternColor {
		public final Pattern pattern;
		public final int rgb;

		public PatternColor(Pattern pattern, int rgb) {
			this.pattern = pattern;
			this.rgb = rgb;
		}
	}

	private final FilterSet whitelist;
	private final FilterSet blacklist;
	private final ColorRuleSet colorOverrides;
	private final ColorRuleSet customRarities;
	private final List<PatternColor> loreRarities;
	private final Set<String> exactDisabledServers;
	private final List<String> wildcardDisabledServers;

	private CompiledRules(
			FilterSet whitelist,
			FilterSet blacklist,
			ColorRuleSet colorOverrides,
			ColorRuleSet customRarities,
			List<PatternColor> loreRarities,
			Set<String> exactDisabledServers,
			List<String> wildcardDisabledServers
	) {
		this.whitelist = whitelist;
		this.blacklist = blacklist;
		this.colorOverrides = colorOverrides;
		this.customRarities = customRarities;
		this.loreRarities = loreRarities;
		this.exactDisabledServers = exactDisabledServers;
		this.wildcardDisabledServers = wildcardDisabledServers;
	}

	public FilterSet getWhitelist() {
		return whitelist;
	}

	public FilterSet getBlacklist() {
		return blacklist;
	}

	public ColorRuleSet getColorOverrides() {
		return colorOverrides;
	}

	public ColorRuleSet getCustomRarities() {
		return customRarities;
	}

	public List<PatternColor> getLoreRarities() {
		return loreRarities;
	}

	public boolean isServerDisabled(String host) {
		if (host == null || host.isEmpty()) return false;
		String normalized = host.trim().toLowerCase(Locale.ROOT);
		int portIdx = normalized.indexOf(':');
		if (portIdx > 0) {
			normalized = normalized.substring(0, portIdx);
		}
		if (exactDisabledServers.contains(normalized)) {
			return true;
		}
		for (String suffix : wildcardDisabledServers) {
			if (normalized.endsWith(suffix) || normalized.equals(suffix.substring(1))) {
				return true;
			}
		}
		return false;
	}

	public static CompiledRules compile(LootBeamConfigData data) {
		FilterSet wl = compileFilterSet(data.whitelist);
		FilterSet bl = compileFilterSet(data.blacklist);
		ColorRuleSet overrides = compileColorRules(data.color_overrides);
		ColorRuleSet customRarities = compileColorRules(data.custom_rarities);
		List<PatternColor> loreRules = compileLoreRules(data.lore_rarities);

		Set<String> exactServers = new HashSet<String>();
		List<String> wildcardServers = new ArrayList<String>();
		if (data.disabled_servers != null) {
			for (String raw : data.disabled_servers) {
				if (raw == null) continue;
				String trimmed = raw.trim().toLowerCase(Locale.ROOT);
				if (trimmed.isEmpty()) continue;
				if (trimmed.startsWith("*.")) {
					wildcardServers.add(trimmed.substring(1)); // keep leading dot ".example.com"
				} else {
					exactServers.add(trimmed);
				}
			}
		}

		return new CompiledRules(wl, bl, overrides, customRarities, Collections.unmodifiableList(loreRules), exactServers, wildcardServers);
	}

	private static FilterSet compileFilterSet(List<String> entries) {
		FilterSet fs = new FilterSet();
		if (entries == null) return fs;
		for (String raw : entries) {
			if (raw == null) continue;
			String entry = raw.trim();
			if (entry.isEmpty()) continue;
			if (entry.startsWith("#")) {
				fs.tagIds.add(entry.substring(1));
			} else if (entry.startsWith("regex:")) {
				try {
					fs.namePatterns.add(Pattern.compile(entry.substring(6), Pattern.CASE_INSENSITIVE));
				} catch (Exception ignored) {}
			} else if (!entry.contains(":")) {
				fs.namespaces.add(entry);
			} else {
				fs.exactIds.add(entry);
			}
		}
		return fs;
	}

	private static ColorRuleSet compileColorRules(List<String> entries) {
		ColorRuleSet crs = new ColorRuleSet();
		if (entries == null) return crs;
		for (String raw : entries) {
			if (raw == null) continue;
			String entry = raw.trim();
			if (entry.isEmpty()) continue;
			int eq = entry.indexOf('=');
			if (eq <= 0 || eq >= entry.length() - 1) continue;
			String key = entry.substring(0, eq).trim();
			String val = entry.substring(eq + 1).trim();
			Integer rgb = parseHexRgb(val);
			if (rgb == null) continue;

			if (key.startsWith("#")) {
				crs.tagColors.put(key.substring(1), rgb);
			} else if (key.startsWith("regex:")) {
				try {
					crs.regexColors.add(new PatternColor(Pattern.compile(key.substring(6), Pattern.CASE_INSENSITIVE), rgb));
				} catch (Exception ignored) {}
			} else if (!key.contains(":")) {
				crs.namespaceColors.put(key, rgb);
			} else {
				crs.exactIdColors.put(key, rgb);
			}
		}
		return crs;
	}

	private static List<PatternColor> compileLoreRules(List<String> entries) {
		List<PatternColor> list = new ArrayList<PatternColor>();
		if (entries != null) {
			for (String raw : entries) {
				if (raw == null) continue;
				int eq = raw.indexOf('=');
				if (eq <= 0 || eq >= raw.length() - 1) continue;
				String patternStr = raw.substring(0, eq).trim();
				Integer rgb = parseHexRgb(raw.substring(eq + 1).trim());
				if (rgb == null) continue;
				try {
					list.add(new PatternColor(Pattern.compile(patternStr, Pattern.CASE_INSENSITIVE), rgb));
				} catch (Exception ignored) {}
			}
		}
		return list;
	}

	public static Integer parseHexRgb(String hex) {
		if (hex == null) return null;
		String s = hex.trim();
		if (s.isEmpty()) return null;
		if (s.startsWith("#")) {
			s = s.substring(1);
		} else if (s.startsWith("0x") || s.startsWith("0X")) {
			s = s.substring(2);
		}
		if (s.length() != 6) return null;
		try {
			return Integer.parseInt(s, 16) & 0xFFFFFF;
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
