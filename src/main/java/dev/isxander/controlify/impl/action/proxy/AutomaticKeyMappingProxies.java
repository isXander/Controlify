/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.action.proxy;

import dev.isxander.controlify.api.action.ActionSpec;
import dev.isxander.controlify.api.action.BuiltinActionLayers;
import dev.isxander.controlify.impl.action.ActionSpecRegistryImpl;
import dev.isxander.controlify.impl.action.ControlifyActions;
import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Locale;
import java.util.function.BooleanSupplier;

/// Creates actions for other mods' key mappings. Each loader finds the mappings and decides how to drive them;
/// the action itself is built here because saved bindings rely on both loaders giving it the same ID.
public final class AutomaticKeyMappingProxies {
	private AutomaticKeyMappingProxies() {
	}

	/// Does nothing if a mod excluded the key mapping or proxies it itself.
	///
	/// @param canReceiveInput whether pressing the mapping's key right now would click it and hold it down
	/// @param inGame          whether the key mapping's context relates to gameplay
	/// @param inScreen        whether the key mapping's context relates to screens
	public static void register(
			ActionProxyManagerImpl proxies, KeyMapping keyMapping, Component description,
			BooleanSupplier canReceiveInput, boolean inGame, boolean inScreen
	) {
		if (!proxies.shouldAutomaticallyProxyKeyMapping(keyMapping)) {
			return;
		}
		try {
			String idPath = keyMapping.getName().toLowerCase(Locale.ROOT)
					.replaceAll("[^a-z0-9/._-]", "_").trim();
			Identifier id = Identifier.fromNamespaceAndPath(ControlifyActions.MODDED_ACTION_NAMESPACE, idPath);
			ActionSpecRegistryImpl.INSTANCE.register(ActionSpec.builder()
					.id(id)
					.name(Component.translatable(keyMapping.getName()))
					.description(description.copy().withStyle(ChatFormatting.GRAY))
					.category(keyMapping.getCategory().label())
					.layer(layersFor(inGame, inScreen))
					.build());
			proxies.proxyTarget(id, new AutomaticKeyMappingTarget(keyMapping, canReceiveInput), _ -> false);
		} catch (Exception e) {
			CUtil.LOGGER.error("Failed to automatically register modded action: {}", keyMapping.getName(), e);
		}
	}

	private static Identifier[] layersFor(boolean inGame, boolean inScreen) {
		if (inGame == inScreen) {
			// A custom context that relates to neither could be active in either.
			return new Identifier[]{BuiltinActionLayers.IN_GAME, BuiltinActionLayers.ANY_SCREEN};
		}
		return new Identifier[]{inGame ? BuiltinActionLayers.IN_GAME : BuiltinActionLayers.ANY_SCREEN};
	}
}
