/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.fabric.mixins;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.InputConstants;
import dev.isxander.controlify.impl.action.proxy.KeyEmulationContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyMappingHelper.class)
public class KeyMappingHelperMixin {
	@ModifyReturnValue(method = "getBoundKeyOf", at = @At("RETURN"))
	private static InputConstants.Key reportEmulatedKey(InputConstants.Key original, KeyMapping keyMapping) {
		return KeyEmulationContext.isEmulating(keyMapping) ? KeyEmulationContext.KEY : original;
	}
}
