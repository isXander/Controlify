/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.platform.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public interface C2SNetworkApi extends SidedNetworkApi {
	<T> void sendPacket(ResourceLocation channel, T packet);

	<T> CustomPacketPayload createPayload(ResourceLocation channel, T packet);

	<T> void listenForPacket(ResourceLocation channel, PacketListener<T> listener);

	@FunctionalInterface
	interface PacketListener<T> {
		void listen(T packet, ServerPlayer sender);
	}
}
