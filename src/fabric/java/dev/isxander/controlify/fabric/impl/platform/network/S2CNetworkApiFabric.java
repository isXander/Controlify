/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.fabric.impl.platform.network;

import dev.isxander.controlify.impl.platform.network.S2CNetworkApi;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;

public final class S2CNetworkApiFabric implements S2CNetworkApi {
	private final Map<ResourceLocation, FabricPacketWrapper<?>> packets = new HashMap<>();

	@Override
	public <T> void registerPacket(ResourceLocation channel, StreamCodec<FriendlyByteBuf, T> codec) {
		packets.put(channel, new FabricPacketWrapper<>(channel, codec, PayloadTypeRegistry.clientboundPlay()));
	}

	@Override
	public <T> void sendPacket(ServerPlayer recipient, ResourceLocation channel, T packet) {
		FabricPacketWrapper<T> packetWrapper = getWrapper(channel);
		ServerPlayNetworking.send(recipient, packetWrapper.new FabricPacketPayloadWrapper(packet));
	}

	@Override
	public <T> void listenForPacket(ResourceLocation channel, PacketListener<T> listener) {
		FabricPacketWrapper<T> packetWrapper = getWrapper(channel);

		ClientPlayNetworking.registerGlobalReceiver(packetWrapper.type, (packet, context) -> {
			listener.listen(packet.payload);
		});
	}

	private <T> FabricPacketWrapper<T> getWrapper(ResourceLocation channel) {
		return (FabricPacketWrapper<T>) packets.get(channel);
	}
}
