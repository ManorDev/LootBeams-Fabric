package com.lootbeams.mixin;

import com.lootbeams.LootBeamRenderer;
import com.lootbeams.LootBeamsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MinecraftClientMixin {

	@Inject(method = "tick()V", at = @At("TAIL"))
	private void onTick(CallbackInfo ci) {
		LootBeamsClient.onClientTick((Minecraft) (Object) this);
	}

	@Inject(method = "setWorld(Lnet/minecraft/client/world/ClientWorld;Ljava/lang/String;)V", at = @At("HEAD"))
	private void onSetWorld(ClientWorld world, String message, CallbackInfo ci) {
		LootBeamRenderer.clearRuntimeState();
	}
}
