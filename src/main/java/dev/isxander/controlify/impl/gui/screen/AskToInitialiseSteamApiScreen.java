/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.gui.screen;

import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.driver.steam.SteamApiMode;
import dev.isxander.controlify.impl.driver.steam.SteamHelper;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/// Asks whether to initialise the Steam API, explaining why Steam will show "Spacewar".
public class AskToInitialiseSteamApiScreen extends ConfirmScreen {
	public AskToInitialiseSteamApiScreen(Screen nextScreen) {
		super(initialise -> {
			var controlify = Controlify.instance();
			controlify.config().getSettings().globalSettings().steamApiSpacewar =
					initialise ? SteamApiMode.ENABLED : SteamApiMode.DISABLED;
			controlify.config().saveSafely();

			if (initialise) {
				SteamHelper.initializeSteam();
			}

			MinecraftUtil.setScreen(nextScreen);
		},
				Component.translatable("controlify.steam_api_prompt.title"),
				Component.translatable("controlify.steam_api_prompt.desc"),
				Component.translatable("controlify.steam_api_prompt.yes"),
				Component.translatable("controlify.steam_api_prompt.no")
		);
	}
}
