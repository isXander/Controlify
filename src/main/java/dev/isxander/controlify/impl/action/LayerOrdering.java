/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.action;

import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/// Resolves relative layer placements into a single top-to-bottom order.
/// Layers with no relation between them are ordered by id, so the result
/// does not depend on registration (and therefore mod load) order.
public final class LayerOrdering {
	public record Placement(Set<ResourceLocation> above, Set<ResourceLocation> below, boolean top, boolean bottom) {
		public Placement {
			above = Set.copyOf(above);
			below = Set.copyOf(below);
			if (top && bottom) {
				throw new IllegalArgumentException("A layer cannot be placed at both the top and bottom");
			}
		}

		public boolean isEmpty() {
			return this.above.isEmpty() && this.below.isEmpty() && !this.top && !this.bottom;
		}
	}

	/// @param placements every layer id and its placement
	/// @param warn receives a message for each placement relative to an unregistered layer
	/// @return the layer ids ordered from top to bottom
	/// @throws IllegalStateException if the placements contradict each other
	public static List<ResourceLocation> sort(Map<ResourceLocation, Placement> placements, Consumer<String> warn) {
		// edges point from a context to every context directly below it
		Map<ResourceLocation, Set<ResourceLocation>> below = new HashMap<>();
		Map<ResourceLocation, Integer> aboveCount = new HashMap<>();
		for (ResourceLocation id : placements.keySet()) {
			below.put(id, new TreeSet<>());
			aboveCount.put(id, 0);
		}

		placements.forEach((id, placement) -> {
			for (ResourceLocation other : placement.above()) {
				addEdge(below, id, other, id, warn);
			}
			for (ResourceLocation other : placement.below()) {
				addEdge(below, other, id, id, warn);
			}
			if (placement.top() || placement.bottom()) {
				placements.forEach((otherId, otherPlacement) -> {
					if (placement.top() && !otherPlacement.top()) {
						below.get(id).add(otherId);
					}
					if (placement.bottom() && !otherPlacement.bottom()) {
						below.get(otherId).add(id);
					}
				});
			}
		});
		below.values().forEach(set -> set.forEach(lower -> aboveCount.merge(lower, 1, Integer::sum)));

		TreeSet<ResourceLocation> ready = new TreeSet<>();
		aboveCount.forEach((id, count) -> {
			if (count == 0) {
				ready.add(id);
			}
		});

		List<ResourceLocation> order = new ArrayList<>(placements.size());
		while (!ready.isEmpty()) {
			ResourceLocation next = ready.pollFirst();
			order.add(next);
			for (ResourceLocation lower : below.get(next)) {
				if (aboveCount.merge(lower, -1, Integer::sum) == 0) {
					ready.add(lower);
				}
			}
		}

		if (order.size() != placements.size()) {
			List<ResourceLocation> cyclic = placements.keySet().stream()
					.filter(id -> !order.contains(id))
					.sorted()
					.toList();
			throw new IllegalStateException("Action layer placements form a cycle between: " + cyclic);
		}
		return List.copyOf(order);
	}

	private static void addEdge(
			Map<ResourceLocation, Set<ResourceLocation>> below,
			ResourceLocation upper, ResourceLocation lower,
			ResourceLocation declaredBy, Consumer<String> warn
	) {
		if (!below.containsKey(upper) || !below.containsKey(lower)) {
			ResourceLocation missing = below.containsKey(upper) ? lower : upper;
			warn.accept("Action layer " + declaredBy + " is placed relative to unregistered layer " + missing + "; ignoring");
			return;
		}
		if (upper.equals(lower)) {
			throw new IllegalStateException("Action layer " + declaredBy + " cannot be placed relative to itself");
		}
		below.get(upper).add(lower);
	}

	private LayerOrdering() {
	}
}
