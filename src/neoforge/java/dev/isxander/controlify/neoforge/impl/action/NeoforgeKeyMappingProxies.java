/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.neoforge.impl.action;

import dev.isxander.controlify.api.ControlifyEntrypoint;
import dev.isxander.controlify.impl.action.proxy.ActionProxyManagerImpl;
import dev.isxander.controlify.impl.action.proxy.AutomaticKeyMappingProxies;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import dev.isxander.controlify.neoforge.impl.platform.VanillaKeyMappingHolder;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

import java.util.Arrays;
import java.util.List;

/// Creates actions for key mappings registered through NeoForge.
public class NeoforgeKeyMappingProxies implements ControlifyEntrypoint {
	@Override
	public void onControlifyInitialize() {
		ActionProxyManagerImpl.Events.REGISTER_AUTOMATIC_PROXIES.subscribeForever(proxies -> {
			for (KeyMapping keyMapping : findModdedKeyMappings()) {
				IKeyConflictContext context = keyMapping.getKeyConflictContext();
				AutomaticKeyMappingProxies.register(
						proxies, keyMapping,
						Component.translatable("controlify.custom_binding.neoforge_description"),
						() -> canReceiveInput(keyMapping),
						conflicts(context, KeyConflictContext.IN_GAME), conflicts(context, KeyConflictContext.GUI)
				);
			}
		});
	}

	private static List<KeyMapping> findModdedKeyMappings() {
		Options options = Minecraft.getInstance().options;
		List<KeyMapping> vanilla = Arrays.asList(((VanillaKeyMappingHolder) options).controlify$getVanillaKeys());
		return Arrays.stream(options.keyMappings)
				.filter(keyMapping -> !vanilla.contains(keyMapping))
				.toList();
	}

	private static boolean conflicts(IKeyConflictContext left, IKeyConflictContext right) {
		return left.conflicts(right) || right.conflicts(left);
	}

	private static boolean canReceiveInput(KeyMapping keyMapping) {
		// NeoForge never clicks or holds mappings while a screen is open, whatever their context.
		// Mods read the key events themselves there.
		return MinecraftUtil.getScreen() == null && keyMapping.getKeyConflictContext().isActive();
	}
}
