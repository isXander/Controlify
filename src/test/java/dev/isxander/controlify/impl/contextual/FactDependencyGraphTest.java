/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.contextual;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FactDependencyGraphTest {
	private static final ResourceLocation ROOT = id("root");
	private static final ResourceLocation MIDDLE = id("middle");
	private static final ResourceLocation LEAF = id("leaf");
	private static final ResourceLocation UNUSED = id("unused");
	private static final ResourceLocation SOURCE = id("source");
	private static final ResourceLocation FROM_SOURCE = id("from_source");

	@Test
	void evaluatesTransitiveDependenciesBeforeRequiredFact() {
		FactDependencyGraph graph = FactDependencyGraph.compile(List.of(
				new FactDefinition(LEAF, new ContextualPredicate.Fact(MIDDLE)),
				new FactDefinition(MIDDLE, new ContextualPredicate.Fact(ROOT)),
				new FactDefinition(ROOT, new ContextualPredicate.Static(true)),
				new FactDefinition(UNUSED, new ContextualPredicate.Static(true))
		));

		ContextualState state = graph.evaluate(new ContextualStateAccumulator(), Set.of(LEAF));

		assertTrue(state.facts().get(ROOT));
		assertTrue(state.facts().get(MIDDLE));
		assertTrue(state.facts().get(LEAF));
		assertFalse(state.facts().containsKey(UNUSED));
	}

	@Test
	void resolvesExternalDependenciesFromSourceState() {
		FactDependencyGraph graph = FactDependencyGraph.compile(List.of(
				new FactDefinition(FROM_SOURCE, new ContextualPredicate.Fact(SOURCE))
		));
		ContextualStateAccumulator accumulator = new ContextualStateAccumulator();
		accumulator.contributeFact(SOURCE, true);

		ContextualState state = graph.evaluate(accumulator, Set.of(FROM_SOURCE));

		assertEquals(Set.of(SOURCE, FROM_SOURCE), state.facts().keySet());
		assertTrue(state.facts().get(FROM_SOURCE));
	}

	@Test
	void selfReferenceReadsContributedValue() {
		FactDependencyGraph graph = FactDependencyGraph.compile(List.of(
				new FactDefinition(SOURCE, anyOf(new ContextualPredicate.Fact(SOURCE), new ContextualPredicate.Fact(ROOT)))
		));

		assertEquals(Set.of(SOURCE, ROOT), graph.externalDependencies());
		assertFalse(evaluate(graph, SOURCE, Map.of()));
		assertTrue(evaluate(graph, SOURCE, Map.of(SOURCE, true)));
		assertTrue(evaluate(graph, SOURCE, Map.of(ROOT, true)));
	}

	@Test
	void layersExtendTheLayerBelowThroughSelfReference() {
		FactDefinition bottom = new FactDefinition(SOURCE, anyOf(new ContextualPredicate.Fact(SOURCE), new ContextualPredicate.Fact(ROOT)));
		FactDefinition middle = new FactDefinition(SOURCE, anyOf(new ContextualPredicate.Fact(SOURCE), new ContextualPredicate.Fact(MIDDLE)));
		FactDefinition top = new FactDefinition(SOURCE, new ContextualPredicate.Compound(
				Optional.of(Set.of(new ContextualPredicate.Fact(SOURCE))),
				Optional.of(Set.of(new ContextualPredicate.Fact(LEAF))),
				Optional.empty()
		));
		FactDefinition layered = top.layeredOver(middle.layeredOver(bottom.layeredOver(null)));
		FactDependencyGraph graph = FactDependencyGraph.compile(List.of(layered));

		assertFalse(evaluate(graph, SOURCE, Map.of()));
		// the contributed value and both lower layers each reach the top
		assertTrue(evaluate(graph, SOURCE, Map.of(SOURCE, true)));
		assertTrue(evaluate(graph, SOURCE, Map.of(ROOT, true)));
		assertTrue(evaluate(graph, SOURCE, Map.of(MIDDLE, true)));
		// the top layer narrows what the layers below produce
		assertFalse(evaluate(graph, SOURCE, Map.of(ROOT, true, LEAF, true)));
	}

	@Test
	void layerWithoutSelfReferenceReplacesTheLayerBelow() {
		FactDefinition bottom = new FactDefinition(SOURCE, anyOf(new ContextualPredicate.Fact(SOURCE), new ContextualPredicate.Fact(ROOT)));
		FactDefinition top = new FactDefinition(SOURCE, new ContextualPredicate.Fact(MIDDLE));
		FactDependencyGraph graph = FactDependencyGraph.compile(List.of(top.layeredOver(bottom)));

		assertEquals(Set.of(MIDDLE), graph.externalDependencies());
		assertFalse(evaluate(graph, SOURCE, Map.of(SOURCE, true, ROOT, true)));
		assertTrue(evaluate(graph, SOURCE, Map.of(MIDDLE, true)));
	}

	@Test
	void rejectsCyclesThroughOtherFacts() {
		assertThrows(CyclicFactDependencyException.class, () -> FactDependencyGraph.compile(List.of(
				new FactDefinition(ROOT, new ContextualPredicate.Fact(MIDDLE)),
				new FactDefinition(MIDDLE, new ContextualPredicate.Fact(ROOT))
		)));
	}

	private static boolean evaluate(FactDependencyGraph graph, ResourceLocation fact, Map<ResourceLocation, Boolean> contributed) {
		ContextualStateAccumulator accumulator = new ContextualStateAccumulator();
		contributed.forEach(accumulator::contributeFact);
		return graph.evaluate(accumulator, Set.of(fact)).facts().get(fact);
	}

	private static ContextualPredicate anyOf(ContextualPredicate... predicates) {
		return new ContextualPredicate.Compound(Optional.empty(), Optional.empty(), Optional.of(Set.of(predicates)));
	}

	private static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath("test", path);
	}
}
