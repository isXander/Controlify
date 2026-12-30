/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.neoforge.mixins;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.InputConstants;
import dev.isxander.controlify.impl.action.ControllerHeldKeyMapping;
import dev.isxander.controlify.impl.action.proxy.KeyEmulationContext;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyMapping.class)
public class KeyMappingMixin {
	@Shadow
	boolean isDown;

	@ModifyReturnValue(method = "getKey", at = @At("RETURN"))
	private InputConstants.Key reportEmulatedKey(InputConstants.Key original) {
		return KeyEmulationContext.isEmulating((KeyMapping) (Object) this) ? KeyEmulationContext.KEY : original;
	}

	@ModifyReturnValue(method = "getKeyModifier", at = @At("RETURN"))
	private KeyModifier reportNoModifierDuringEmulation(KeyModifier original) {
		return KeyEmulationContext.isEmulating((KeyMapping) (Object) this) ? KeyModifier.NONE : original;
	}

	/// NeoForge also requires the mapping's modifier to be held on the keyboard.
	@ModifyReturnValue(method = "isDown", at = @At("RETURN"))
	private boolean ignoreModifierWhenHeldByController(boolean original) {
		KeyMapping self = (KeyMapping) (Object) this;
		return original || this.isDown
				&& ((ControllerHeldKeyMapping) self).controlify$isHeldByController()
				&& self.getKeyConflictContext().isActive();
	}
}
