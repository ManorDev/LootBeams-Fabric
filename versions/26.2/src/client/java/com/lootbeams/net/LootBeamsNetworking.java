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
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

public final class LootBeamsNetworking {
	public static final Identifier CHANNEL_ID = Identifier.fromNamespaceAndPath(LootBeamsClient.MODID, "server_rules");
	private static final Identifier RULES_RES_ID = Identifier.fromNamespaceAndPath(LootBeamsClient.MODID, "server_rules.json");

	public record ServerRulesPayload(String json) implements CustomPacketPayload {
		public static final Type<ServerRulesPayload> TYPE = new Type<>(CHANNEL_ID);
		public static final StreamCodec<FriendlyByteBuf, ServerRulesPayload> CODEC = StreamCodec.of(
				(buf, value) -> buf.writeUtf(value.json, ServerRuleOverride.MAX_PAYLOAD_BYTES),
				buf -> {
					int readable = buf.readableBytes();
					if (readable <= 0 || readable > ServerRuleOverride.MAX_PAYLOAD_BYTES + 16) {
						return new ServerRulesPayload("");
					}
					try {
						return new ServerRulesPayload(buf.readUtf(ServerRuleOverride.MAX_PAYLOAD_BYTES));
					} catch (Exception e) {
						byte[] bytes = new byte[Math.min(readable, ServerRuleOverride.MAX_PAYLOAD_BYTES)];
						buf.readBytes(bytes);
						return new ServerRulesPayload(new String(bytes, StandardCharsets.UTF_8));
					}
				}
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private LootBeamsNetworking() {}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(ServerRulesPayload.TYPE, ServerRulesPayload.CODEC);

		ClientPlayNetworking.registerGlobalReceiver(ServerRulesPayload.TYPE, (payload, context) -> {
			ServerRuleOverride override = ServerRuleOverride.fromJson(payload.json());
			context.client().execute(() -> {
				if (override != null) {
					EffectiveConfig.putOverride("packet:server_rules", override);
					notifyIfFirst(context.client());
				}
			});
		});

		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			ServerData entry = client.getCurrentServer();
			if (entry != null && entry.ip != null) {
				EffectiveConfig.setServerHost(entry.ip);
			}
			notifyIfFirst(client);
		});

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			EffectiveConfig.clearAllServerOverrides();
			LootBeamRenderer.clearRuntimeState();
		});

		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public Identifier getFabricId() {
				return Identifier.fromNamespaceAndPath(LootBeamsClient.MODID, "server_rules_pack_listener");
			}

			@Override
			public void onResourceManagerReload(ResourceManager manager) {
				EffectiveConfig.clearOverride("resourcepack:server_rules");
				Optional<Resource> res = manager.getResource(RULES_RES_ID);
				if (res.isPresent()) {
					Resource resource = res.get();
					if (resource.source().location().source() == PackSource.SERVER) {
						try (InputStream in = resource.open()) {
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

	private static void notifyIfFirst(Minecraft client) {
		if (client.player == null) return;
		if (EffectiveConfig.consumeSessionNoticeFlag()) {
			client.player.sendSystemMessage(
					Component.literal("[LootBeams] Server rules active: " + EffectiveConfig.getActiveReasonSummary())
			);
		} else if (EffectiveConfig.getServerHost() != null
				&& ConfigManager.getCompiledRules().isServerDisabled(EffectiveConfig.getServerHost())) {
			client.player.sendSystemMessage(
					Component.literal("[LootBeams] Disabled on this server by local disabled_servers rule.")
			);
		}
	}
}
