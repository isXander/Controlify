/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.core;

import org.spongepowered.asm.mixin.Mixin;

//? if >=26.3 {
import com.mojang.blaze3d.platform.SDLEventHandler;
import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.api.InputMode;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import dev.isxander.controlify.mixins.feature.virtualmouse.MouseHandlerAccessor;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLTouch;
import org.lwjgl.sdl.SDL_Event;
import org.lwjgl.sdl.SDL_MouseButtonEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SDLEventHandler.class)
public class SDLEventHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	// React only once the event reaches vanilla dispatch. Fabric client tests
	// cancel these handlers at HEAD to suppress real keyboard and mouse input.
	@Inject(method = {
		"handleKeyEvent",
		"handleTextInputEvent",
		"handleTextEditingEvent",
		"handleTextEditingCandidatesEvent",
	}, at = @At(
		value = "INVOKE",
		target = "Lnet/minecraft/client/Minecraft;execute(Ljava/lang/Runnable;)V"
	))
	private void onKeyboardInput(CallbackInfo ci) {
		minecraft.execute(() -> {
			if (Controlify.instance().currentInputMode() != InputMode.MIXED) {
				Controlify.instance().setInputMode(InputMode.KEYBOARD_MOUSE);
			}
		});
	}

	@Inject(method = "handleMouseMotionEvent", at = @At(
		value = "INVOKE",
		target = "Lnet/minecraft/client/Minecraft;execute(Ljava/lang/Runnable;)V"
	))
	private void onMouseMotion(SDL_Event event, CallbackInfo ci) {
		onMouseInput(event.motion().which());
	}

	@Inject(method = "handleMouseButtonEvent", at = @At(
		value = "INVOKE",
		target = "Lnet/minecraft/client/Minecraft;execute(Ljava/lang/Runnable;)V"
	))
	private void onMouseButton(SDL_Event event, CallbackInfo ci) {
		SDL_MouseButtonEvent button = event.button();
		if (button.which() == SDLTouch.SDL_TOUCH_MOUSEID) {
			// A touchscreen tap is synthesised as a mouse button without any preceding motion event,
			// so vanilla would click wherever the cursor last was (off-screen after hideMouse).
			// Move the cursor to the tap first; this runs before vanilla's own execute() for the button.
			double x = button.x();
			double y = button.y();
			minecraft.execute(() -> {
				if (MinecraftUtil.getScreen() != null) {
					((MouseHandlerAccessor) minecraft.mouseHandler)
						.controlify$invokeOnMove(minecraft.getWindow().handle(), x, y, 0, 0);
				}
			});
		}
		onMouseInput(button.which());
	}

	@Inject(method = "handleMouseWheelEvent", at = @At(
		value = "INVOKE",
		target = "Lnet/minecraft/client/Minecraft;execute(Ljava/lang/Runnable;)V"
	))
	private void onMouseWheel(SDL_Event event, CallbackInfo ci) {
		onMouseInput(event.wheel().which());
	}

	@Unique
	private void onMouseInput(int which) {
		// Touchscreen input (Steam Deck, ROG Ally, ...) is synthesised by SDL as mouse events from
		// SDL_TOUCH_MOUSEID. Tapping the screen is not a mouse being picked up: keep the current
		// input mode so the controller doesn't get kicked out every time the player taps a GUI.
		if (which == SDLTouch.SDL_TOUCH_MOUSEID) {
			return;
		}
		minecraft.execute(() -> {
			if (Controlify.instance().currentInputMode() != InputMode.MIXED) {
				Controlify.instance().setInputMode(InputMode.KEYBOARD_MOUSE);
			} else {
				Controlify.instance().showCursorTemporarily();
			}
		});
	}
}
//?} else {
/*@Mixin(dev.isxander.controlify.impl.utils.DummyMixinTarget.class)
public class SDLEventHandlerMixin { }
*///?}
