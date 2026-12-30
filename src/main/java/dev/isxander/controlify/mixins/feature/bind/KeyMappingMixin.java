/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.feature.bind;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.InputConstants;
import dev.isxander.controlify.impl.action.ActionProxyTarget;
import dev.isxander.controlify.impl.action.ControllerHeldKeyMapping;
import dev.isxander.controlify.impl.action.proxy.KeyEmulationContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyMapping.class)
public class KeyMappingMixin implements ActionProxyTarget, ControllerHeldKeyMapping {
	@Shadow
	private int clickCount;

	@Shadow
	private boolean isDown;

	@Unique
	private boolean controlify$heldByController;

	@Override
	public void controlify$click() {
		this.clickCount++;
	}

	@Override
	public void controlify$setDown(boolean down) {
		this.isDown = down;
		this.controlify$heldByController = down;
	}

	@Override
	public boolean controlify$isHeldByController() {
		return this.controlify$heldByController;
	}

	// The key field is left alone during emulation, or an options save in the meantime would write the emulated key.

	@ModifyReturnValue(method = "matches(Lnet/minecraft/client/input/KeyEvent;)Z", at = @At("RETURN"))
	private boolean matchEmulatedKeyEvent(boolean original, KeyEvent event) {
		return this.controlify$isEmulating() ? event.key() == KeyEmulationContext.KEY.getValue() : original;
	}

	//? if >=26.2 {
	@ModifyReturnValue(method = "matches(Lcom/mojang/blaze3d/platform/InputConstants$Key;)Z", at = @At("RETURN"))
	private boolean matchEmulatedKey(boolean original, InputConstants.Key key) {
		return this.controlify$isEmulating() ? key.equals(KeyEmulationContext.KEY) : original;
	}
	//?}

	@ModifyReturnValue(method = "isUnbound", at = @At("RETURN"))
	private boolean isBoundDuringEmulation(boolean original) {
		return original && !this.controlify$isEmulating();
	}

	@Unique
	private boolean controlify$isEmulating() {
		return KeyEmulationContext.isEmulating((KeyMapping) (Object) this);
	}
}
