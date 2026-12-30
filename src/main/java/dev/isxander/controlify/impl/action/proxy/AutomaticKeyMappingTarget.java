/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.action.proxy;

import dev.isxander.controlify.impl.action.ActionProxyTarget;
import net.minecraft.client.KeyMapping;

import java.util.function.BooleanSupplier;

/// Drives a key mapping whose mod knows nothing of Controlify, both directly and through key events.
final class AutomaticKeyMappingTarget implements ActionProxyTarget {
	private final KeyMapping keyMapping;
	private final BooleanSupplier canReceiveInput;
	private boolean sourceDown;

	/// @param canReceiveInput whether pressing the mapping's key right now would click it and hold it down.
	///                        Its action may also be live in screens, where a click would otherwise be stored
	///                        and fire once the screen closes.
	AutomaticKeyMappingTarget(KeyMapping keyMapping, BooleanSupplier canReceiveInput) {
		this.keyMapping = keyMapping;
		this.canReceiveInput = canReceiveInput;
	}

	@Override
	public void controlify$click() {
		if (this.canReceiveInput.getAsBoolean()) {
			((ActionProxyTarget) this.keyMapping).controlify$click();
		}
	}

	@Override
	public void controlify$setDown(boolean down) {
		boolean changed = this.sourceDown != down;
		this.sourceDown = down;

		// Before the event, so that its listeners can already poll the mapping.
		((ActionProxyTarget) this.keyMapping).controlify$setDown(down && this.canReceiveInput.getAsBoolean());
		if (changed) {
			KeyEmulationContext.sendKey(this.keyMapping, down);
		}
	}
}
