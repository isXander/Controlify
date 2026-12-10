/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.config.dto.dfu.fixes;

import com.mojang.datafixers.DSL;
import com.mojang.datafixers.DataFix;
import com.mojang.datafixers.TypeRewriteRule;
import com.mojang.datafixers.schemas.Schema;
import com.mojang.serialization.Dynamic;
import dev.isxander.controlify.impl.config.dto.dfu.ControlifyTypeReferences;
import dev.isxander.controlify.impl.config.settings.GlobalSettings;
import dev.isxander.controlify.impl.driver.steam.SteamApiMode;

/// Replaces the `initialise_steam_api` boolean with the `steam_api_spacewar` [SteamApiMode],
/// which now only covers launches outside Steam, and adds `bypass_steam_input` and
/// `seen_bypass_steam_input_notice`.
///
/// `true` was the old default, so it can't be told apart from a deliberate choice: it becomes
/// [SteamApiMode#ASK] so everyone is asked once. `false` was a deliberate choice and is kept.
public final class SteamApiModeFix extends DataFix {
	private final GlobalSettings globalDefaults;

	public SteamApiModeFix(Schema outputSchema, GlobalSettings globalDefaults) {
		super(outputSchema, true);
		this.globalDefaults = globalDefaults;
	}

	@Override
	protected TypeRewriteRule makeRule() {
		var type = getInputSchema().getType(ControlifyTypeReferences.SHARED_CONFIG);

		return fixTypeEverywhereTyped(
				"Controlify: spacewar steam api mode and bypass steam input global settings",
				type,
				typed -> typed.update(DSL.remainderFinder(), this::rewrite)
		);
	}

	private <T> Dynamic<T> rewrite(Dynamic<T> root) {
		Dynamic<T> global = root.get("global").orElseEmptyMap();

		SteamApiMode mode = global.get("initialise_steam_api").asBoolean(true)
				? SteamApiMode.ASK
				: SteamApiMode.DISABLED;
		global = global.remove("initialise_steam_api")
				.set("steam_api_spacewar", root.createString(mode.getSerializedName()));

		if (global.get("bypass_steam_input").result().isEmpty()) {
			global = global.set("bypass_steam_input", root.createBoolean(globalDefaults.bypassSteamInput));
		}
		if (global.get("seen_bypass_steam_input_notice").result().isEmpty()) {
			global = global.set("seen_bypass_steam_input_notice", root.createBoolean(globalDefaults.seenBypassSteamInputNotice));
		}

		return root.set("global", global);
	}
}
