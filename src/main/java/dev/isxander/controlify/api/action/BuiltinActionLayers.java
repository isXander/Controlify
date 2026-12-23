/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.api.action;

import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.resources.ResourceLocation;

/// IDs of Controlify's built-in action layers. Use these directly in {@link ActionSpecBuilder#layer(ResourceLocation...)}.
/// Referencing these constants does not initialize or register layer implementations.
///
/// The built-in stack, from top to bottom:
/// {@link #RADIAL_MENU}, {@link #V_MOUSE_CURSOR}, {@link #CONTAINER}, {@link #REGULAR_SCREEN},
/// {@link #ANY_SCREEN}, {@link #IN_GAME}.
/// Use these as anchors with {@link ActionLayerRegistry.Builder#above(ResourceLocation)} and
/// {@link ActionLayerRegistry.Builder#below(ResourceLocation)}.
///
/// Every layer between {@link #RADIAL_MENU} and {@link #REGULAR_SCREEN} requires {@link #ANY_SCREEN},
/// so none of them ever competes with {@link #IN_GAME} for an input.
public final class BuiltinActionLayers {
	/// A world is loaded. Overlay, at the bottom; hidden whenever a screen is open.
	public static final ResourceLocation IN_GAME = CUtil.rl("in_game");
	/// Any screen is open. Blocking, so gameplay layers below it receive nothing.
	public static final ResourceLocation ANY_SCREEN = CUtil.rl("screen");
	/// A screen is open and the virtual mouse is off. Transparent.
	public static final ResourceLocation REGULAR_SCREEN = CUtil.rl("regular_screen");
	/// A container screen is open. Transparent.
	public static final ResourceLocation CONTAINER = CUtil.rl("container");
	/// The virtual mouse is on. Transparent.
	public static final ResourceLocation V_MOUSE_CURSOR = CUtil.rl("vmouse_cursor");
	/// The radial menu is open. Overlay, so its inputs shadow the screen layers below.
	public static final ResourceLocation RADIAL_MENU = CUtil.rl("radial_menu");

	private BuiltinActionLayers() {
	}
}
