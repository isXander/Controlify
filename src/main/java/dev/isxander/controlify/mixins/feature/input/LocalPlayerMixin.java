/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.feature.input;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.isxander.controlify.impl.ingame.DualInput;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {
	@Shadow public Input input;

	/// 1.21.1 reads the sprint key mapping directly instead of a sprint flag on the player's input,
	/// once for double-tap sprinting and once for holding the key.
	@Definition(id = "keySprint", field = "Lnet/minecraft/client/Options;keySprint:Lnet/minecraft/client/KeyMapping;")
	@Definition(id = "isDown", method = "Lnet/minecraft/client/KeyMapping;isDown()Z")
	@Expression("?.keySprint.isDown()")
	@ModifyExpressionValue(method = "aiStep", at = @At("MIXINEXTRAS:EXPRESSION"), require = 2)
	private boolean useControllerSprint(boolean keyDown) {
		return keyDown || (this.input instanceof DualInput dualInput && dualInput.sprinting);
	}
}
