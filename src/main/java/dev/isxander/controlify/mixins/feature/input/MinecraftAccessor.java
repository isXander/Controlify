/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.feature.input;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/// 1.21.1 only: `openChatScreen` is private.
@Mixin(Minecraft.class)
public interface MinecraftAccessor {
	@Invoker("openChatScreen")
	void controlify$invokeOpenChatScreen(String initialText);
}
