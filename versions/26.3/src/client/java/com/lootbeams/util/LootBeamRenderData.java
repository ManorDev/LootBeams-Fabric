package com.lootbeams.util;

/**
 * Immutable per-frame render snapshot extracted during updateRenderState/extractRenderState.
 * Prevents stale ItemEntity references across frame/shader/async boundaries.
 */
public final class LootBeamRenderData {
	public final boolean shouldRender;
	public final int rgbColor;
	public final float beamAlpha;
	public final float beamRadius;
	public final float glowRadius;
	public final float beamHeight;
	public final float yOffset;
	public final float animTime;
	public final boolean drawOuterGlow;
	public final boolean drawGroundGlow;
	public final boolean shaderFriendly;
	public final boolean renderNametag;
	public final String displayName;
	public final double nametagYOffset;
	public final float nametagScale;
	public final float nametagTextAlpha;
	public final float nametagBgAlpha;
	public final boolean borders;
	public final double distSq;

	public LootBeamRenderData(
			boolean shouldRender, int rgbColor, float beamAlpha,
			float beamRadius, float glowRadius, float beamHeight,
			float yOffset, float animTime, boolean drawOuterGlow,
			boolean drawGroundGlow, boolean shaderFriendly,
			boolean renderNametag, String displayName,
			double nametagYOffset, float nametagScale,
			float nametagTextAlpha, float nametagBgAlpha,
			boolean borders, double distSq
	) {
		this.shouldRender = shouldRender;
		this.rgbColor = rgbColor;
		this.beamAlpha = beamAlpha;
		this.beamRadius = beamRadius;
		this.glowRadius = glowRadius;
		this.beamHeight = beamHeight;
		this.yOffset = yOffset;
		this.animTime = animTime;
		this.drawOuterGlow = drawOuterGlow;
		this.drawGroundGlow = drawGroundGlow;
		this.shaderFriendly = shaderFriendly;
		this.renderNametag = renderNametag;
		this.displayName = displayName;
		this.nametagYOffset = nametagYOffset;
		this.nametagScale = nametagScale;
		this.nametagTextAlpha = nametagTextAlpha;
		this.nametagBgAlpha = nametagBgAlpha;
		this.borders = borders;
		this.distSq = distSq;
	}
}
