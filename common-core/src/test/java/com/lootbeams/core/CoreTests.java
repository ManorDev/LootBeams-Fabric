package com.lootbeams.core;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

public class CoreTests {

	@AfterEach
	void cleanup() {
		EffectiveConfig.clearAllServerOverrides();
	}

	@Test
	void testColorResolutionPrecedence() {
		LootBeamConfigData cfg = new LootBeamConfigData();
		cfg.color_overrides.add("minecraft:diamond=#112233");
		cfg.custom_rarities.add("#c:gems=#445566");
		CompiledRules rules = CompiledRules.compile(cfg);

		int c1 = ColorResolver.resolveRgb(cfg, rules, "minecraft:diamond", "minecraft", "diamond",
				Collections.singletonList("c:gems"), "Diamond", "#778899", 0x111111, 0x222222, 0x333333, 0x444444, false, null);
		assertEquals(0x112233, c1);

		int c2 = ColorResolver.resolveRgb(cfg, rules, "minecraft:emerald", "minecraft", "emerald",
				Collections.singletonList("c:gems"), "Emerald", "#778899", -1, -1, -1, -1, true, null);
		assertEquals(0x445566, c2);

		int c3 = ColorResolver.resolveRgb(cfg, rules, "minecraft:stick", "minecraft", "stick",
				Collections.<String>emptyList(), "Stick", "#ABCDEF", -1, -1, -1, -1, true, null);
		assertEquals(0xABCDEF, c3);

		int cLore = ColorResolver.resolveRgb(cfg, rules, "minecraft:iron_sword", "minecraft", "iron_sword",
				Collections.<String>emptyList(), "Hyperion", null, -1, -1, -1, -1, true,
				Arrays.asList("\u00A77Damage: +260", "\u00A76\u00A7lLEGENDARY DUNGEON SWORD"));
		assertEquals(0xFFAA00, cLore);
	}

	@Test
	void testCompiledFilterTagsAndRegex() {
		LootBeamConfigData cfg = new LootBeamConfigData();
		cfg.whitelist.add("#minecraft:swords");
		cfg.blacklist.add("regex:cobble.*");
		CompiledRules rules = CompiledRules.compile(cfg);

		assertTrue(rules.getWhitelist().matches("minecraft:diamond_sword", "minecraft",
				Collections.singletonList("minecraft:swords"), "Diamond Sword"));
		assertTrue(rules.getBlacklist().matches("minecraft:cobblestone", "minecraft",
				Collections.<String>emptyList(), "Cobblestone"));
		assertFalse(rules.getBlacklist().matches("minecraft:diamond", "minecraft",
				Collections.<String>emptyList(), "Diamond"));
	}

	@Test
	void testEffectiveConfigClampingAndDisconnectReset() {
		LootBeamConfigData cfg = new LootBeamConfigData();
		cfg.enabled = true;
		cfg.render_distance = 32.0D;
		cfg.beam_height = 2.0D;
		cfg.require_line_of_sight = false;
		cfg.render_nametags = true;

		ServerRuleOverride override = ServerRuleOverride.fromJson(
				"{\"version\":1,\"disabled\":false,\"maxRenderDistance\":12.0,\"maxBeamHeight\":1.1,\"requireLineOfSight\":true,\"allowNametags\":false,\"reason\":\"PvP Arena\"}"
		);
		assertNotNull(override);
		EffectiveConfig.putOverride("packet:server_rules", override);

		CompiledRules rules = CompiledRules.compile(cfg);
		assertTrue(EffectiveConfig.isEnabled(cfg, rules));
		assertEquals(12.0D, EffectiveConfig.getRenderDistance(cfg), 0.001D);
		assertEquals(1.1D, EffectiveConfig.getBeamHeight(cfg), 0.001D);
		assertTrue(EffectiveConfig.isLineOfSightRequired(cfg));
		assertFalse(EffectiveConfig.allowNametags(cfg));

		// User config remains untouched
		assertEquals(32.0D, cfg.render_distance, 0.001D);
		assertFalse(cfg.require_line_of_sight);

		EffectiveConfig.clearAllServerOverrides();
		assertEquals(32.0D, EffectiveConfig.getRenderDistance(cfg), 0.001D);
		assertFalse(EffectiveConfig.isLineOfSightRequired(cfg));
		assertTrue(EffectiveConfig.allowNametags(cfg));
	}

	@Test
	void testDisabledServersWildcard() {
		LootBeamConfigData cfg = new LootBeamConfigData();
		cfg.disabled_servers.add("*.hypixel.net");
		CompiledRules rules = CompiledRules.compile(cfg);

		assertTrue(rules.isServerDisabled("mc.hypixel.net:25565"));
		assertTrue(rules.isServerDisabled("hypixel.net"));
		assertFalse(rules.isServerDisabled("play.example.org"));
	}

	@Test
	void testAudioThrottler() {
		AudioThrottler throttler = new AudioThrottler();
		assertTrue(throttler.tryAcquire(1000L, 10L, 100L));
		assertFalse(throttler.tryAcquire(1050L, 10L, 100L)); // cooldown
		assertTrue(throttler.tryAcquire(1120L, 10L, 100L));
		assertFalse(throttler.tryAcquire(1250L, 10L, 100L)); // max 2 per tick
		assertTrue(throttler.tryAcquire(1250L, 11L, 100L)); // new tick
	}

	@Test
	void testRenderCacheInvalidation() {
		RenderCache cache = new RenderCache();
		cache.put(42, 1001, 1, 1, true, 0xFF4AEDD9, "Diamond", 10L);
		assertNotNull(cache.getIfValid(42, 1001, 1, 1, 12L));
		assertNull(cache.getIfValid(42, 1001, 2, 1, 13L)); // count changed
		assertNull(cache.getIfValid(42, 1001, 1, 2, 13L)); // configGen changed
	}
}
