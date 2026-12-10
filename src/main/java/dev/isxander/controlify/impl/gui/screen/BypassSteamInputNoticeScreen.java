/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.gui.screen;

import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.config.settings.GlobalSettings;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/// Shown once when Steam launched the game with Steam Input but Controlify bypasses it,
/// so people who want to remap in Steam Input know why it has no effect.
public class BypassSteamInputNoticeScreen extends ConfirmScreen {
	public BypassSteamInputNoticeScreen(Screen nextScreen) {
		super(keepBypassing -> {
			var controlify = Controlify.instance();
			GlobalSettings globalSettings = controlify.config().getSettings().globalSettings();
			globalSettings.seenBypassSteamInputNotice = true;
			globalSettings.bypassSteamInput = keepBypassing;
			controlify.config().saveSafely();

			MinecraftUtil.setScreen(nextScreen);
		},
				Component.translatable("controlify.bypass_steam_input_notice.title"),
				Component.translatable("controlify.bypass_steam_input_notice.desc"),
				Component.translatable("controlify.bypass_steam_input_notice.keep"),
				Component.translatable("controlify.bypass_steam_input_notice.use_steam_input")
		);
	}
}
