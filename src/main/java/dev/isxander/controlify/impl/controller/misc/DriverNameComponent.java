/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.controller.misc;

import dev.isxander.controlify.impl.controller.SingleValueControllerComponent;
import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.resources.ResourceLocation;

public class DriverNameComponent extends SingleValueControllerComponent<String> {
	public static final ResourceLocation ID = CUtil.rl("driver_name");

	public DriverNameComponent(String value) {
		super(ID, value);
	}
}
