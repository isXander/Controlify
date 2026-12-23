/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.contextual;

import com.mojang.serialization.Codec;
import dev.isxander.controlify.impl.utils.codec.CExtraCodecs;
import net.minecraft.resources.ResourceLocation;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public record FactDefinition(
		ResourceLocation id,
		ContextualPredicate predicate
) {
	public static final Codec<List<FactDefinition>> LIST_CODEC = Codec.unboundedMap(ResourceLocation.CODEC, CExtraCodecs.withoutPartial(ContextualPredicate.CODEC))
			.xmap(
					map -> map.entrySet().stream()
							.map(entry -> new FactDefinition(entry.getKey(), entry.getValue()))
							.toList(),
					defs -> defs.stream()
							.collect(Collectors.toMap(
									FactDefinition::id,
									FactDefinition::predicate,
									(first, second) -> second,
									LinkedHashMap::new
							))
			);

	/// Stacks this definition on top of the same fact's definition from a lower-priority pack.
	///
	/// A reference to the fact's own ID means its value from the layer below, so it is swapped for the
	/// lower definition's predicate. A definition that doesn't reference itself replaces the lower one.
	/// With no lower definition, the reference is left alone and reads the contributed value.
	public FactDefinition layeredOver(@Nullable FactDefinition lower) {
		if (lower == null) {
			return this;
		}
		return new FactDefinition(id(), predicate().replaceFact(id(), lower.predicate()));
	}

	public static Map<ResourceLocation, FactDefinition> toMap(List<FactDefinition> list) {
		return list.stream()
				.collect(Collectors.toMap(
						FactDefinition::id,
						Function.identity(),
						(first, second) -> second,
						LinkedHashMap::new
				));
	}
}
