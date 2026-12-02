package com.lootbeams;

import com.lootbeams.core.AudioThrottler;
import com.lootbeams.core.AutoLodState;
import com.lootbeams.core.ColorResolver;
import com.lootbeams.core.CompiledRules;
import com.lootbeams.core.ConfigManager;
import com.lootbeams.core.EffectiveConfig;
import com.lootbeams.core.LootBeamConfigData;
import com.lootbeams.core.RenderCache;
import com.lootbeams.core.api.LootBeamsApi;
import com.lootbeams.util.LootBeamRenderData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class LootBeamRenderer {

	private static final Identifier LOOT_BEAM_TEXTURE = Identifier.fromNamespaceAndPath(LootBeamsClient.MODID, "textures/entity/loot_beam.png");
	private static final SoundEvent DROP_SOUND = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(LootBeamsClient.MODID, "drop"));

	private static final RenderCache CACHE = new RenderCache();
	private static final AudioThrottler AUDIO_THROTTLER = new AudioThrottler();
	private static final AutoLodState LOD_STATE = new AutoLodState();
	private static final Map<Integer, Boolean> GROUND_STATE = new HashMap<>();

	public static void clearRuntimeState() {
		CACHE.clear();
		AUDIO_THROTTLER.reset();
		GROUND_STATE.clear();
	}

	public static void evictStaleCache(long worldTime) {
		CACHE.evictStale(worldTime);
		if (GROUND_STATE.size() > 2048) {
			GROUND_STATE.clear();
		}
	}

	public static LootBeamRenderData extractRenderData(ItemEntity item, float pticks) {
		if (item == null) return null;
		LootBeamConfigData cfg = ConfigManager.getData();
		CompiledRules rules = ConfigManager.getCompiledRules();
		if (!EffectiveConfig.isEnabled(cfg, rules)) return null;

		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) return null;

		double maxDist = EffectiveConfig.getRenderDistance(cfg);
		double distSq = player.distanceToSqr(item);
		if (distSq > maxDist * maxDist) {
			return null;
		}

		long worldtime = item.level().getGameTime();
		boolean isOnGround = item.onGround();
		Boolean prevGround = GROUND_STATE.put(item.getId(), isOnGround);
		if (prevGround != null && !prevGround && isOnGround && EffectiveConfig.allowSounds(cfg)) {
			if (AUDIO_THROTTLER.tryAcquire(System.currentTimeMillis(), worldtime, cfg.drop_sound_cooldown_ms)) {
				item.level().playLocalSound(
						item.getX(), item.getY(), item.getZ(),
						DROP_SOUND,
						SoundSource.AMBIENT,
						(float) cfg.drop_sound_volume,
						(float) cfg.drop_sound_pitch,
						false
				);
			}
		}

		if (cfg.only_on_ground && !isOnGround) {
			return null;
		}

		LOD_STATE.beginItem(worldtime);
		AutoLodState.Tier lod = LOD_STATE.evaluateTier(cfg);
		if (lod == AutoLodState.Tier.CAPPED) {
			return null;
		}

		ItemStack stack = item.getItem();
		if (stack.isEmpty()) return null;

		int fingerprint = System.identityHashCode(stack.getItem()) * 31 + stack.getComponents().hashCode();
		RenderCache.Entry cached = CACHE.getIfValid(item.getId(), fingerprint, stack.getCount(), ConfigManager.getGeneration(), worldtime);
		if (cached == null) {
			String strippedName = StringUtil.stripColor(stack.getHoverName().getString());
			boolean shouldRender = evaluateShouldRender(cfg, rules, stack, strippedName);
			int rgb = shouldRender ? resolveItemRgb(cfg, rules, stack, strippedName) : ColorResolver.WHITE_RGB;
			if (shouldRender && !cfg.white_rarities && cfg.only_rare && rgb == ColorResolver.WHITE_RGB && stack.getRarity() == Rarity.COMMON) {
				shouldRender = false;
			}
			String label = cfg.render_stackcount && stack.getCount() > 1 ? strippedName + " x" + stack.getCount() : strippedName;
			if (cfg.render_rarity_label && stack.getRarity() != Rarity.COMMON) {
				label = label + " [" + stack.getRarity().name() + "]";
			}
			cached = CACHE.put(item.getId(), fingerprint, stack.getCount(), ConfigManager.getGeneration(), shouldRender, rgb, label, worldtime);
		}

		if (!cached.shouldRender) return null;

		if (EffectiveConfig.isLineOfSightRequired(cfg)) {
			if (worldtime - cached.lastLosTick >= 5L) {
				cached.lastLosTick = worldtime;
				Vec3 start = player.getEyePosition();
				Vec3 end = new Vec3(item.getX(), item.getY() + 0.35D, item.getZ());
				HitResult hit = item.level().clip(new ClipContext(start, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
				cached.lastLosVisible = hit.getType() == HitResult.Type.MISS;
			}
			if (!cached.lastLosVisible) return null;
		}

		int rgbColor = cached.argbColor;
		float beamHeight = (float) EffectiveConfig.getBeamHeight(cfg);
		boolean renderNametag = EffectiveConfig.allowNametags(cfg)
				&& lod.ordinal() < AutoLodState.Tier.NO_NAMETAGS.ordinal()
				&& (player.isCrouching() || (cfg.render_nametags_onlook && isLookingAt(player, item, cfg.nametag_look_sensitivity)));

		LootBeamsApi.RenderEvent event = LootBeamsApi.fireRenderEvent(
				BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
				stack.getCount(),
				rgbColor,
				beamHeight,
				renderNametag
		);
		if (event != null) {
			if (event.cancelled) return null;
			rgbColor = event.rgbColor;
			beamHeight = event.beamHeight;
			renderNametag = event.renderNametag;
		}

		float beamAlpha = (float) cfg.beam_alpha;
		if (distSq < 1.0D) {
			beamAlpha *= Math.max(0.25f, (float) Math.sqrt(distSq));
		}
		float animTime = (float) Math.floorMod(worldtime, 40L) + pticks;
		if (cfg.despawn_pulse && item.getAge() >= 5400) {
			beamAlpha *= 0.55F + 0.45F * Mth.sin(animTime * 0.4F);
		}

		if (EffectiveConfig.allowParticles(cfg) && lod == AutoLodState.Tier.FULL && item.level().getRandom().nextInt(14) == 0) {
			item.level().addParticle(
					new DustParticleOptions(rgbColor & 0xFFFFFF, 0.7F),
					item.getX() + (item.level().getRandom().nextDouble() - 0.5D) * 0.3D,
					item.getY() + 0.35D,
					item.getZ() + (item.level().getRandom().nextDouble() - 0.5D) * 0.3D,
					0.0D, 0.03D, 0.0D
			);
		}

		float beamRadius = 0.05f * (float) cfg.beam_radius;
		float glowRadius = beamRadius + (beamRadius * 0.2f);
		return new LootBeamRenderData(
				true,
				rgbColor,
				beamAlpha,
				beamRadius,
				glowRadius,
				beamHeight,
				(float) cfg.beam_y_offset,
				animTime,
				lod.ordinal() < AutoLodState.Tier.NO_GLOW.ordinal(),
				cfg.render_ground_glow && lod.ordinal() < AutoLodState.Tier.NO_GLOW.ordinal(),
				cfg.shader_friendly_mode,
				renderNametag,
				cached.displayName,
				cfg.nametag_y_offset,
				(float) cfg.nametag_scale,
				(float) cfg.nametag_text_alpha,
				(float) cfg.nametag_background_alpha,
				cfg.borders,
				distSq
		);
	}

	public static void renderLootBeam(PoseStack poseStack, SubmitNodeCollector queue, CameraRenderState camera, LootBeamRenderData data) {
		renderSegmentedBeam(
				poseStack, queue,
				data.rgbColor, data.beamAlpha, data.animTime,
				data.yOffset, data.beamRadius, data.glowRadius, data.beamHeight,
				data.drawOuterGlow, data.drawGroundGlow, data.shaderFriendly
		);
		if (data.renderNametag) {
			Vec3 pos = new Vec3(0.0D, Math.min(1.0D, data.distSq * 0.025D) + data.nametagYOffset, 0.0D);
			Component textComponent = Component.literal(data.displayName).withStyle(Style.EMPTY.withColor(data.rgbColor & 0xFFFFFF));
			queue.submitNameTag(poseStack, pos, 0, textComponent, !data.borders, 15728880, data.distSq, camera);
		}
	}

	private static boolean evaluateShouldRender(LootBeamConfigData cfg, CompiledRules rules, ItemStack stack, String strippedName) {
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		List<String> tags = new ArrayList<>();
		for (TagKey<Item> tag : stack.tags().toList()) {
			tags.add(tag.location().toString());
		}
		if (rules.getBlacklist().matches(id.toString(), id.getNamespace(), tags, strippedName)) {
			return false;
		}
		if (cfg.all_items) {
			return true;
		}
		if (cfg.only_equipment) {
			if (stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(ItemTags.PICKAXES)
					|| stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES)
					|| stack.is(ItemTags.ARMOR_ENCHANTABLE) || stack.is(ItemTags.BOW_ENCHANTABLE)
					|| stack.is(ItemTags.CROSSBOW_ENCHANTABLE) || stack.is(ItemTags.EQUIPPABLE_ENCHANTABLE)
					|| stack.is(ItemTags.TRIDENT_ENCHANTABLE) || stack.is(ItemTags.MACE_ENCHANTABLE)
					|| stack.has(DataComponents.TOOL)) {
				return true;
			}
		}
		if (cfg.only_rare && stack.getRarity() != Rarity.COMMON) {
			return true;
		}
		return rules.getWhitelist().matches(id.toString(), id.getNamespace(), tags, strippedName);
	}

	private static int resolveItemRgb(LootBeamConfigData cfg, CompiledRules rules, ItemStack stack, String strippedName) {
		if (LootBeamsClient.CRASH_BLACKLIST.contains(stack.getItem())) {
			return ColorResolver.WHITE_RGB;
		}
		try {
			Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
			List<String> tags = new ArrayList<>();
			for (TagKey<Item> tag : stack.tags().toList()) {
				tags.add(tag.location().toString());
			}

			String nbtHex = null;
			CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
			if (customData != null && !customData.isEmpty()) {
				nbtHex = customData.copyTag().getString("lootbeams.color").orElse(null);
			}

			int potionRgb = ColorResolver.NO_COLOR;
			PotionContents potionContents = stack.get(DataComponents.POTION_CONTENTS);
			if (potionContents != null) {
				int pc = potionContents.getColor();
				if (pc != -1) potionRgb = pc;
			}

			int dyedRgb = ColorResolver.NO_COLOR;
			DyedItemColor dyedColor = stack.get(DataComponents.DYED_COLOR);
			if (dyedColor != null) {
				dyedRgb = dyedColor.rgb();
			}

			int nameRgb = getRawColorRgb(stack.getHoverName());
			int rarityRgb = ColorResolver.NO_COLOR;
			var formatting = stack.getRarity().color();
			if (formatting != null) {
				TextColor tc = TextColor.fromLegacyFormat(formatting);
				if (tc != null) rarityRgb = tc.getValue();
			}

			List<String> loreLines = null;
			ItemLore lore = stack.get(DataComponents.LORE);
			if (lore != null && !lore.lines().isEmpty()) {
				loreLines = new ArrayList<>(lore.lines().size());
				for (Component c : lore.lines()) {
					loreLines.add(c.getString());
				}
			}

			return ColorResolver.resolveRgb(
					cfg, rules,
					id.toString(), id.getNamespace(), id.getPath(),
					tags, strippedName, nbtHex,
					potionRgb, dyedRgb, nameRgb, rarityRgb,
					stack.getRarity() == Rarity.COMMON, loreLines
			);
		} catch (Exception e) {
			if (LootBeamsClient.CRASH_BLACKLIST.size() < 256) {
				LootBeamsClient.CRASH_BLACKLIST.add(stack.getItem());
			}
			return ColorResolver.WHITE_RGB;
		}
	}

	private static int toArgb(int a, int rgb) {
		return ((a & 0xFF) << 24) | (rgb & 0xFFFFFF);
	}

	private static void renderSegmentedBeam(
			PoseStack poseStack,
			SubmitNodeCollector queue,
			int rgbColor,
			float finalAlpha,
			float animTime,
			float yOffset,
			float innerRadius,
			float glowRadius,
			float heightScale,
			boolean drawOuterGlow,
			boolean drawGroundGlow,
			boolean shaderFriendly
	) {
		float y0 = 0.5F;
		float y1 = y0 + 0.10F;
		float y2 = y0 + Math.max(0.5F, (float) (1.4D * heightScale));

		int c0 = toArgb(0, rgbColor);
		int c1 = toArgb((int) (finalAlpha * 255), rgbColor);
		int c2 = toArgb((int) (finalAlpha * 255), rgbColor);

		float anim = -animTime;
		float vOffset = Mth.frac(anim * 0.2F - (float) Mth.floor(anim * 0.1F));
		float vBase = -1.0F + vOffset;

		RenderType innerLayer = shaderFriendly ? RenderTypes.entityTranslucent(LOOT_BEAM_TEXTURE) : RenderTypes.beaconBeam(LOOT_BEAM_TEXTURE, false);
		RenderType glowLayer = shaderFriendly ? RenderTypes.entityTranslucent(LOOT_BEAM_TEXTURE) : RenderTypes.beaconBeam(LOOT_BEAM_TEXTURE, true);

		poseStack.pushPose();
		poseStack.translate(0.0D, yOffset, 0.0D);

		if (drawGroundGlow) {
			float r = glowRadius * 2.2F;
			int gc = toArgb((int) (finalAlpha * 110), rgbColor);
			queue.submitCustomGeometry(poseStack, glowLayer, (pose, builder) -> {
				addVertex(pose, builder, gc, 0.02F, -r, -r, 0.0F, 0.0F);
				addVertex(pose, builder, gc, 0.02F, -r, r, 0.0F, 1.0F);
				addVertex(pose, builder, gc, 0.02F, r, r, 1.0F, 1.0F);
				addVertex(pose, builder, gc, 0.02F, r, -r, 1.0F, 0.0F);
			});
		}

		float innerTexScale = 0.5F / innerRadius;
		poseStack.pushPose();
		poseStack.mulPose(Axis.YP.rotationDegrees(animTime * 2.25F - 45.0F));
		queue.submitCustomGeometry(poseStack, innerLayer, (pose, builder) -> {
			renderBeamPrism(pose, builder, 0.0F, innerRadius, innerRadius, 0.0F, 0.0F, -innerRadius, -innerRadius, 0.0F, y0, y1, c0, c1, vBase, innerTexScale);
			renderBeamPrism(pose, builder, 0.0F, innerRadius, innerRadius, 0.0F, 0.0F, -innerRadius, -innerRadius, 0.0F, y1, y2, c1, c2, vBase, innerTexScale);
		});
		poseStack.popPose();

		if (drawOuterGlow) {
			queue.submitCustomGeometry(poseStack, glowLayer, (pose, builder) -> {
				renderBeamPrism(pose, builder, -glowRadius, -glowRadius, glowRadius, -glowRadius, glowRadius, glowRadius, -glowRadius, glowRadius, y0, y1, c0, c1, vBase, 1.0F);
				renderBeamPrism(pose, builder, -glowRadius, -glowRadius, glowRadius, -glowRadius, glowRadius, glowRadius, -glowRadius, glowRadius, y1, y2, c1, c2, vBase, 1.0F);
			});
		}

		poseStack.popPose();
	}

	private static void renderBeamPrism(
			PoseStack.Pose pose, VertexConsumer builder,
			float x1, float z1, float x2, float z2, float x3, float z3, float x4, float z4,
			float minY, float maxY, int bottomColor, int topColor, float vBase, float texScale
	) {
		float v1 = minY * texScale + vBase;
		float v2 = maxY * texScale + vBase;
		renderQuad(pose, builder, bottomColor, topColor, minY, maxY, x1, z1, x2, z2, 0.0F, 1.0F, v1, v2);
		renderQuad(pose, builder, bottomColor, topColor, minY, maxY, x3, z3, x4, z4, 0.0F, 1.0F, v1, v2);
		renderQuad(pose, builder, bottomColor, topColor, minY, maxY, x2, z2, x3, z3, 0.0F, 1.0F, v1, v2);
		renderQuad(pose, builder, bottomColor, topColor, minY, maxY, x4, z4, x1, z1, 0.0F, 1.0F, v1, v2);
	}

	private static void renderQuad(
			PoseStack.Pose pose, VertexConsumer builder,
			int bottomColor, int topColor, float minY, float maxY,
			float x1, float z1, float x2, float z2, float u1, float u2, float v1, float v2
	) {
		addVertex(pose, builder, topColor, maxY, x1, z1, u2, v2);
		addVertex(pose, builder, bottomColor, minY, x1, z1, u2, v1);
		addVertex(pose, builder, bottomColor, minY, x2, z2, u1, v1);
		addVertex(pose, builder, topColor, maxY, x2, z2, u1, v2);
	}

	private static void addVertex(PoseStack.Pose pose, VertexConsumer builder, int color, float y, float x, float z, float u, float v) {
		builder.addVertex(pose, x, y, z)
				.setColor(color)
				.setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(15728880)
				.setNormal(pose, 0.0F, 1.0F, 0.0F);
	}

	private static int getRawColorRgb(Component text) {
		final int[] found = {ColorResolver.NO_COLOR};
		text.visit((style, string) -> {
			if (found[0] == ColorResolver.NO_COLOR && style.getColor() != null) {
				found[0] = style.getColor().getValue();
				return Optional.of(Boolean.TRUE);
			}
			return Optional.empty();
		}, Style.EMPTY);
		return found[0];
	}

	private static boolean isLookingAt(LocalPlayer player, Entity target, double accuracy) {
		double dx = target.getX() - player.getX();
		double dy = target.getEyeY() - player.getEyeY();
		double dz = target.getZ() - player.getZ();
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (length < 0.0001D) return true;
		Vec3 look = player.getViewVector(1.0F);
		double dot = (look.x * dx + look.y * dy + look.z * dz) / length;
		return dot > 1.0D - accuracy / length && !target.isInvisible();
	}
}
