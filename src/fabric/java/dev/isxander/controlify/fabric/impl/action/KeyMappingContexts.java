/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.fabric.impl.action;

//? if >=26.4 {
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.impl.client.keymapping.KeyMappingExtensions;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/// Kept apart because early Fabric API releases for 26.4 don't have key mapping contexts.
/// Check {@link #SUPPORTED} on the outside before touching anything in {@link Lookup}.
@SuppressWarnings("UnstableApiUsage")
final class KeyMappingContexts {
	static final boolean SUPPORTED = isSupported();

	private KeyMappingContexts() {
	}

	private static boolean isSupported() {
		try {
			Class.forName("net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext",
					false, KeyMappingContexts.class.getClassLoader());
			return true;
		} catch (ClassNotFoundException e) {
			return false;
		}
	}

	static final class Lookup {
		private Lookup() {
		}

		static boolean isInGame(KeyMapping keyMapping) {
			return KeyMappingContext.conflicts(KeyMappingContext.of(keyMapping), KeyMappingContext.IN_GAME);
		}

		static boolean isInScreen(KeyMapping keyMapping) {
			// Mappings registered without a context report the in-game one, but mods may still read their key in screens.
			return ((KeyMappingExtensions) keyMapping).fabric_getContext() == null
					|| KeyMappingContext.conflicts(KeyMappingContext.of(keyMapping), KeyMappingContext.IN_SCREEN);
		}

		/// Mappings registered without a context report the in-game one, which matches how vanilla treats them.
		static boolean isActive(KeyMapping keyMapping) {
			return KeyMappingContext.of(keyMapping).isActive(Minecraft.getInstance());
		}
	}
}
//?}
