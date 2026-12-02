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
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.client.render.TextRenderer;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.DefaultVertexFormat;
import net.minecraft.client.render.vertex.Tesselator;
import net.minecraft.client.sound.instance.SimpleSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.particle.ParticleType;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.BowItem;
import net.minecraft.item.FishingRodItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PotionItem;
import net.minecraft.item.Rarity;
import net.minecraft.item.ShearsItem;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolItem;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.resource.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.HitResult;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class LootBeamRenderer {

	private static final Identifier LOOT_BEAM_TEXTURE = new Identifier("lootbeams", "textures/entity/loot_beam.png");
	private static final Identifier DROP_SOUND_ID = new Identifier("lootbeams", "drop");

	private static final RenderCache CACHE = new RenderCache();
	private static final AudioThrottler AUDIO_THROTTLER = new AudioThrottler();
	private static final AutoLodState LOD_STATE = new AutoLodState();
	private static final Map<Integer, Boolean> GROUND_STATE = new HashMap<Integer, Boolean>();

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

	public static void renderLootBeam(ItemEntity item, double x, double y, double z, float tickDelta) {
		LootBeamConfigData cfg = ConfigManager.getData();
		CompiledRules rules = ConfigManager.getCompiledRules();
		if (!EffectiveConfig.isEnabled(cfg, rules)) return;

		Minecraft client = Minecraft.getInstance();
		LocalClientPlayerEntity player = client.player;
		if (player == null) return;

		double maxDist = EffectiveConfig.getRenderDistance(cfg);
		double distSq = player.squaredDistanceTo(item);
		if (distSq > maxDist * maxDist) {
			return;
		}

		long worldtime = item.world != null ? item.world.getTime() : 0L;
		boolean isOnGround = item.onGround;
		Boolean prevGround = GROUND_STATE.put(item.getNetworkId(), isOnGround);
		if (prevGround != null && !prevGround && isOnGround && EffectiveConfig.allowSounds(cfg)) {
			if (AUDIO_THROTTLER.tryAcquire(System.currentTimeMillis(), worldtime, cfg.drop_sound_cooldown_ms)) {
				client.getSoundManager().play(SimpleSoundInstance.of(DROP_SOUND_ID, (float) cfg.drop_sound_pitch));
			}
		}

		if (cfg.only_on_ground && !isOnGround) {
			return;
		}

		LOD_STATE.beginItem(worldtime);
		AutoLodState.Tier lod = LOD_STATE.evaluateTier(cfg);
		if (lod == AutoLodState.Tier.CAPPED) {
			return;
		}

		ItemStack stack = item.getItem();
		if (stack == null) return;

		int fingerprint = System.identityHashCode(stack.getItem()) * 31
				+ stack.getDamage() * 17
				+ (stack.hasNbt() && stack.getNbt() != null ? stack.getNbt().hashCode() : 0);
		RenderCache.Entry cached = CACHE.getIfValid(item.getNetworkId(), fingerprint, stack.size, ConfigManager.getGeneration(), worldtime);
		if (cached == null) {
			String rawName = stack.getDisplayName().getFormattedString();
			String strippedName = ColorResolver.stripSectionCodes(rawName);
			boolean shouldRender = evaluateShouldRender(cfg, rules, stack, strippedName);
			int rgb = shouldRender ? resolveItemRgb(cfg, rules, stack, rawName, strippedName) : ColorResolver.WHITE_RGB;
			if (shouldRender && !cfg.white_rarities && cfg.only_rare && rgb == ColorResolver.WHITE_RGB && stack.getRarity() == Rarity.COMMON) {
				shouldRender = false;
			}
			String label = cfg.render_stackcount && stack.size > 1 ? strippedName + " x" + stack.size : strippedName;
			if (cfg.render_rarity_label && stack.getRarity() != Rarity.COMMON) {
				label = label + " [" + stack.getRarity().name() + "]";
			}
			cached = CACHE.put(item.getNetworkId(), fingerprint, stack.size, ConfigManager.getGeneration(), shouldRender, rgb, label, worldtime);
		}

		if (!cached.shouldRender) return;

		if (EffectiveConfig.isLineOfSightRequired(cfg) && item.world != null) {
			if (worldtime - cached.lastLosTick >= 5L) {
				cached.lastLosTick = worldtime;
				Vec3d start = new Vec3d(player.x, player.y + player.getEyeHeight(), player.z);
				Vec3d end = new Vec3d(item.x, item.y + 0.35D, item.z);
				HitResult hit = item.world.rayTrace(start, end, false, true, false);
				cached.lastLosVisible = hit == null || hit.type == HitResult.Type.MISS;
			}
			if (!cached.lastLosVisible) return;
		}

		int rgbColor = cached.argbColor;
		float beamHeight = (float) EffectiveConfig.getBeamHeight(cfg);
		boolean renderNametag = EffectiveConfig.allowNametags(cfg) && lod.ordinal() < AutoLodState.Tier.NO_NAMETAGS.ordinal();

		Identifier id = Item.REGISTRY.getKey(stack.getItem());
		LootBeamsApi.RenderEvent event = LootBeamsApi.fireRenderEvent(
				id != null ? id.toString() : "minecraft:air",
				stack.size,
				rgbColor,
				beamHeight,
				renderNametag
		);
		if (event != null) {
			if (event.cancelled) return;
			rgbColor = event.rgbColor;
			beamHeight = event.beamHeight;
			renderNametag = event.renderNametag;
		}

		float beamAlpha = (float) cfg.beam_alpha;
		if (distSq < 1.0D) {
			beamAlpha *= Math.max(0.25f, (float) Math.sqrt(distSq));
		}
		float animTime = (float) Math.floorMod(worldtime, 40L) + tickDelta;
		if (cfg.despawn_pulse && item.getAge() >= 5400) {
			beamAlpha *= 0.55F + 0.45F * MathHelper.sin(animTime * 0.4F);
		}

		float beamRadius = 0.05f * (float) cfg.beam_radius;
		float glowRadius = beamRadius + (beamRadius * 0.2f);
		float yOffset = (float) cfg.beam_y_offset;

		// Strict GL state isolation for Ornithe 1.8.9 Sodium & OneClient compatibility
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_TEXTURE_BIT);
		GlStateManager.pushMatrix();
		GlStateManager.translatef((float) x, (float) y, (float) z);

		client.getTextureManager().bind(LOOT_BEAM_TEXTURE);
		GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, 10497.0F);
		GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, 10497.0F);

		GlStateManager.disableLighting();
		GlStateManager.disableCull();
		GlStateManager.enableBlend();
		GlStateManager.depthMask(false);
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);

		renderSegmentedBeam(
				rgbColor,
				beamAlpha,
				animTime,
				yOffset,
				beamRadius,
				glowRadius,
				beamHeight,
				lod.ordinal() < AutoLodState.Tier.NO_GLOW.ordinal(),
				cfg.render_ground_glow && lod.ordinal() < AutoLodState.Tier.NO_GLOW.ordinal()
		);

		GlStateManager.popMatrix();
		GL11.glPopAttrib();
		GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);

		if (EffectiveConfig.allowParticles(cfg) && lod == AutoLodState.Tier.FULL && item.world != null && item.world.random.nextInt(14) == 0) {
			double pr = Math.max(0.001D, ((rgbColor >> 16) & 0xFF) / 255.0D);
			double pg = ((rgbColor >> 8) & 0xFF) / 255.0D;
			double pb = (rgbColor & 0xFF) / 255.0D;
			item.world.addParticle(
					ParticleType.REDSTONE,
					item.x + (item.world.random.nextDouble() - 0.5D) * 0.3D,
					item.y + 0.35D,
					item.z + (item.world.random.nextDouble() - 0.5D) * 0.3D,
					pr, pg, pb
			);
		}

		if (renderNametag) {
			renderNameTag(item, x, y, z, cached.displayName, rgbColor, cfg);
		}
	}

	private static boolean evaluateShouldRender(LootBeamConfigData cfg, CompiledRules rules, ItemStack stack, String strippedName) {
		Identifier id = Item.REGISTRY.getKey(stack.getItem());
		String idStr = id != null ? id.toString() : null;
		String ns = id != null ? id.getNamespace() : null;

		if (rules.getBlacklist().matches(idStr, ns, Collections.<String>emptyList(), strippedName)) {
			return false;
		}
		if (cfg.all_items) {
			return true;
		}
		if (cfg.only_equipment) {
			Item it = stack.getItem();
			if (it instanceof ArmorItem || it instanceof SwordItem || it instanceof ToolItem
					|| it instanceof BowItem || it instanceof FishingRodItem || it instanceof ShearsItem) {
				return true;
			}
		}
		if (cfg.only_rare && stack.getRarity() != Rarity.COMMON) {
			return true;
		}
		return rules.getWhitelist().matches(idStr, ns, Collections.<String>emptyList(), strippedName);
	}

	private static int resolveItemRgb(LootBeamConfigData cfg, CompiledRules rules, ItemStack stack, String rawName, String strippedName) {
		Identifier id = Item.REGISTRY.getKey(stack.getItem());
		String idStr = id != null ? id.toString() : null;
		String ns = id != null ? id.getNamespace() : null;
		String path = id != null ? id.getPath() : null;

		String nbtHex = null;
		List<String> loreLines = null;
		if (stack.hasNbt() && stack.getNbt() != null) {
			NbtCompound nbt = stack.getNbt();
			if (nbt.contains("lootbeams.color")) {
				nbtHex = nbt.getString("lootbeams.color");
			}
			if (nbt.contains("display", 10)) {
				NbtCompound display = nbt.getCompound("display");
				if (display.contains("Lore", 9)) {
					NbtList list = display.getList("Lore", 8);
					loreLines = new ArrayList<String>(list.size());
					for (int i = 0; i < list.size(); i++) {
						loreLines.add(list.getString(i));
					}
				}
			}
		}

		int potionRgb = ColorResolver.NO_COLOR;
		if (stack.getItem() instanceof PotionItem) {
			int pc = ((PotionItem) stack.getItem()).getPotionColor(stack.getDamage());
			if (pc != 0) potionRgb = pc;
		}

		int dyedRgb = ColorResolver.NO_COLOR;
		if (stack.getItem() instanceof ArmorItem) {
			ArmorItem armor = (ArmorItem) stack.getItem();
			if (armor.hasColor(stack)) {
				dyedRgb = armor.getColor(stack);
			}
		}

		int nameRgb = ColorResolver.extractFirstSectionColorRgb(rawName);
		int rarityRgb = ColorResolver.NO_COLOR;
		Rarity rarity = stack.getRarity();
		if (rarity == Rarity.UNCOMMON) rarityRgb = 0xFFFF55;
		else if (rarity == Rarity.RARE) rarityRgb = 0x55FFFF;
		else if (rarity == Rarity.EPIC) rarityRgb = 0xFF55FF;

		return ColorResolver.resolveRgb(
				cfg, rules, idStr, ns, path,
				Collections.<String>emptyList(), strippedName, nbtHex,
				potionRgb, dyedRgb, nameRgb, rarityRgb,
				rarity == Rarity.COMMON, loreLines
		);
	}

	private static int toArgb(int a, int rgb) {
		return ((a & 0xFF) << 24) | (rgb & 0xFFFFFF);
	}

	private static void renderSegmentedBeam(
			int rgbColor,
			float finalAlpha,
			float animTime,
			float yOffset,
			float innerRadius,
			float glowRadius,
			float heightScale,
			boolean drawOuterGlow,
			boolean drawGroundGlow
	) {
		float y0 = 0.5F;
		float y1 = y0 + 0.10F;
		float y2 = y0 + Math.max(0.5F, (float) (1.4D * heightScale));

		int c0 = toArgb(0, rgbColor);
		int c1 = toArgb((int) (finalAlpha * 255), rgbColor);
		int c2 = toArgb((int) (finalAlpha * 255), rgbColor);

		float anim = -animTime;
		double rawAnim = (double) anim * 0.2D - (double) MathHelper.floor((double) anim * 0.1D);
		float vOffset = (float) (rawAnim - Math.floor(rawAnim));
		float vBase = -1.0F + vOffset;

		Tesselator tessellator = Tesselator.getInstance();
		BufferBuilder buffer = tessellator.getBuffer();

		GlStateManager.pushMatrix();
		GlStateManager.translatef(0.0F, yOffset, 0.0F);

		if (drawGroundGlow) {
			float r = glowRadius * 2.2F;
			int gc = toArgb((int) (finalAlpha * 110), rgbColor);
			buffer.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
			addVertex(buffer, gc, 0.02F, -r, -r, 0.0F, 0.0F);
			addVertex(buffer, gc, 0.02F, -r, r, 0.0F, 1.0F);
			addVertex(buffer, gc, 0.02F, r, r, 1.0F, 1.0F);
			addVertex(buffer, gc, 0.02F, r, -r, 1.0F, 0.0F);
			tessellator.end();
		}

		float innerTexScale = 0.5F / innerRadius;
		GlStateManager.pushMatrix();
		GlStateManager.rotatef(animTime * 2.25F - 45.0F, 0.0F, 1.0F, 0.0F);
		buffer.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		renderBeamPrism(buffer, 0.0F, innerRadius, innerRadius, 0.0F, 0.0F, -innerRadius, -innerRadius, 0.0F, y0, y1, c0, c1, vBase, innerTexScale);
		renderBeamPrism(buffer, 0.0F, innerRadius, innerRadius, 0.0F, 0.0F, -innerRadius, -innerRadius, 0.0F, y1, y2, c1, c2, vBase, innerTexScale);
		tessellator.end();
		GlStateManager.popMatrix();

		if (drawOuterGlow) {
			buffer.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
			renderBeamPrism(buffer, -glowRadius, -glowRadius, glowRadius, -glowRadius, glowRadius, glowRadius, -glowRadius, glowRadius, y0, y1, c0, c1, vBase, 1.0F);
			renderBeamPrism(buffer, -glowRadius, -glowRadius, glowRadius, -glowRadius, glowRadius, glowRadius, -glowRadius, glowRadius, y1, y2, c1, c2, vBase, 1.0F);
			tessellator.end();
		}

		GlStateManager.popMatrix();
	}

	private static void renderBeamPrism(
			BufferBuilder buffer,
			float x1, float z1, float x2, float z2, float x3, float z3, float x4, float z4,
			float minY, float maxY, int bottomColor, int topColor, float vBase, float texScale
	) {
		float v1 = minY * texScale + vBase;
		float v2 = maxY * texScale + vBase;
		renderQuad(buffer, bottomColor, topColor, minY, maxY, x1, z1, x2, z2, 0.0F, 1.0F, v1, v2);
		renderQuad(buffer, bottomColor, topColor, minY, maxY, x3, z3, x4, z4, 0.0F, 1.0F, v1, v2);
		renderQuad(buffer, bottomColor, topColor, minY, maxY, x2, z2, x3, z3, 0.0F, 1.0F, v1, v2);
		renderQuad(buffer, bottomColor, topColor, minY, maxY, x4, z4, x1, z1, 0.0F, 1.0F, v1, v2);
	}

	private static void renderQuad(
			BufferBuilder buffer, int bottomColor, int topColor, float minY, float maxY,
			float x1, float z1, float x2, float z2, float u1, float u2, float v1, float v2
	) {
		addVertex(buffer, topColor, maxY, x1, z1, u2, v2);
		addVertex(buffer, bottomColor, minY, x1, z1, u2, v1);
		addVertex(buffer, bottomColor, minY, x2, z2, u1, v1);
		addVertex(buffer, topColor, maxY, x2, z2, u1, v2);
	}

	private static void addVertex(BufferBuilder buffer, int argb, float y, float x, float z, float u, float v) {
		int a = (argb >> 24) & 0xFF;
		int r = (argb >> 16) & 0xFF;
		int g = (argb >> 8) & 0xFF;
		int b = argb & 0xFF;
		buffer.vertex(x, y, z).texture(u, v).color(r, g, b, a).nextVertex();
	}

	private static void renderNameTag(ItemEntity item, double x, double y, double z, String text, int rgbColor, LootBeamConfigData cfg) {
		Minecraft client = Minecraft.getInstance();
		Entity cameraEntity = client.getCamera();
		if (cameraEntity == null) cameraEntity = client.player;
		if (cameraEntity == null) return;

		if (!cameraEntity.isSneaking()) {
			if (!cfg.render_nametags_onlook || !isLookingAt(cameraEntity, item, cfg.nametag_look_sensitivity)) {
				return;
			}
		}

		EntityRenderDispatcher dispatcher = client.getEntityRenderDispatcher();
		TextRenderer textRenderer = client.textRenderer;
		float scale = 0.025F * (float) cfg.nametag_scale;

		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_TEXTURE_BIT);
		GlStateManager.pushMatrix();
		GlStateManager.translatef((float) x, (float) y + item.height + (float) cfg.nametag_y_offset, (float) z);
		GlStateManager.rotatef(-dispatcher.cameraYaw, 0.0F, 1.0F, 0.0F);
		GlStateManager.rotatef(dispatcher.cameraPitch, 1.0F, 0.0F, 0.0F);
		GlStateManager.scalef(-scale, -scale, scale);

		GlStateManager.disableLighting();
		GlStateManager.enableDepthTest();
		GlStateManager.depthMask(false);
		GlStateManager.enableBlend();
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);

		int strWidth = textRenderer.getWidth(text);
		int halfWidth = strWidth / 2;

		Tesselator tessellator = Tesselator.getInstance();
		BufferBuilder buffer = tessellator.getBuffer();
		GlStateManager.disableTexture();
		buffer.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_COLOR);
		int bgAlpha = (int) (cfg.nametag_background_alpha * 255);
		buffer.vertex(-halfWidth - 2, -2, 0.0).color(0, 0, 0, bgAlpha).nextVertex();
		buffer.vertex(-halfWidth - 2, 9, 0.0).color(0, 0, 0, bgAlpha).nextVertex();
		buffer.vertex(halfWidth + 2, 9, 0.0).color(0, 0, 0, bgAlpha).nextVertex();
		buffer.vertex(halfWidth + 2, -2, 0.0).color(0, 0, 0, bgAlpha).nextVertex();
		tessellator.end();

		int r = (rgbColor >> 16) & 0xFF;
		int g = (rgbColor >> 8) & 0xFF;
		int b = rgbColor & 0xFF;
		if (cfg.borders) {
			GL11.glLineWidth(1.0F);
			buffer.begin(GL11.GL_LINE_LOOP, DefaultVertexFormat.POSITION_COLOR);
			buffer.vertex(-halfWidth - 2, -2, -0.01).color(r, g, b, 255).nextVertex();
			buffer.vertex(-halfWidth - 2, 9, -0.01).color(r, g, b, 255).nextVertex();
			buffer.vertex(halfWidth + 2, 9, -0.01).color(r, g, b, 255).nextVertex();
			buffer.vertex(halfWidth + 2, -2, -0.01).color(r, g, b, 255).nextVertex();
			tessellator.end();
		}

		GlStateManager.enableTexture();
		GlStateManager.translatef(0.0F, 0.0F, -0.02F);
		int textAlpha = (int) (cfg.nametag_text_alpha * 255);
		int textColor = (textAlpha << 24) | (rgbColor & 0xFFFFFF);
		textRenderer.draw(text, -halfWidth, 0, textColor);

		GlStateManager.popMatrix();
		GL11.glPopAttrib();
		GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
	}

	private static boolean isLookingAt(Entity viewer, Entity target, double accuracy) {
		double dx = target.x - viewer.x;
		double dy = (target.y + target.height / 2.0) - (viewer.y + viewer.getEyeHeight());
		double dz = target.z - viewer.z;
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (length < 0.0001D) return true;
		Vec3d look = viewer.getRotationVector(1.0F);
		double dot = (look.x * dx + look.y * dy + look.z * dz) / length;
		return dot > 1.0D - accuracy / length && !target.isInvisible();
	}
}
