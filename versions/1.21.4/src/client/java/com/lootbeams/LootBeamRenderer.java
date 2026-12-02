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
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;
import net.minecraft.util.StringHelper;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class LootBeamRenderer {

	private static final Identifier LOOT_BEAM_TEXTURE = Identifier.of(LootBeamsClient.MODID, "textures/entity/loot_beam.png");
	private static final SoundEvent DROP_SOUND = SoundEvent.of(Identifier.of(LootBeamsClient.MODID, "drop"));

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

		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity player = client.player;
		if (player == null) return null;

		double maxDist = EffectiveConfig.getRenderDistance(cfg);
		double distSq = player.squaredDistanceTo(item);
		if (distSq > maxDist * maxDist) {
			return null;
		}

		long worldtime = item.getEntityWorld().getTime();
		boolean isOnGround = item.isOnGround();
		Boolean prevGround = GROUND_STATE.put(item.getId(), isOnGround);
		if (prevGround != null && !prevGround && isOnGround && EffectiveConfig.allowSounds(cfg)) {
			if (AUDIO_THROTTLER.tryAcquire(System.currentTimeMillis(), worldtime, cfg.drop_sound_cooldown_ms)) {
				item.getEntityWorld().playSound(
						player,
						item.getX(), item.getY(), item.getZ(),
						DROP_SOUND,
						SoundCategory.AMBIENT,
						(float) cfg.drop_sound_volume,
						(float) cfg.drop_sound_pitch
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

		ItemStack stack = item.getStack();
		if (stack.isEmpty()) return null;

		int fingerprint = System.identityHashCode(stack.getItem()) * 31 + stack.getComponents().hashCode();
		RenderCache.Entry cached = CACHE.getIfValid(item.getId(), fingerprint, stack.getCount(), ConfigManager.getGeneration(), worldtime);
		if (cached == null) {
			String strippedName = StringHelper.stripTextFormat(stack.getName().getString());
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
				Vec3d start = player.getEyePos();
				Vec3d end = new Vec3d(item.getX(), item.getY() + 0.35D, item.getZ());
				HitResult hit = item.getEntityWorld().raycast(new RaycastContext(start, end, RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, player));
				cached.lastLosVisible = hit.getType() == HitResult.Type.MISS;
			}
			if (!cached.lastLosVisible) return null;
		}

		int rgbColor = cached.argbColor;
		float beamHeight = (float) EffectiveConfig.getBeamHeight(cfg);
		boolean renderNametag = EffectiveConfig.allowNametags(cfg)
				&& lod.ordinal() < AutoLodState.Tier.NO_NAMETAGS.ordinal()
				&& (player.isSneaking() || (cfg.render_nametags_onlook && isLookingAt(player, item, cfg.nametag_look_sensitivity)));

		LootBeamsApi.RenderEvent event = LootBeamsApi.fireRenderEvent(
				Registries.ITEM.getId(stack.getItem()).toString(),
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
		if (cfg.despawn_pulse && item.getItemAge() >= 5400) {
			beamAlpha *= 0.55F + 0.45F * MathHelper.sin(animTime * 0.4F);
		}

		if (EffectiveConfig.allowParticles(cfg) && lod == AutoLodState.Tier.FULL && item.getEntityWorld().random.nextInt(14) == 0) {
			item.getEntityWorld().addParticle(
					new DustParticleEffect(rgbColor & 0xFFFFFF, 0.7F),
					item.getX() + (item.getEntityWorld().random.nextDouble() - 0.5D) * 0.3D,
					item.getY() + 0.35D,
					item.getZ() + (item.getEntityWorld().random.nextDouble() - 0.5D) * 0.3D,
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

	public static void renderLootBeam(MatrixStack matrixStack, VertexConsumerProvider buffer, LootBeamRenderData data) {
		renderSegmentedBeam(
				matrixStack, buffer,
				data.rgbColor, data.beamAlpha, data.animTime,
				data.yOffset, data.beamRadius, data.glowRadius, data.beamHeight,
				data.drawOuterGlow, data.drawGroundGlow, data.shaderFriendly
		);
		if (data.renderNametag) {
			renderNameTag(matrixStack, buffer, data);
		}
	}

	private static boolean evaluateShouldRender(LootBeamConfigData cfg, CompiledRules rules, ItemStack stack, String strippedName) {
		Identifier id = Registries.ITEM.getId(stack.getItem());
		List<String> tags = new ArrayList<>();
		for (TagKey<Item> tag : stack.streamTags().toList()) {
			tags.add(tag.id().toString());
		}
		if (rules.getBlacklist().matches(id.toString(), id.getNamespace(), tags, strippedName)) {
			return false;
		}
		if (cfg.all_items) {
			return true;
		}
		if (cfg.only_equipment) {
			if (stack.isIn(ItemTags.SWORDS) || stack.isIn(ItemTags.AXES) || stack.isIn(ItemTags.PICKAXES)
					|| stack.isIn(ItemTags.SHOVELS) || stack.isIn(ItemTags.HOES)
					|| stack.isIn(ItemTags.ARMOR_ENCHANTABLE) || stack.isIn(ItemTags.BOW_ENCHANTABLE)
					|| stack.isIn(ItemTags.CROSSBOW_ENCHANTABLE) || stack.isIn(ItemTags.EQUIPPABLE_ENCHANTABLE)
					|| stack.isIn(ItemTags.TRIDENT_ENCHANTABLE) || stack.isIn(ItemTags.MACE_ENCHANTABLE)
					|| stack.contains(DataComponentTypes.TOOL)) {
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
			Identifier id = Registries.ITEM.getId(stack.getItem());
			List<String> tags = new ArrayList<>();
			for (TagKey<Item> tag : stack.streamTags().toList()) {
				tags.add(tag.id().toString());
			}

			String nbtHex = null;
			NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);
			if (customData != null && customData.contains("lootbeams.color")) {
				nbtHex = customData.copyNbt().getString("lootbeams.color");
			}

			int potionRgb = ColorResolver.NO_COLOR;
			PotionContentsComponent potionContents = stack.get(DataComponentTypes.POTION_CONTENTS);
			if (potionContents != null) {
				int pc = potionContents.getColor();
				if (pc != -1) potionRgb = pc;
			}

			int dyedRgb = ColorResolver.NO_COLOR;
			DyedColorComponent dyedColor = stack.get(DataComponentTypes.DYED_COLOR);
			if (dyedColor != null) {
				dyedRgb = dyedColor.rgb();
			}

			int nameRgb = getRawColorRgb(stack.getName());
			int rarityRgb = ColorResolver.NO_COLOR;
			Formatting fmt = stack.getRarity().getFormatting();
			if (fmt != null && fmt.getColorValue() != null) {
				rarityRgb = fmt.getColorValue();
			}

			List<String> loreLines = null;
			LoreComponent lore = stack.get(DataComponentTypes.LORE);
			if (lore != null && !lore.lines().isEmpty()) {
				loreLines = new ArrayList<>(lore.lines().size());
				for (Text t : lore.lines()) {
					loreLines.add(t.getString());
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
			MatrixStack matrixStack,
			VertexConsumerProvider buffer,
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
		float vOffset = MathHelper.fractionalPart(anim * 0.2F - (float) MathHelper.floor(anim * 0.1F));
		float vBase = -1.0F + vOffset;

		RenderLayer innerLayer = shaderFriendly ? RenderLayer.getEntityTranslucent(LOOT_BEAM_TEXTURE) : RenderLayer.getBeaconBeam(LOOT_BEAM_TEXTURE, false);
		RenderLayer glowLayer = shaderFriendly ? RenderLayer.getEntityTranslucent(LOOT_BEAM_TEXTURE) : RenderLayer.getBeaconBeam(LOOT_BEAM_TEXTURE, true);

		matrixStack.push();
		matrixStack.translate(0.0D, yOffset, 0.0D);

		if (drawGroundGlow) {
			float r = glowRadius * 2.2F;
			int gc = toArgb((int) (finalAlpha * 110), rgbColor);
			VertexConsumer gConsumer = buffer.getBuffer(glowLayer);
			MatrixStack.Entry entry = matrixStack.peek();
			addVertex(entry, gConsumer, gc, 0.02F, -r, -r, 0.0F, 0.0F);
			addVertex(entry, gConsumer, gc, 0.02F, -r, r, 0.0F, 1.0F);
			addVertex(entry, gConsumer, gc, 0.02F, r, r, 1.0F, 1.0F);
			addVertex(entry, gConsumer, gc, 0.02F, r, -r, 1.0F, 0.0F);
		}

		float innerTexScale = 0.5F / innerRadius;
		matrixStack.push();
		matrixStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(animTime * 2.25F - 45.0F));
		VertexConsumer innerConsumer = buffer.getBuffer(innerLayer);
		MatrixStack.Entry innerEntry = matrixStack.peek();
		renderBeamPrism(innerEntry, innerConsumer, 0.0F, innerRadius, innerRadius, 0.0F, 0.0F, -innerRadius, -innerRadius, 0.0F, y0, y1, c0, c1, vBase, innerTexScale);
		renderBeamPrism(innerEntry, innerConsumer, 0.0F, innerRadius, innerRadius, 0.0F, 0.0F, -innerRadius, -innerRadius, 0.0F, y1, y2, c1, c2, vBase, innerTexScale);
		matrixStack.pop();

		if (drawOuterGlow) {
			VertexConsumer glowConsumer = buffer.getBuffer(glowLayer);
			MatrixStack.Entry glowEntry = matrixStack.peek();
			renderBeamPrism(glowEntry, glowConsumer, -glowRadius, -glowRadius, glowRadius, -glowRadius, glowRadius, glowRadius, -glowRadius, glowRadius, y0, y1, c0, c1, vBase, 1.0F);
			renderBeamPrism(glowEntry, glowConsumer, -glowRadius, -glowRadius, glowRadius, -glowRadius, glowRadius, glowRadius, -glowRadius, glowRadius, y1, y2, c1, c2, vBase, 1.0F);
		}

		matrixStack.pop();
	}

	private static void renderBeamPrism(
			MatrixStack.Entry entry, VertexConsumer builder,
			float x1, float z1, float x2, float z2, float x3, float z3, float x4, float z4,
			float minY, float maxY, int bottomColor, int topColor, float vBase, float texScale
	) {
		float v1 = minY * texScale + vBase;
		float v2 = maxY * texScale + vBase;
		renderQuad(entry, builder, bottomColor, topColor, minY, maxY, x1, z1, x2, z2, 0.0F, 1.0F, v1, v2);
		renderQuad(entry, builder, bottomColor, topColor, minY, maxY, x3, z3, x4, z4, 0.0F, 1.0F, v1, v2);
		renderQuad(entry, builder, bottomColor, topColor, minY, maxY, x2, z2, x3, z3, 0.0F, 1.0F, v1, v2);
		renderQuad(entry, builder, bottomColor, topColor, minY, maxY, x4, z4, x1, z1, 0.0F, 1.0F, v1, v2);
	}

	private static void renderQuad(
			MatrixStack.Entry entry, VertexConsumer builder,
			int bottomColor, int topColor, float minY, float maxY,
			float x1, float z1, float x2, float z2, float u1, float u2, float v1, float v2
	) {
		addVertex(entry, builder, topColor, maxY, x1, z1, u2, v2);
		addVertex(entry, builder, bottomColor, minY, x1, z1, u2, v1);
		addVertex(entry, builder, bottomColor, minY, x2, z2, u1, v1);
		addVertex(entry, builder, topColor, maxY, x2, z2, u1, v2);
	}

	private static void addVertex(MatrixStack.Entry entry, VertexConsumer builder, int color, float y, float x, float z, float u, float v) {
		builder.vertex(entry, x, y, z)
				.color(color)
				.texture(u, v)
				.overlay(OverlayTexture.DEFAULT_UV)
				.light(15728880)
				.normal(entry, 0.0F, 1.0F, 0.0F);
	}

	private static void renderNameTag(MatrixStack matrixStack, VertexConsumerProvider buffer, LootBeamRenderData data) {
		int foregroundColor = toArgb((int) (255 * data.nametagTextAlpha), data.rgbColor);
		int backgroundColor = toArgb((int) (255 * data.nametagBgAlpha), data.borders ? 0x000000 : data.rgbColor);

		matrixStack.push();
		matrixStack.translate(0.0D, Math.min(1.0D, data.distSq * 0.025D) + data.nametagYOffset, 0.0D);
		matrixStack.multiply(MinecraftClient.getInstance().getEntityRenderDispatcher().getRotation());
		matrixStack.scale(-0.02F * data.nametagScale, -0.02F * data.nametagScale, 0.02F * data.nametagScale);

		TextRenderer textRenderer = MinecraftClient.getInstance().textRenderer;
		float x = -textRenderer.getWidth(data.displayName) / 2.0F;
		Matrix4f matrix = matrixStack.peek().getPositionMatrix();
		if (data.borders) {
			textRenderer.draw(Text.literal(data.displayName), x + 1, 0, backgroundColor, false, matrix, buffer, TextRenderer.TextLayerType.NORMAL, 0, 15728880);
			textRenderer.draw(Text.literal(data.displayName), x - 1, 0, backgroundColor, false, matrix, buffer, TextRenderer.TextLayerType.NORMAL, 0, 15728880);
			textRenderer.draw(Text.literal(data.displayName), x, 1, backgroundColor, false, matrix, buffer, TextRenderer.TextLayerType.NORMAL, 0, 15728880);
			textRenderer.draw(Text.literal(data.displayName), x, -1, backgroundColor, false, matrix, buffer, TextRenderer.TextLayerType.NORMAL, 0, 15728880);

			matrixStack.push();
			matrixStack.translate(0.0D, 0.0D, -0.02D);
			textRenderer.draw(Text.literal(data.displayName), x, 0, foregroundColor, false, matrixStack.peek().getPositionMatrix(), buffer, TextRenderer.TextLayerType.NORMAL, 0, 15728880);
			matrixStack.pop();
		} else {
			textRenderer.draw(Text.literal(data.displayName), x, 0, foregroundColor, false, matrix, buffer, TextRenderer.TextLayerType.NORMAL, backgroundColor, 15728880);
		}
		matrixStack.pop();
	}

	private static int getRawColorRgb(Text text) {
		final int[] found = {ColorResolver.NO_COLOR};
		text.visit((style, string) -> {
			if (found[0] == ColorResolver.NO_COLOR && style.getColor() != null) {
				found[0] = style.getColor().getRgb();
				return Optional.of(Boolean.TRUE);
			}
			return Optional.empty();
		}, Style.EMPTY);
		return found[0];
	}

	private static boolean isLookingAt(ClientPlayerEntity player, Entity target, double accuracy) {
		double dx = target.getX() - player.getX();
		double dy = target.getEyeY() - player.getEyeY();
		double dz = target.getZ() - player.getZ();
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (length < 0.0001D) return true;
		Vec3d look = player.getRotationVec(1.0F);
		double dot = (look.x * dx + look.y * dy + look.z * dz) / length;
		return dot > 1.0D - accuracy / length && !target.isInvisible();
	}
}
