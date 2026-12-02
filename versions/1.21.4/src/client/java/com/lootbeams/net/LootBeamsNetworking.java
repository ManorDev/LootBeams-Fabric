package com.lootbeams.net;

import com.lootbeams.LootBeamRenderer;
import com.lootbeams.LootBeamsClient;
import com.lootbeams.core.ConfigManager;
import com.lootbeams.core.EffectiveConfig;
import com.lootbeams.core.ServerRuleOverride;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourcePackSource;
import net.minecraft.resource.ResourceType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

public final class LootBeamsNetworking {
	public static final Identifier CHANNEL_ID = Identifier.of(LootBeamsClient.MODID, "server_rules");
	private static final Identifier RULES_RES_ID = Identifier.of(LootBeamsClient.MODID, "server_rules.json");

	public record ServerRulesPayload(String json) implements CustomPayload {
		public static final Id<ServerRulesPayload> ID = new Id<>(CHANNEL_ID);
		public static final PacketCodec<PacketByteBuf, ServerRulesPayload> CODEC = PacketCodec.of(
				(value, buf) -> buf.writeString(value.json, ServerRuleOverride.MAX_PAYLOAD_BYTES),
				buf -> {
					int readable = buf.readableBytes();
					if (readable <= 0 || readable > ServerRuleOverride.MAX_PAYLOAD_BYTES + 16) {
						return new ServerRulesPayload("");
					}
					// Read UTF-8 string or raw bytes gracefully
					try {
						return new ServerRulesPayload(buf.readString(ServerRuleOverride.MAX_PAYLOAD_BYTES));
					} catch (Exception e) {
						byte[] bytes = new byte[Math.min(readable, ServerRuleOverride.MAX_PAYLOAD_BYTES)];
						buf.readBytes(bytes);
						return new ServerRulesPayload(new String(bytes, StandardCharsets.UTF_8));
					}
				}
		);

		@Override
		public Id<? extends CustomPayload> getId() {
			return ID;
		}
	}

	private LootBeamsNetworking() {}

	public static void register() {
		PayloadTypeRegistry.playS2C().register(ServerRulesPayload.ID, ServerRulesPayload.CODEC);

		ClientPlayNetworking.registerGlobalReceiver(ServerRulesPayload.ID, (payload, context) -> {
			ServerRuleOverride override = ServerRuleOverride.fromJson(payload.json());
			context.client().execute(() -> {
				if (override != null) {
					EffectiveConfig.putOverride("packet:server_rules", override);
					notifyIfFirst(context.client());
				}
			});
		});

		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			ServerInfo entry = client.getCurrentServerEntry();
			if (entry != null && entry.address != null) {
				EffectiveConfig.setServerHost(entry.address);
			}
			notifyIfFirst(client);
		});

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			EffectiveConfig.clearAllServerOverrides();
			LootBeamRenderer.clearRuntimeState();
		});

		ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public Identifier getFabricId() {
				return Identifier.of(LootBeamsClient.MODID, "server_rules_pack_listener");
			}

			@Override
			public void reload(ResourceManager manager) {
				EffectiveConfig.clearOverride("resourcepack:server_rules");
				Optional<Resource> res = manager.getResource(RULES_RES_ID);
				if (res.isPresent()) {
					Resource resource = res.get();
					if (resource.getPack().getInfo().source() == ResourcePackSource.SERVER) {
						try (InputStream in = resource.getInputStream()) {
							byte[] data = in.readNBytes(ServerRuleOverride.MAX_PAYLOAD_BYTES);
							ServerRuleOverride override = ServerRuleOverride.fromJson(new String(data, StandardCharsets.UTF_8));
							if (override != null) {
								EffectiveConfig.putOverride("resourcepack:server_rules", override);
							}
						} catch (Exception e) {
							LootBeamsClient.LOGGER.warn("Failed to read server resource pack server_rules.json", e);
						}
					}
				}
			}
		});
	}

	private static void notifyIfFirst(net.minecraft.client.MinecraftClient client) {
		if (client.player == null) return;
		if (EffectiveConfig.consumeSessionNoticeFlag()) {
			client.player.sendMessage(
					Text.literal("[LootBeams] Server rules active: " + EffectiveConfig.getActiveReasonSummary()),
					false
			);
		} else if (EffectiveConfig.getServerHost() != null
				&& ConfigManager.getCompiledRules().isServerDisabled(EffectiveConfig.getServerHost())) {
			client.player.sendMessage(
					Text.literal("[LootBeams] Disabled on this server by local disabled_servers rule."),
					false
			);
		}
	}
}
