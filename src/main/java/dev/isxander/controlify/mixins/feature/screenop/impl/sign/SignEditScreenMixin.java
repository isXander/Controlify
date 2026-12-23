/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.feature.screenop.impl.sign;

import net.minecraft.client.gui.screens.inventory.HangingSignEditScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import org.spongepowered.asm.mixin.Mixin;

//? if <26.4 {
import dev.isxander.controlify.impl.screenop.behaviours.vanilla.SignEditingBehaviour;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//?}

@Mixin({SignEditScreen.class, HangingSignEditScreen.class})
public class SignEditScreenMixin {

	// 26.4 moves the sign above the keyboard in AbstractSignEditScreenMixin, which covers hanging signs too
	//? if <26.4 {
	@Inject(method = "offsetSign", at = @At("TAIL"))
	private void modifySignY(GuiGraphics graphics, BlockState state, CallbackInfo ci) {
		graphics.pose().translate(0, -calculateOverlap(), 0);
	}
	//?}


	//? if <26.4 {
	@Unique private float calculateOverlap() {
		var keyboard = ((SignEditingBehaviour.Access) this).controlify$getKeyboard();
		if (keyboard == null) return 0;

		float original = 90f;

		float keyboardStart = keyboard.getY();
		float signEnd = original + 90;
		return Math.max(0, signEnd - keyboardStart);
	}
	//?}

}
