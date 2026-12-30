/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.action.proxy;

import com.mojang.blaze3d.platform.InputConstants;
import dev.isxander.controlify.impl.utils.KeyEvents;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import dev.isxander.controlify.mixins.feature.bind.KeyboardHandlerInvoker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import org.jspecify.annotations.Nullable;

/// Sends key events on behalf of a key mapping, for mods that compare raw key events with the mapping's bound key
/// instead of polling the mapping. While an event is being sent, that one mapping reports being bound to {@link #KEY}.
///
/// The real key isn't sent because the mapping may be unbound, and other mappings may share its key.
public final class KeyEmulationContext {
	/// A key that no keyboard has, so nothing else reacts to it. It must stay within the range that polling accepts,
	/// because mods may poll the key a mapping reports: SDL's state array has 512 entries, and GLFW takes 32 to 348.
	//? if >=26.3 {
	public static final InputConstants.Key KEY = InputConstants.Type.KEYBOARD.getOrCreate(511);
	//?} else {
	//public static final InputConstants.Key KEY = InputConstants.Type.KEYSYM.getOrCreate(200);
	//?}

	private static @Nullable KeyMapping emulating;

	private KeyEmulationContext() {
	}

	/// Whether the mapping should currently claim to be bound to {@link #KEY}.
	public static boolean isEmulating(KeyMapping keyMapping) {
		return emulating == keyMapping;
	}

	/// Sends a press or release through Minecraft's keyboard handler, where every mod's key events originate.
	/// This doesn't click or hold the mapping, as neither the game nor Fabric API can look it up by {@link #KEY}.
	public static void sendKey(KeyMapping keyMapping, boolean down) {
		if (MinecraftUtil.getScreen() instanceof KeyBindsScreen screen && screen.selectedKey != null) {
			// The player would end up bound to the emulated key.
			return;
		}

		Minecraft minecraft = Minecraft.getInstance();
		runAs(keyMapping, () -> ((KeyboardHandlerInvoker) minecraft.keyboardHandler).controlify$keyPress(
				minecraft.getWindow().handle(),
				down ? InputConstants.PRESS : InputConstants.RELEASE,
				KeyEvents.of(KEY.getValue(), 0, 0)
		));
	}

	/// Makes every mapping report its real key, such as while they are being saved.
	public static void suspend(Runnable action) {
		runAs(null, action);
	}

	private static void runAs(@Nullable KeyMapping keyMapping, Runnable action) {
		// An emulated event can cause another, so restore rather than clear.
		KeyMapping previous = emulating;
		emulating = keyMapping;
		try {
			action.run();
		} finally {
			emulating = previous;
		}
	}
}
