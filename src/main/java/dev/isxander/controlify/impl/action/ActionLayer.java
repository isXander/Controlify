/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.action;

import dev.isxander.controlify.api.action.ActionLayerMode;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;
import java.util.function.Predicate;

/// Internal layer definition; the public API exposes its identifier and registration parameters only.
///
/// @param requires layers that are always active while this one is
public record ActionLayer(ResourceLocation id, ActionLayerMode mode, Predicate<Minecraft> isActive, Set<ResourceLocation> requires) {
	public ActionLayer {
		requires = Set.copyOf(requires);
	}

	public ActionLayer(ResourceLocation id, ActionLayerMode mode, Predicate<Minecraft> isActive) {
		this(id, mode, isActive, Set.of());
	}
}
