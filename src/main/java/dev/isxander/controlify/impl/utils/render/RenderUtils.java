/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.utils.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.opengl.GL11;

public final class RenderUtils {
	private static final ResourceLocation GREEN_BACK_BAR = ResourceLocation.withDefaultNamespace("boss_bar/green_background");
	private static final ResourceLocation GREEN_FRONT_BAR = ResourceLocation.withDefaultNamespace("boss_bar/green_progress");

	private RenderUtils() {
	}

	/// Everything drawn after this appears above everything drawn before it, whatever its z.
	/// Stands in for the strata of later versions.
	public static void nextStratum(GuiGraphics graphics) {
		graphics.flush();
		RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
	}

	public static void extractBar(GuiGraphics graphics, int centerX, int y, float progress) {
		int width = Mth.lerpDiscrete(progress, 0, 182);

		int x = centerX - 182 / 2;

		RenderSystem.enableBlend();
		graphics.blitSprite(
				GREEN_BACK_BAR,
				182, 5,
				0, 0,
				x, y,
				182, 5
		);
		if (width > 0) {
			graphics.blitSprite(
					GREEN_FRONT_BAR,
					182, 5,
					0, 0,
					x, y,
					width, 5
			);
		}
		RenderSystem.disableBlend();
	}
}
