/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.fabric.compat.malilib;

import dev.isxander.controlify.compat.CompatMixinPlugin;

public class MalilibMixinPlugin extends CompatMixinPlugin {
	private static final String DISABLE_GAMEPAD_PROPERTY = "malilib.disable.gamepad";
	private static final String DISABLE_GAMEPAD_ENV = "MALILIB_DISABLE_GAMEPAD";

	/// From 26.3, malilib reads controllers itself, so a button could trigger both a malilib hotkey and an action.
	/// It reads this property once, when its classes load, which is after mixin plugins do.
	/// Players can still turn its support back on by setting either option themselves.
	@Override
	public void onLoad(String mixinPackage) {
		if (System.getProperty(DISABLE_GAMEPAD_PROPERTY) == null && System.getenv(DISABLE_GAMEPAD_ENV) == null) {
			System.setProperty(DISABLE_GAMEPAD_PROPERTY, "true");
		}
	}

	@Override
	protected String getModId() {
		return "malilib";
	}
}
