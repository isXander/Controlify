/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.fabric.mixins;

import org.spongepowered.asm.mixin.Mixin;

//? if >=26.4 {
import com.mojang.blaze3d.platform.InputConstants;
import dev.isxander.controlify.impl.action.proxy.KeyEmulationContext;
import net.fabricmc.fabric.impl.client.keymapping.KeyMappingRegistryImpl;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@SuppressWarnings("UnstableApiUsage")
@Mixin(KeyMappingRegistryImpl.class)
public class KeyMappingRegistryImplMixin {
	/// Fabric API clicks and holds matching mappings itself in screens, which the proxy already does.
	/// Early Fabric API releases for 26.4 don't have this method.
	@Inject(method = "onScreenKey", at = @At("HEAD"), cancellable = true, require = 0)
	private static void ignoreEmulatedKey(InputConstants.Key key, boolean down, CallbackInfo ci) {
		if (key.equals(KeyEmulationContext.KEY)) {
			ci.cancel();
		}
	}
}
//?} else {
/*@Mixin(dev.isxander.controlify.impl.utils.DummyMixinTarget.class)
public class KeyMappingRegistryImplMixin {
}
*///?}
