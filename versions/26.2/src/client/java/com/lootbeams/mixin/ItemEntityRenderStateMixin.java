package com.lootbeams.mixin;

import com.lootbeams.util.LootBeamRenderData;
import com.lootbeams.util.LootBeamStateAttachment;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemEntityRenderState.class)
public class ItemEntityRenderStateMixin implements LootBeamStateAttachment {
	@Unique
	private LootBeamRenderData lootbeams$renderData;

	@Override
	public LootBeamRenderData lootbeams$getRenderData() {
		return this.lootbeams$renderData;
	}

	@Override
	public void lootbeams$setRenderData(LootBeamRenderData data) {
		this.lootbeams$renderData = data;
	}
}
