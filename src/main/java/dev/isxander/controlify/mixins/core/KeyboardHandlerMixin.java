/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.core;

import org.spongepowered.asm.mixin.Mixin;

//? if <26.3 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.api.InputMode;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.*;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {
	@Shadow @Final private Minecraft minecraft;

	@WrapOperation(
			method = "setup",
			at = @At(
					value = "INVOKE",
					target = "Lcom/mojang/blaze3d/platform/InputConstants;setupKeyboardCallbacks(JLorg/lwjgl/glfw/GLFWKeyCallbackI;Lorg/lwjgl/glfw/GLFWCharModsCallbackI;)V"
			)
	)
	private void wrapKeyboardEvents(
			long window,
			GLFWKeyCallbackI keyPressCallback,
			GLFWCharModsCallbackI charTypedCallback,
			Operation<Void> original
	) {
		original.call(
				window,
				(GLFWKeyCallbackI) (w, k, s, a, m) -> {
					onKeyboardInput();
					keyPressCallback.invoke(w, k, s, a, m);
				},
				(GLFWCharModsCallbackI) (w, c, m) -> {
					onKeyboardInput();
					charTypedCallback.invoke(w, c, m);
				}
		);
	}

	@Unique private void onKeyboardInput() {
		minecraft.execute(() -> {
			if (Controlify.instance().currentInputMode() != InputMode.MIXED) {
				Controlify.instance().setInputMode(InputMode.KEYBOARD_MOUSE);
			}
		});
	}
}
//?} else {
/*@Mixin(dev.isxander.controlify.impl.utils.DummyMixinTarget.class)
public class KeyboardHandlerMixin {
}
*///?}
