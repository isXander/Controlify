/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.utils;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.HolderLookup;

/// Re-resolves a value decoded with a [PlaceholderLookupProvider] against real registries.
///
/// Stands in for vanilla's interface of the same name, which 1.21.1 doesn't have.
public interface RegistryContextSwapper {
	<T> DataResult<T> swapTo(Codec<T> codec, T value, HolderLookup.Provider newContext);
}
