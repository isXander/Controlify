/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.action;

/// Implemented by every key mapping.
public interface ControllerHeldKeyMapping {
	/// Whether a controller is holding this key mapping down.
	boolean controlify$isHeldByController();
}
