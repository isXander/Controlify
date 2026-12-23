/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.contextual;

import dev.isxander.controlify.impl.utils.DebugLog;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.isxander.controlify.api.contextual.*;
import dev.isxander.controlify.impl.controller.dualsense.TriggerEffectInstance;
import dev.isxander.controlify.impl.gui.guide.GuideInstanceImpl;
import dev.isxander.controlify.impl.platform.client.resource.SimpleControlifyReloadListener;
import dev.isxander.controlify.impl.utils.CUtil;
import dev.isxander.controlify.impl.utils.CacheSlot;
import dev.isxander.controlify.impl.utils.PlaceholderLookupProvider;
import dev.isxander.controlify.impl.utils.RegistryContextSwapper;
import dev.isxander.controlify.impl.utils.log.ControlifyLogger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientRegistryLayer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.io.BufferedReader;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public final class ContextualDomainImpl<C extends Context> implements ContextualDomain<C>, SimpleControlifyReloadListener<ContextualDomainImpl.Preparations> {
	public static final String DIRECTORY = "controller/contextual/facts";
	private static final FileToIdConverter converter = FileToIdConverter.json(DIRECTORY);

	private final ControlifyLogger logger;
	private final ResourceLocation id;
	private final CacheSlot<ClientLevel, FactDependencyGraph> resolvedFactGraphs = new CacheSlot<>(this::resolveFactGraph);
	private ContextualStateContributor<C> contributor = ContextualStateContributor.noop();
	private volatile Preparations preparations = Preparations.EMPTY;
	private FactDependencyGraph factGraphWithoutLevel = FactDependencyGraph.empty();

	public ContextualDomainImpl(ResourceLocation id) {
		this.id = Objects.requireNonNull(id, "id");
		this.logger = CUtil.LOGGER.createSubLogger("ContextualDomain " + this.id);
		this.registerContributor(ContextualStateContributors.COMMON);
	}

	@Override
	public @NonNull ResourceLocation id() {
		return this.id;
	}

	@Override
	public void registerContributor(@NonNull ContextualStateContributor<? super C> contributor) {
		Objects.requireNonNull(contributor, "contributor");

		this.contributor = this.contributor.andThen(contributor);
	}

	@Override
	public @NonNull GuideInstance<C> createGuideInstance(@NonNull Font font) {
		RuleSetManager<GuideRule.Key, GuideRule> ruleSetManager = RuleSetManager.GUIDE_RULES;

		return new GuideInstanceImpl<>(this, () -> this.requireRuleEngine(ruleSetManager, "guide"), font);
	}

	public @NonNull TriggerEffectInstance<C> createTriggerEffectInstance() {
		RuleSetManager<ResourceLocation, TriggerEffectRule> ruleSetManager = RuleSetManager.TRIGGER_EFFECT_RULES;

		return new TriggerEffectInstance<>(this, () -> this.requireRuleEngine(ruleSetManager, "trigger effect"));
	}

	private <K, R extends Rule<K>> RuleEngine<K, R> requireRuleEngine(RuleSetManager<K, R> ruleSetManager, String type) {
		return ruleSetManager.getRuleEngine(Minecraft.getInstance().level, this.id)
				.orElseThrow(() -> new IllegalCallerException("This contextual domain has no " + type + " rules associated with it."));
	}

	@Override
	public CompletableFuture<ContextualDomainImpl.Preparations> load(ResourceManager manager, Executor executor) {
		return CompletableFuture.supplyAsync(() -> {
			ResourceLocation file = converter.idToFile(this.id);
			List<Resource> resources = manager.getResourceStack(file);

			if (resources.isEmpty()) {
				// a domain does not need data-defined facts, such as an addon's domain whose state is all contributed
				DebugLog.log("No facts found at {} for contextual domain {}", file, this.id);
			}

			var lookup = new PlaceholderLookupProvider(RegistryAccess.EMPTY);
			var ops = lookup.createSerializationContext(JsonOps.INSTANCE);

			var factsMap = new HashMap<ResourceLocation, FactDefinition>();
			for (Resource resource : resources) {
				try (BufferedReader reader = resource.openAsReader()) {
					JsonElement json = JsonParser.parseReader(reader);
					DataResult<List<FactDefinition>> result = FactDefinition.LIST_CODEC.parse(ops, json);
					// 1.21.1: only the invalid facts are skipped, since a pack made for main may use something unreadable here
					var facts = result.getPartialOrThrow(error -> new IllegalArgumentException("Failed to parse contextual facts: " + error));
					result.error().ifPresent(error -> CUtil.LOGGER.error(
							"Skipping invalid contextual facts for domain '{}' from pack '{}': {}",
							this.id,
							resource.sourcePackId(),
							error.message()
					));

					// layers are read from the lowest priority pack up, so the map holds the layers below this one
					var layer = new HashMap<ResourceLocation, FactDefinition>();
					for (FactDefinition fact : facts) {
						layer.put(fact.id(), fact.layeredOver(factsMap.get(fact.id())));
					}
					factsMap.putAll(layer);
				} catch (Exception e) {
					CUtil.LOGGER.error(
							"Failed to load contextual facts for domain '{}' from pack '{}'; skipping this layer",
							e,
							this.id,
							resource.sourcePackId()
					);
				}
			}

			List<FactDefinition> facts = List.copyOf(factsMap.values());
			RegistryContextSwapper registrySwapper = lookup.hasRegisteredPlaceholders()
					? lookup.createSwapper()
					: null;
			Preparations preparations = new Preparations(facts, FactDependencyGraph.empty(), registrySwapper);
			try {
				FactDependencyGraph factGraph = resolveFactGraph(
						preparations,
						ClientRegistryLayer.createRegistryAccess().compositeAccess(),
						false
				);
				return new Preparations(facts, factGraph, registrySwapper);
			} catch (Exception e) {
				CUtil.LOGGER.error(
						"Failed to compile contextual facts for domain '{}'; keeping the previous definitions",
						e,
						this.id
				);
				return this.preparations;
			}
		}, executor);
	}

	@Override
	public CompletableFuture<Void> apply(Preparations data, ResourceManager manager, Executor executor) {
		return CompletableFuture.runAsync(() -> this.apply(data), executor);
	}

	private synchronized void apply(Preparations data) {
		if (data.facts().isEmpty()) {
			this.logger.warn("Contextual domain {} loaded with 0 derived facts. Issue?", this.id);
		}
		this.preparations = data;
		this.factGraphWithoutLevel = data.factGraphWithoutLevel();
		this.resolvedFactGraphs.clear();
	}

	public synchronized void invalidateResolvedFactGraph() {
		this.resolvedFactGraphs.clear();
	}

	private FactDependencyGraph resolveFactGraph(ClientLevel level) {
		Preparations preparations = this.preparations;
		try {
			return resolveFactGraph(preparations, level.registryAccess(), true);
		} catch (Exception e) {
			CUtil.LOGGER.error(
					"Failed to resolve contextual facts for domain '{}'; using client-static definitions",
					e,
					this.id
			);
			return preparations.factGraphWithoutLevel();
		}
	}

	private FactDependencyGraph resolveFactGraph(
			Preparations preparations,
			HolderLookup.Provider registries,
			boolean logFailures
	) {
		if (preparations.registrySwapper() == null) {
			return FactDependencyGraph.compile(preparations.facts());
		}

		var resolvedFacts = new ArrayList<FactDefinition>(preparations.facts().size());
		for (FactDefinition fact : preparations.facts()) {
			try {
				ContextualPredicate predicate = preparations.registrySwapper()
						.swapTo(ContextualPredicate.CODEC, fact.predicate(), registries)
						.getOrThrow();
				resolvedFacts.add(new FactDefinition(fact.id(), predicate));
			} catch (Exception e) {
				if (logFailures) {
					CUtil.LOGGER.warn(
							"Failed to resolve contextual fact '{}' for domain '{}'; leaving its registry references unresolved",
							e,
							fact.id(),
							this.id
					);
				}
				resolvedFacts.add(fact);
			}
		}

		return FactDependencyGraph.compile(resolvedFacts);
	}

	private synchronized FactDependencyGraph currentFactGraph(@Nullable ClientLevel level) {
		return level == null ? this.factGraphWithoutLevel : this.resolvedFactGraphs.compute(level);
	}

	@Override
	public ResourceLocation getReloadId() {
		return this.id.withPrefix("contextual/domain/");
	}

	public ContextualState calculateState(C context, @Nullable Collection<ResourceLocation> requiredFacts) {
		Objects.requireNonNull(context, "context");

		ContextualStateAccumulator state = new ContextualStateAccumulator();
		this.contributor.contribute(context, state);
		ContextualDebug.logStateStart(this.id, state.snapshot(), requiredFacts);

		FactDependencyGraph graph = this.currentFactGraph(Minecraft.getInstance().level);
		ContextualState resolvedState = graph.evaluate(state, requiredFacts, this.id);
		ContextualDebug.logStateComplete(this.id, resolvedState);
		return resolvedState;
	}

	public record Preparations(
			List<FactDefinition> facts,
			FactDependencyGraph factGraphWithoutLevel,
			@Nullable RegistryContextSwapper registrySwapper
	) {
		private static final Preparations EMPTY = new Preparations(List.of(), FactDependencyGraph.empty(), null);
	}
}
