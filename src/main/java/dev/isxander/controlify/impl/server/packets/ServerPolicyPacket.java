/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.server.packets;

import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

public record ServerPolicyPacket(String id, boolean allowed) {
	public static final ResourceLocation CHANNEL = CUtil.rl("server_policy");

	public static final StreamCodec<FriendlyByteBuf, ServerPolicyPacket> CODEC = StreamCodec.of(
		(buf, packet) -> {
			buf.writeUtf(packet.id());
			buf.writeBoolean(packet.allowed());
		},
		buf -> new ServerPolicyPacket(
			buf.readUtf(),
			buf.readBoolean()
		)
	);
}
