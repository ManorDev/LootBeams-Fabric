package com.lootbeams.mixin;

import com.lootbeams.LootBeamRenderer;
import com.lootbeams.core.EffectiveConfig;
import com.lootbeams.core.ServerRuleOverride;
import com.lootbeams.core.api.LootBeamsApi;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.s2c.play.CustomPayloadS2CPacket;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.charset.StandardCharsets;

@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {

	@Inject(method = "handleCustomPayload(Lnet/minecraft/network/packet/s2c/play/CustomPayloadS2CPacket;)V", at = @At("HEAD"))
	private void onCustomPayload(CustomPayloadS2CPacket packet, CallbackInfo ci) {
		if (packet != null && LootBeamsApi.SERVER_RULES_CHANNEL.equals(packet.getChannel())) {
			PacketByteBuf buf = packet.getData();
			if (buf != null && buf.readableBytes() > 0 && buf.readableBytes() <= ServerRuleOverride.MAX_PAYLOAD_BYTES + 16) {
				int readerIdx = buf.readerIndex();
				try {
					byte[] bytes = new byte[Math.min(buf.readableBytes(), ServerRuleOverride.MAX_PAYLOAD_BYTES)];
					buf.readBytes(bytes);
					String json = new String(bytes, StandardCharsets.UTF_8);
					int brace = json.indexOf('{');
					if (brace > 0) {
						json = json.substring(brace);
					}
					ServerRuleOverride override = ServerRuleOverride.fromJson(json);
					if (override != null) {
						EffectiveConfig.putOverride("packet:server_rules", override);
					}
				} finally {
					buf.readerIndex(readerIdx);
				}
			}
		}
	}

	@Inject(method = "onDisconnect(Lnet/minecraft/text/Text;)V", at = @At("HEAD"))
	private void onDisconnect(Text reason, CallbackInfo ci) {
		EffectiveConfig.clearAllServerOverrides();
		LootBeamRenderer.clearRuntimeState();
	}
}
