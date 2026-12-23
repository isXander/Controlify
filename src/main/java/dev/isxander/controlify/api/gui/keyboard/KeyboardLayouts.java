/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.api.gui.keyboard;

import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.resources.ResourceLocation;

/// Resource-backed keyboard layout identifiers. Custom layouts use their own identifier.
public final class KeyboardLayouts {
	public static final ResourceLocation FULL = CUtil.rl("full");
	public static final ResourceLocation SIMPLE = CUtil.rl("simple");
	public static final ResourceLocation SERVER_IP = CUtil.rl("server_ip");

	private KeyboardLayouts() {
	}
}
