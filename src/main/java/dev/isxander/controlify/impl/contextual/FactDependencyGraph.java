/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.contextual;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/// A compiled evaluation plan for data-defined facts.
///
/// References to other data-defined facts are graph edges. References which do not have a
/// definition are treated as source facts and are expected to be supplied by contributors.
/// So is a fact's reference to itself: it reads the value contributed under its own ID, before
/// the fact's definition replaces it.
public final class FactDependencyGraph {
	private static final Comparator<ResourceLocation> IDENTIFIER_ORDER = Comparator.comparing(ResourceLocation::toString);
	private static final FactDependencyGraph EMPTY = new FactDependencyGraph(Map.of(), Map.of(), List.of(), Set.of());

	private final Map<ResourceLocation, FactDefinition> definitions;
	private final Map<ResourceLocation, Set<ResourceLocation>> dependencies;
	private final List<ResourceLocation> evaluationOrder;
	private final Set<ResourceLocation> externalDependencies;
	private final Map<Set<ResourceLocation>, List<ResourceLocation>> evaluationPlans = new ConcurrentHashMap<>();

	private FactDependencyGraph(
			Map<ResourceLocation, FactDefinition> definitions,
			Map<ResourceLocation, Set<ResourceLocation>> dependencies,
			List<ResourceLocation> evaluationOrder,
			Set<ResourceLocation> externalDependencies
	) {
		this.definitions = definitions;
		this.dependencies = dependencies;
		this.evaluationOrder = evaluationOrder;
		this.externalDependencies = externalDependencies;
	}

	public static FactDependencyGraph empty() {
		return EMPTY;
	}

	/// Compiles fact definitions into a deterministic dependency-first evaluation order.
	///
	/// @throws IllegalArgumentException if a definition id is duplicated
	/// @throws CyclicFactDependencyException if the definitions contain a dependency cycle
	public static FactDependencyGraph compile(Collection<FactDefinition> factDefinitions) {
		Objects.requireNonNull(factDefinitions, "factDefinitions");

		// put all definitions in a map
		Map<ResourceLocation, FactDefinition> definitions = new LinkedHashMap<>();
		for (FactDefinition definition : factDefinitions) {
			Objects.requireNonNull(definition, "factDefinition");
			Objects.requireNonNull(definition.id(), "factDefinition.id");
			Objects.requireNonNull(definition.predicate(), "factDefinition.predicate");
			if (definitions.putIfAbsent(definition.id(), definition) != null) {
				throw new IllegalArgumentException("Duplicate contextual fact definition: " + definition.id());
			}
		}

		// short circuit to empty instance
		if (definitions.isEmpty()) {
			return empty();
		}

		// get dependencies of each fact in a stable order
		Map<ResourceLocation, Set<ResourceLocation>> dependencies = new LinkedHashMap<>();
		for (FactDefinition definition : definitions.values()) {
			List<ResourceLocation> sortedDependencies = new ArrayList<>(definition.predicate().factDependencies());
			sortedDependencies.sort(IDENTIFIER_ORDER); // ensure stable order
			dependencies.put(definition.id(), Collections.unmodifiableSet(new LinkedHashSet<>(sortedDependencies)));
		}

		// compile evaluation order for dependencies
		Compiler compiler = new Compiler(definitions, dependencies);
		for (ResourceLocation id : definitions.keySet()) {
			compiler.visit(id); // throws CyclicFactDependencyException
		}

		return new FactDependencyGraph(
				Collections.unmodifiableMap(new LinkedHashMap<>(definitions)),
				Collections.unmodifiableMap(new LinkedHashMap<>(dependencies)),
				List.copyOf(compiler.evaluationOrder),
				Collections.unmodifiableSet(new LinkedHashSet<>(compiler.externalDependencies))
		);
	}

	public Map<ResourceLocation, FactDefinition> definitions() {
		return this.definitions;
	}

	/// Direct fact references for each data-defined fact, including source-fact references.
	public Map<ResourceLocation, Set<ResourceLocation>> dependencies() {
		return this.dependencies;
	}

	/// Data-defined fact ids ordered so every data-defined dependency precedes its consumer.
	public List<ResourceLocation> evaluationOrder() {
		return this.evaluationOrder;
	}

	/// Referenced facts which must be supplied by contributors: those with no data definition, and
	/// those whose definition references itself.
	public Set<ResourceLocation> externalDependencies() {
		return this.externalDependencies;
	}

	/// Resolves required data-defined facts and their transitive dependencies on top of a source state.
	public ContextualState evaluate(ContextualStateAccumulator state, @Nullable Collection<ResourceLocation> requiredFacts) {
		return this.evaluate(state, requiredFacts, null);
	}

	ContextualState evaluate(
			ContextualStateAccumulator state,
			@Nullable Collection<ResourceLocation> requiredFacts,
			@Nullable ResourceLocation debugDomain
	) {
		ContextualState view = state.view();
		for (ResourceLocation id : this.evaluationPlan(requiredFacts)) {
			FactDefinition definition = this.definitions().get(id);
			if (debugDomain != null && ContextualDebug.enabled()) {
				ContextualDebug.PredicateEvaluation evaluation = ContextualDebug.evaluatePredicate(definition.predicate(), view);
				state.contributeFact(id, evaluation.result());
				ContextualDebug.logFact(debugDomain, id, this.dependencies.get(id), evaluation);
			} else {
				state.contributeFact(id, definition.predicate().matches(view));
			}
		}
		return state.snapshot();
	}

	private List<ResourceLocation> evaluationPlan(@Nullable Collection<ResourceLocation> requiredFacts) {
		if (requiredFacts == null) {
			return this.evaluationOrder;
		}
		if (requiredFacts.isEmpty() || this.evaluationOrder.isEmpty()) {
			return List.of();
		}

		return this.evaluationPlans.computeIfAbsent(Set.copyOf(requiredFacts), this::createEvaluationPlan);
	}

	private List<ResourceLocation> createEvaluationPlan(Set<ResourceLocation> requiredFacts) {
		Set<ResourceLocation> requiredClosure = new HashSet<>(requiredFacts);
		for (int index = this.evaluationOrder.size() - 1; index >= 0; index--) {
			ResourceLocation id = this.evaluationOrder.get(index);
			if (requiredClosure.contains(id)) {
				requiredClosure.addAll(this.dependencies.get(id));
			}
		}

		return this.evaluationOrder.stream()
				.filter(requiredClosure::contains)
				.toList();
	}

	private static final class Compiler {
		private final Map<ResourceLocation, FactDefinition> definitions;
		private final Map<ResourceLocation, Set<ResourceLocation>> dependencies;
		private final Map<ResourceLocation, VisitState> visitStates = new HashMap<>();
		private final List<ResourceLocation> path = new ArrayList<>();
		private final List<ResourceLocation> evaluationOrder = new ArrayList<>();
		private final Set<ResourceLocation> externalDependencies = new LinkedHashSet<>();

		private Compiler(
				Map<ResourceLocation, FactDefinition> definitions,
				Map<ResourceLocation, Set<ResourceLocation>> dependencies
		) {
			this.definitions = definitions;
			this.dependencies = dependencies;
		}

		private void visit(ResourceLocation id) throws CyclicFactDependencyException {
			VisitState state = this.visitStates.get(id);
			if (state == VisitState.VISITED) {
				return;
			}
			if (state == VisitState.VISITING) {
				int cycleStart = this.path.indexOf(id);
				List<ResourceLocation> cycle = new ArrayList<>(this.path.subList(cycleStart, this.path.size()));
				cycle.add(id);
				throw new CyclicFactDependencyException(cycle);
			}

			this.visitStates.put(id, VisitState.VISITING);
			this.path.add(id);

			for (ResourceLocation dependency : this.dependencies.get(id)) {
				if (dependency.equals(id)) {
					// the contributed value, which the definition reads before replacing it
					this.externalDependencies.add(dependency);
				} else if (this.definitions.containsKey(dependency)) {
					this.visit(dependency);
				} else {
					this.externalDependencies.add(dependency);
				}
			}

			this.path.removeLast();
			this.visitStates.put(id, VisitState.VISITED);
			this.evaluationOrder.add(id);
		}

		private enum VisitState {
			VISITING,
			VISITED
		}
	}
}
