/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.input.mapping;

import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.resources.ResourceLocation;

public final class JoystickInputs {
	private static final ResourceLocation[] BUTTONS = new ResourceLocation[256];
	private static final ResourceLocation[] AXES = new ResourceLocation[256 << 1];
	private static final ResourceLocation[] HATS = new ResourceLocation[256 << 2];

	public enum HatDirection {
		UP, RIGHT, DOWN, LEFT
	}

	private JoystickInputs() {
	}

	public static ResourceLocation button(int index) {
		ResourceLocation cache = BUTTONS[index];

		if (cache == null) {
			BUTTONS[index] = cache = CUtil.rl("button/" + index);
		}

		return cache;
	}

	public static ResourceLocation axis(int index, boolean positive) {
		int cacheIndex = (index << 1) | (positive ? 0 : 1);

		ResourceLocation cache = AXES[cacheIndex];

		if (cache == null) {
			AXES[cacheIndex] = cache = CUtil.rl("axis/" + index + "/" + (positive ? "positive" : "negative"));
		}

		return cache;
	}

	public static ResourceLocation hat(int index, HatDirection direction) {
		int cacheIndex = (index << 2) | direction.ordinal();

		ResourceLocation cache = HATS[cacheIndex];

		if (cache == null) {
			HATS[cacheIndex] = cache = CUtil.rl("hat/" + index + "/" + direction.name().toLowerCase());
		}

		return cache;
	}
}
