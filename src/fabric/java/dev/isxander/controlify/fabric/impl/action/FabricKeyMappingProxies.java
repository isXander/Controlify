/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.fabric.impl.action;

import dev.isxander.controlify.api.ControlifyEntrypoint;
import dev.isxander.controlify.fabric.mixins.KeyBindingRegistryImplAccessor;
import dev.isxander.controlify.impl.action.proxy.ActionProxyManagerImpl;
import dev.isxander.controlify.impl.action.proxy.AutomaticKeyMappingProxies;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

/// Creates actions for key mappings registered through Fabric API.
public class FabricKeyMappingProxies implements ControlifyEntrypoint {
	@Override
	public void onControlifyInitialize() {
		ActionProxyManagerImpl.Events.REGISTER_AUTOMATIC_PROXIES.subscribeForever(proxies -> {
			for (KeyMapping keyMapping : KeyBindingRegistryImplAccessor.getCustomKeys()) {
				AutomaticKeyMappingProxies.register(
						proxies, keyMapping,
						Component.translatable("controlify.custom_binding.vanilla_description"),
						() -> canReceiveInput(keyMapping),
						isInGame(keyMapping), isInScreen(keyMapping)
				);
			}
		});
	}

	private static boolean isInGame(KeyMapping keyMapping) {
		//? if >=26.4 {
		if (KeyMappingContexts.SUPPORTED) {
			return KeyMappingContexts.Lookup.isInGame(keyMapping);
		}
		//?}
		return true;
	}

	private static boolean isInScreen(KeyMapping keyMapping) {
		//? if >=26.4 {
		if (KeyMappingContexts.SUPPORTED) {
			return KeyMappingContexts.Lookup.isInScreen(keyMapping);
		}
		//?}
		// Without a context, there's no telling whether the mod also reads the key in screens. Its action must
		// at least outlive a screen opening, or menus that stay open while the key is held would close at once.
		return true;
	}

	private static boolean canReceiveInput(KeyMapping keyMapping) {
		//? if >=26.4 {
		if (KeyMappingContexts.SUPPORTED) {
			return KeyMappingContexts.Lookup.isActive(keyMapping);
		}
		//?}
		return MinecraftUtil.getScreen() == null;
	}
}
