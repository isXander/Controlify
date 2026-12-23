/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.utils.render;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class RenderUtils {
	private static final ResourceLocation GREEN_BACK_BAR = ResourceLocation.withDefaultNamespace("boss_bar/green_background");
	private static final ResourceLocation GREEN_FRONT_BAR = ResourceLocation.withDefaultNamespace("boss_bar/green_progress");

	private RenderUtils() {
	}

	public static void extractBar(GuiGraphics graphics, int centerX, int y, float progress) {
		int width = Mth.lerpDiscrete(progress, 0, 182);

		int x = centerX - 182 / 2;

		graphics.blitSprite(
				GuiPipelines.GUI_TEXTURED,
				GREEN_BACK_BAR,
				182, 5,
				0, 0,
				x, y,
				182, 5
		);
		if (width > 0) {
			graphics.blitSprite(
					GuiPipelines.GUI_TEXTURED,
					GREEN_FRONT_BAR,
					182, 5,
					0, 0,
					x, y,
					width, 5
			);
		}
	}
}
