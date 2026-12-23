/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.feature.screenop.impl.elements;

import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.controller.ControllerImpl;
import dev.isxander.controlify.impl.screenop.ScreenRuntime;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractWidget.class)
public class AbstractWidgetMixin {
	// 1.21.1: NeoForge changes the onClick call that follows to a different overload, so return before it instead of wrapping it
	@Inject(
			method = "mouseClicked",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/gui/components/AbstractWidget;playDownSound(Lnet/minecraft/client/sounds/SoundManager;)V",
					shift = At.Shift.AFTER
			),
			cancellable = true
	)
	private void openKeyboardInVmouseMode(CallbackInfoReturnable<Boolean> cir) {
		assert MinecraftUtil.getScreen() != null;

		Controlify controlify = Controlify.instance();
		ControllerImpl controller = controlify.getCurrentController().orElse(null);

		if (controller != null && ScreenRuntime.virtualMouse().map(mouse -> mouse.isEnabled()).orElse(false)) {
			var context = ScreenRuntime.current();
			if (context != null && context.tryOpenKeyboard(controller, (AbstractWidget) (Object) this)) {
				cir.setReturnValue(true);
			}
		}
	}
}
