/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.fabric.impl.platform.network;

import dev.isxander.controlify.impl.platform.network.C2SNetworkApi;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public final class C2SNetworkApiFabric implements C2SNetworkApi {
	private final Map<ResourceLocation, FabricPacketWrapper<?>> packets = new HashMap<>();

	@Override
	public <T> void registerPacket(ResourceLocation channel, StreamCodec<FriendlyByteBuf, T> codec) {
		packets.put(channel, new FabricPacketWrapper<>(channel, codec, PayloadTypeRegistry.serverboundPlay()));
	}

	@Override
	public <T> void sendPacket(ResourceLocation channel, T packet) {
		ClientPlayNetworking.send(createPayload(channel, packet));
	}

	@Override
	public <T> CustomPacketPayload createPayload(ResourceLocation channel, T packet) {
		FabricPacketWrapper<T> packetWrapper = getWrapper(channel);
		return packetWrapper.new FabricPacketPayloadWrapper(packet);
	}

	@Override
	public <T> void listenForPacket(ResourceLocation channel, PacketListener<T> listener) {
		FabricPacketWrapper<T> packetWrapper = getWrapper(channel);

		ServerPlayNetworking.registerGlobalReceiver(packetWrapper.type, (packet, context) -> {
			listener.listen(packet.payload, context.player());
		});
	}

	private <T> FabricPacketWrapper<T> getWrapper(ResourceLocation channel) {
		return (FabricPacketWrapper<T>) packets.get(channel);
	}
}
