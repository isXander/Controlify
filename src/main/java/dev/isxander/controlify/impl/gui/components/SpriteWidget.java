/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.gui.components;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.ResourceLocation;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/// Stands in for vanilla's sprite `ImageWidget`, whose sprite can't be changed on 1.21.1.
public class SpriteWidget extends AbstractWidget {
	private ResourceLocation sprite;

	public SpriteWidget(int width, int height, ResourceLocation sprite) {
		super(0, 0, width, height, CommonComponents.EMPTY);
		this.sprite = sprite;
	}

	public void updateResource(ResourceLocation sprite) {
		this.sprite = sprite;
	}

	@Override
	protected void renderWidget(@NonNull GuiGraphics graphics, int mouseX, int mouseY, float a) {
		RenderSystem.enableBlend();
		graphics.setColor(1f, 1f, 1f, this.alpha);
		graphics.blitSprite(this.sprite, getX(), getY(), getWidth(), getHeight());
		graphics.setColor(1f, 1f, 1f, 1f);
	}

	@Override
	public boolean isActive() {
		return false;
	}

	@Override
	public void playDownSound(@NonNull SoundManager soundManager) {
	}

	@Override
	public @Nullable ComponentPath nextFocusPath(@NonNull FocusNavigationEvent event) {
		return null;
	}

	@Override
	protected void updateWidgetNarration(@NonNull NarrationElementOutput output) {
	}
}
