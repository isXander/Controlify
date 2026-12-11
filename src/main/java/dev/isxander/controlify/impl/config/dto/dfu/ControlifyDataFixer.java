/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.config.dto.dfu;

import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.DataFixerBuilder;
import dev.isxander.controlify.impl.config.dto.dfu.fixes.*;
import dev.isxander.controlify.impl.config.settings.GlobalSettings;
import dev.isxander.controlify.impl.config.settings.profile.ProfileSettings;

public final class ControlifyDataFixer {
	public static final int CURRENT_VERSION = 17;

	public static DataFixer getFixer() {
		return ProductionFixerHolder.FIXER;
	}

	public static DataFixer createFixer(ProfileSettings profileDefaults) {
		return createFixer(GlobalSettings.defaults(), profileDefaults);
	}

	private static DataFixer createFixer() {
		return createFixer(GlobalSettings.defaults(), ProfileSettings.createDefault());
	}

	private static DataFixer createFixer(GlobalSettings globalDefaults, ProfileSettings profileDefaults) {
		var builder = new DataFixerBuilder(CURRENT_VERSION);

		var v0 = builder.addSchema(0, ControlifySchemas.V0::new);

		var v1 = builder.addSchema(1, ControlifySchemas.V1::new);
		builder.addFixer(new TheHolyMigrationFix(v1, globalDefaults, profileDefaults));

		var v2 = builder.addSchema(2, ControlifySchemas.V2::new);
		builder.addFixer(new AnalogueMovementWhitelistFix(v2));
		builder.addFixer(new HorizontalLookInvertFix(v2));

		var v3 = builder.addSchema(3, ControlifySchemas.V3::new);
		var v6 = builder.addSchema(6, ControlifySchemas.V6::new);
		builder.addFixer(new DualsenseConfigFix(v6, profileDefaults));

		// v7
		var v7 = builder.addSchema(7, ControlifySchemas.V7::new);
		builder.addFixer(new GuideGuiScaleFix(v7, profileDefaults));

		// v8
		var v8 = builder.addSchema(8, ControlifySchemas.V8::new);
		builder.addFixer(new GeneratedBindingIdsFix(v8));
		builder.addFixer(new RadialMenuActionsFix(v8));

		var v9 = builder.addSchema(9, ControlifySchemas.V9::new);
		builder.addFixer(new GyroLowPassFix(v9, profileDefaults));

		var v10 = builder.addSchema(10, ControlifySchemas.V10::new);
		builder.addFixer(new RemoveRelativeGyroFix(v10));

		var v11 = builder.addSchema(11, ControlifySchemas.V11::new);
		builder.addFixer(new LogicalInputBindingsFix(v11));

		var v12 = builder.addSchema(12, ControlifySchemas.V12::new);
		builder.addFixer(new DeviceInputFormatFix(v12));

		var v13 = builder.addSchema(13, ControlifySchemas.V13::new);
		builder.addFixer(new GestureTimingsFix(v13, profileDefaults));
		builder.addFixer(new DeadzoneDimensionsFix(v13));

		var v14 = builder.addSchema(14, ControlifySchemas.V14::new);
		builder.addFixer(new InitialiseSteamApiFix(v14));
		builder.addFixer(new LedEffectsFix(v14, profileDefaults));
		builder.addFixer(new RemoveGlobalGuideScaleFix(v14));

		var v15 = builder.addSchema(15, ControlifySchemas.V15::new);
		builder.addFixer(new BindingListsFix(v15));
		builder.addFixer(new GyroReworkFix(v15));
		builder.addFixer(new XboxControllerTypeFix(v15));

		var v16 = builder.addSchema(16, ControlifySchemas.V16::new);
		builder.addFixer(new SteamApiModeFix(v16, globalDefaults));

		var v17 = builder.addSchema(17, ControlifySchemas.V17::new);
		builder.addFixer(new ToggleActionsFix(v17));

		return builder.build().fixer();
	}

	private ControlifyDataFixer() {
	}

	private static final class ProductionFixerHolder {
		private static final DataFixer FIXER = createFixer();
	}
}
