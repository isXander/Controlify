/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.action;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LayerOrderingTest {
	private static final ResourceLocation A = id("a");
	private static final ResourceLocation B = id("b");
	private static final ResourceLocation C = id("c");
	private static final ResourceLocation D = id("d");

	@Test
	void relativePlacementsMayReferenceLaterRegistrations() {
		Map<ResourceLocation, LayerOrdering.Placement> placements = new LinkedHashMap<>();
		placements.put(A, below(C));
		placements.put(B, above(A));
		placements.put(C, top());

		assertEquals(List.of(C, B, A), sort(placements));
	}

	@Test
	void topAndBottomBracketEverythingElse() {
		Map<ResourceLocation, LayerOrdering.Placement> placements = new LinkedHashMap<>();
		placements.put(A, bottom());
		placements.put(B, top());
		placements.put(C, above(D));
		placements.put(D, below(C));

		assertEquals(List.of(B, C, D, A), sort(placements));
	}

	@Test
	void unrelatedContextsAreOrderedById() {
		Map<ResourceLocation, LayerOrdering.Placement> placements = new LinkedHashMap<>();
		placements.put(D, top());
		placements.put(C, top());
		placements.put(B, top());

		assertEquals(List.of(B, C, D), sort(placements));
	}


	private static List<ResourceLocation> sort(Map<ResourceLocation, LayerOrdering.Placement> placements) {
		return LayerOrdering.sort(placements, warning -> {
			throw new AssertionError(warning);
		});
	}

	private static LayerOrdering.Placement above(ResourceLocation other) {
		return new LayerOrdering.Placement(Set.of(other), Set.of(), false, false);
	}

	private static LayerOrdering.Placement below(ResourceLocation other) {
		return new LayerOrdering.Placement(Set.of(), Set.of(other), false, false);
	}

	private static LayerOrdering.Placement top() {
		return new LayerOrdering.Placement(Set.of(), Set.of(), true, false);
	}

	private static LayerOrdering.Placement bottom() {
		return new LayerOrdering.Placement(Set.of(), Set.of(), false, true);
	}

	private static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath("test", path);
	}
}
