/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.api.controller.input;

import dev.isxander.controlify.api.action.Action;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

/// Public input capabilities and current actions of a controller.
@ApiStatus.NonExtendable
public interface InputComponent {
	/// Null when unavailable. Resolve again after profile changes, which can replace actions.
	@Nullable Action getAction(ResourceLocation actionId);

	boolean isGamepad();
}
