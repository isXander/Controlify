/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.utils;

import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.function.Function;

/// Caches one value for the last context it was computed with.
///
/// Stands in for vanilla's class of the same name, which 1.21.1 doesn't have. The context is held
/// weakly, since a 1.21.1 level can't clear the slot when it closes.
public final class CacheSlot<C, D> {
	private final Function<C, D> operation;
	private WeakReference<C> context = new WeakReference<>(null);
	private @Nullable D value;

	public CacheSlot(Function<C, D> operation) {
		this.operation = operation;
	}

	public D compute(C context) {
		if (this.value != null && this.context.refersTo(context)) {
			return this.value;
		}

		D newValue = this.operation.apply(context);
		this.value = newValue;
		this.context = new WeakReference<>(context);
		return newValue;
	}

	public void clear() {
		this.value = null;
		this.context.clear();
	}
}
