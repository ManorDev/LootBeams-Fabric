package com.lootbeams.mixin;

import com.lootbeams.LootBeamRenderer;
import com.lootbeams.util.LootBeamRenderData;
import com.lootbeams.util.LootBeamStateAttachment;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
public class ItemEntityRendererMixin {

	@Inject(method = "updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"))
	private void onUpdateRenderState(ItemEntity entity, ItemEntityRenderState state, float partialTicks, CallbackInfo ci) {
		((LootBeamStateAttachment) state).lootbeams$setRenderData(LootBeamRenderer.extractRenderData(entity, partialTicks));
	}

	@Inject(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V", at = @At("TAIL"))
	private void onRender(ItemEntityRenderState state, MatrixStack matrixStack, OrderedRenderCommandQueue queue, CameraRenderState camera, CallbackInfo ci) {
		LootBeamRenderData data = ((LootBeamStateAttachment) state).lootbeams$getRenderData();
		if (data != null && data.shouldRender) {
			LootBeamRenderer.renderLootBeam(matrixStack, queue, camera, data);
		}
	}
}
