/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.driver.steam;

import dev.isxander.controlify.impl.utils.CUtil;
import dev.isxander.steam.SteamApi;
import dev.isxander.steam.ffm.SteamApiFfm;
import org.jspecify.annotations.Nullable;

/// Steam API initialization is required when the game is launched
/// without Steam launching it. This is because without initialization,
/// the Steam Client forces keyboard/mouse emulation for Steam Controller/Deck.
public final class SteamHelper {
	/// 480 is Spacewar, an internal "testing" app id with all features enabled.
	private static final int SPACEWAR_APP_ID = 480;

	private static LaunchContext launchContext;
	private static @Nullable Boolean steamRunning;
	private static boolean initialised;

	private SteamHelper() {
	}

	public enum LaunchContext {
		/// Launched as a non-Steam shortcut: Steam already knows a game is running. Nothing to do.
		STEAM_SHORTCUT,
		/// Launched by a Steam app, such as a launcher distributed on Steam. Initialised under its app id.
		STEAM_APP,
		/// Launched outside Steam. Initialising means identifying as Spacewar, so the user decides.
		OUTSIDE_STEAM,
	}

	public static synchronized LaunchContext launchContext() {
		if (launchContext == null) {
			launchContext = detectLaunchContext();
		}
		return launchContext;
	}

	private static LaunchContext detectLaunchContext() {
		String steamGameIdStr = System.getenv("SteamGameId");
		if (steamGameIdStr == null) {
			return LaunchContext.OUTSIDE_STEAM;
		}

		try {
			long steamGameId = Long.parseUnsignedLong(steamGameIdStr);
			boolean isShortcut = ((steamGameId >>> 24) & 0xFF) == 0x2;
			return isShortcut ? LaunchContext.STEAM_SHORTCUT : LaunchContext.STEAM_APP;
		} catch (NumberFormatException e) {
			CUtil.LOGGER.error("Malformed SteamGameId '{}', not initialising Steam API", steamGameIdStr);
			return LaunchContext.STEAM_SHORTCUT;
		}
	}

	/// Whether Steam launched the game intending it to use Steam Input. Steam sets these variables
	/// for that, and [dev.isxander.controlify.impl.driver.sdl.SDLNativesLoader] overrides them when
	/// bypassing Steam Input. Java's environment is a snapshot from process start, so this still
	/// sees them after SDL has unset them.
	public static boolean steamProvidedSteamInput() {
		return System.getenv("SDL_GAMECONTROLLER_IGNORE_DEVICES") != null
				|| System.getenv("SDL_GAMECONTROLLER_ALLOW_STEAM_VIRTUAL_GAMEPAD") != null;
	}

	public static synchronized boolean isSteamRunning() {
		if (steamRunning == null) {
			try {
				steamRunning = new SteamApiFfm().SteamAPI_IsSteamRunning();
			} catch (Throwable e) {
				// unsupported platform or missing natives
				CUtil.LOGGER.error("Failed to check whether Steam is running", e);
				steamRunning = false;
			}
		}
		return steamRunning;
	}

	/// Initialises the Steam API for the current [LaunchContext], at most once per session.
	/// Never throws: a Steam failure must not affect the game.
	public static synchronized void initializeSteam() {
		if (initialised) {
			return;
		}
		initialised = true;

		try {
			initializeSteamUnsafe();
		} catch (Throwable e) {
			CUtil.LOGGER.error("Failed to initialise Steam API", e);
		}
	}

	private static void initializeSteamUnsafe() {
		LaunchContext context = launchContext();
		if (context == LaunchContext.STEAM_SHORTCUT) {
			return;
		}

		if (!isSteamRunning()) {
			CUtil.LOGGER.log("Steam is not running, skipping Steam API initialisation");
			return;
		}

		// the app id must be set (via the environment) before the natives are first used
		SteamApi steam = context == LaunchContext.OUTSIDE_STEAM
				? new SteamApiFfm(SPACEWAR_APP_ID)
				: new SteamApiFfm();

		var errorMessage = new String[1];
		int res = steam.SteamAPI_InitFlat(errorMessage);
		if (res == SteamApi.k_ESteamAPIInitResult_OK) {
			CUtil.LOGGER.log("Successfully initialised Steam API ({})", context);
		} else if (res == SteamApi.k_ESteamAPIInitResult_NoSteamClient) {
			CUtil.LOGGER.log("Steam is not running, skipping Steam API initialisation");
		} else {
			CUtil.LOGGER.error("Failed to initialise Steam API: {} / {}", res, errorMessage[0]);
		}
	}
}
