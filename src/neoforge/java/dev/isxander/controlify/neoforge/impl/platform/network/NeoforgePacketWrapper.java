/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.neoforge.impl.platform.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

public record NeoforgePacketWrapper<T>(ResourceLocation channel, T payload) implements CustomPacketPayload {
	public static <T> Type<NeoforgePacketWrapper<T>> createType(ResourceLocation channel) {
		return new Type<>(channel);
	}

	public static <T> StreamCodec<FriendlyByteBuf, NeoforgePacketWrapper<T>> wrapCodec(ResourceLocation channel, StreamCodec<FriendlyByteBuf, T> streamCodec) {
		return StreamCodec.of(
			(buf, wrapper) -> streamCodec.encode(buf, wrapper.payload),
			buf -> new NeoforgePacketWrapper<>(channel, streamCodec.decode(buf))
		);
	}

	@Override
	public @NotNull Type<? extends CustomPacketPayload> type() {
		return createType(channel);
	}
}
