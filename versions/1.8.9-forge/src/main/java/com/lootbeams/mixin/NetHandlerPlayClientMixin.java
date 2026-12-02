package com.lootbeams.mixin;

import com.lootbeams.core.EffectiveConfig;
import com.lootbeams.core.ServerRuleOverride;
import com.lootbeams.core.api.LootBeamsApi;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S3FPacketCustomPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.charset.StandardCharsets;

@Mixin(NetHandlerPlayClient.class)
public class NetHandlerPlayClientMixin {

	@Inject(method = "handleCustomPayload", at = @At("HEAD"))
	private void onHandleCustomPayload(S3FPacketCustomPayload packet, CallbackInfo ci) {
		if (packet != null && LootBeamsApi.SERVER_RULES_CHANNEL.equals(packet.getChannelName())) {
			PacketBuffer buf = packet.getBufferData();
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
}
