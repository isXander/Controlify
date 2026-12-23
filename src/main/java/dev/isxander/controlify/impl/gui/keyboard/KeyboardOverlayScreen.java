/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.gui.keyboard;

import com.mojang.blaze3d.platform.InputConstants;
import dev.isxander.controlify.api.gui.keyboard.InputTarget;
import dev.isxander.controlify.api.gui.keyboard.KeyboardPositioner;
import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import dev.isxander.controlify.impl.utils.render.RenderUtils;
import dev.isxander.controlify.mixins.feature.screenop.GuiMixin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import org.jspecify.annotations.NonNull;


/**
 * A screen with a single widget: the keyboard widget.
 * Renders this screen on top of the previous screen, and
 * quietly closes and returns to the previous screen without
 * reinitialisation when the keyboard is closed.
 * <p>
 * This is done to be minimally invasive to the underlying screen,
 * instead of adding and removing widgets, where focus to the keyboard could
 * be lost without the keyboard closing.
 *
 * The GUI mixin prevents calling removed() on the underlying screen when this
 * overlay is presented, since the underlying screen will be restored.
 */
public class KeyboardOverlayScreen extends Screen {
	private final Screen backgroundScreen;
	private final ResourceLocation initialKeyboardLayout;
	private final InputTarget inputTarget;
	private final KeyboardPositioner keyboardPositioner;

	private KeyboardWidget keyboardWidget;

	public KeyboardOverlayScreen(
			Screen backgroundScreen,
			ResourceLocation initialKeyboardLayout,
			InputTarget inputTarget,
			KeyboardPositioner keyboardPositioner
	) {
		super(backgroundScreen.getTitle());
		this.backgroundScreen = backgroundScreen;
		this.initialKeyboardLayout = initialKeyboardLayout;
		this.inputTarget = new WrappedInputTarget(inputTarget);
		this.keyboardPositioner = keyboardPositioner;
	}

	@Override
	protected void init() {
		KeyboardLayoutWithId layout = this.keyboardWidget != null
				? Controlify.instance().keyboardLayoutManager().getLayout(this.keyboardWidget.getCurrentLayoutId())
				: Controlify.instance().keyboardLayoutManager().getLayout(this.initialKeyboardLayout);

		ScreenRectangle keyboardRect = this.keyboardPositioner.positionKeyboard(this.width, this.height);

		this.keyboardWidget = this.addRenderableWidget(
				new KeyboardWidget(
						keyboardRect.left(),
						keyboardRect.top(),
						keyboardRect.width(),
						keyboardRect.height(),
						layout,
						this.inputTarget
				)
		);
	}

	@Override
	protected void repositionElements() {
		super.repositionElements();
		this.backgroundScreen.init(minecraft, width, height);
	}

	@Override
	public void render(@NonNull GuiGraphics graphics/*? if <26.4 {*/, int mouseX, int mouseY, float a/*?}*/) {
		this.backgroundScreen.render(graphics/*? if <26.4 {*/, mouseX, mouseY, a/*?}*/);
		RenderUtils.nextStratum(graphics);
		super.render(graphics/*? if <26.4 {*/, mouseX, mouseY, a/*?}*/);
	}

	@Override
	public void renderBackground(@NonNull GuiGraphics graphics/*? if <26.4 {*/, int mouseX, int mouseY, float a/*?}*/) {
		// 1.21.1: Screen#render draws the background itself, so the background screen has already drawn its own
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
			return true;
		} else {
			return this.backgroundScreen.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
		}
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (super.mouseClicked(mouseX, mouseY, button)) {
			return true;
		} else {
			if (this.backgroundScreen.mouseClicked(mouseX, mouseY, button)) {
				onClose();
				return true;
			}
		}
		return false;
	}

	@Override
	public void tick() {
		this.backgroundScreen.tick();
		super.tick();
	}

	@Override
	public void onClose() {
		// restore the previous screen without calling minecraft.setScreen
		// so the screen is not reinitialised
		MinecraftUtil.forceSetScreen(this.backgroundScreen);

		dev.isxander.controlify.impl.screenop.ScreenRuntime.onScreenChanged();
	}

	/**
	 * An input target that captures done, and {@link InputConstants#KEY_RETURN} and {@link InputConstants#KEY_ESCAPE}
	 * key presses, to close the keyboard overlay screen.
	 */
	private class WrappedInputTarget extends DelegatingInputTarget {
		public WrappedInputTarget(InputTarget target) {
			super(target);
		}

		@Override
		public boolean acceptKeyCode(int keycode, int scancode, int modifiers) {
			if (keycode == InputConstants.KEY_RETURN || keycode == InputConstants.KEY_ESCAPE) {
				// Close the keyboard overlay when pressing Enter or Escape
				KeyboardOverlayScreen.this.onClose();
				return true;
			}

			return super.acceptKeyCode(keycode, scancode, modifiers);
		}

		@Override
		public boolean supportsDone() {
			return true;
		}

		@Override
		public boolean done() {
			KeyboardOverlayScreen.this.onClose();
			return true;
		}
	}

}
