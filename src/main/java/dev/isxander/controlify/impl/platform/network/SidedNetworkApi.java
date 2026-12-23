/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.platform.network;

import dev.isxander.controlify.impl.platform.main.PlatformMainUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

public interface SidedNetworkApi {
	static C2SNetworkApi C2S() {
		return PlatformMainUtil.c2sNetworkApi();
	}

	static S2CNetworkApi S2C() {
		return PlatformMainUtil.s2CNetworkApi();
	}

	<T> void registerPacket(ResourceLocation channel, StreamCodec<FriendlyByteBuf, T> handler);
}
