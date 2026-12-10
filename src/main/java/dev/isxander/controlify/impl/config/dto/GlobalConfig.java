/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.config.dto;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.isxander.controlify.impl.driver.steam.SteamApiMode;
import dev.isxander.controlify.impl.reacharound.ReachAroundMode;

import java.util.List;

public record GlobalConfig(
		List<String> virtualMouseScreens,
		boolean mixedInput,
		boolean outOfFocusInput,
		ReachAroundMode reachAround,
		boolean allowServerRumble,
		boolean extraUiSounds,
		boolean notifyLowBattery,
		boolean alwaysAllowKeyboardMovement,
		List<String> analogueMovementWhitelist,
		List<String> seenServers,
		boolean showSplitscreenAd,
		int preferredProfile,
		SteamApiMode steamApiSpacewar,
		boolean bypassSteamInput,
		boolean seenBypassSteamInputNotice
) {
	public static final Codec<GlobalConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.list(Codec.STRING).fieldOf("virtual_mouse_screens").forGetter(GlobalConfig::virtualMouseScreens),
			Codec.BOOL.fieldOf("mixed_input").forGetter(GlobalConfig::mixedInput),
			Codec.BOOL.fieldOf("out_of_focus_input").forGetter(GlobalConfig::outOfFocusInput),
			ReachAroundMode.CODEC.fieldOf("reach_around").forGetter(GlobalConfig::reachAround),
			Codec.BOOL.fieldOf("allow_server_rumble").forGetter(GlobalConfig::allowServerRumble),
			Codec.BOOL.fieldOf("extra_ui_sounds").forGetter(GlobalConfig::extraUiSounds),
			Codec.BOOL.fieldOf("notify_low_battery").forGetter(GlobalConfig::notifyLowBattery),
			Codec.BOOL.fieldOf("keyboard_movement").forGetter(GlobalConfig::alwaysAllowKeyboardMovement),
			Codec.list(Codec.STRING).fieldOf("analogue_movement_whitelist").forGetter(GlobalConfig::analogueMovementWhitelist),
			Codec.list(Codec.STRING).fieldOf("seen_servers").forGetter(GlobalConfig::seenServers),
			Codec.BOOL.fieldOf("show_splitscreen_ad").forGetter(GlobalConfig::showSplitscreenAd),
			Codec.INT.optionalFieldOf("preferred_profile", 0).forGetter(GlobalConfig::preferredProfile),
			SteamApiMode.CODEC.fieldOf("steam_api_spacewar").forGetter(GlobalConfig::steamApiSpacewar),
			Codec.BOOL.fieldOf("bypass_steam_input").forGetter(GlobalConfig::bypassSteamInput),
			Codec.BOOL.fieldOf("seen_bypass_steam_input_notice").forGetter(GlobalConfig::seenBypassSteamInputNotice)
	).apply(instance, GlobalConfig::new));
}
