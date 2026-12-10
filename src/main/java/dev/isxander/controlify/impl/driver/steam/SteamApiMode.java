/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.driver.steam;

import com.mojang.serialization.Codec;
import dev.isxander.yacl3.api.NameableEnum;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.NonNull;

/// Whether Controlify initialises the Steam API as Spacewar when the game was not launched through Steam.
/// Other launch contexts never need asking; see [SteamHelper.LaunchContext].
public enum SteamApiMode implements NameableEnum, StringRepresentable {
	/// Ask through a setup wizard the first time it would matter.
	ASK,
	ENABLED,
	DISABLED;

	public static final Codec<SteamApiMode> CODEC = StringRepresentable.fromEnum(SteamApiMode::values);

	private final Component displayName;

	SteamApiMode() {
		this.displayName = Component.translatable("controlify.steam_api_mode." + this.getSerializedName());
	}

	@Override
	public Component getDisplayName() {
		return displayName;
	}

	@Override
	public @NonNull String getSerializedName() {
		return this.name().toLowerCase();
	}
}
