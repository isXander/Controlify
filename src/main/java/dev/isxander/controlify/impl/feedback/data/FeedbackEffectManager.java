/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.feedback.data;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.isxander.controlify.impl.feedback.FeedbackRegistryImpl;
import dev.isxander.controlify.impl.platform.client.resource.SimpleControlifyReloadListener;
import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.BufferedReader;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/// Loads data effects from `assets/<namespace>/controller/feedback/<path>.json` into the registry.
/// The effect id is `<namespace>:<path>`. The highest-priority pack wins per id, and a data
/// effect takes precedence over any code effect with the same id.
public final class FeedbackEffectManager implements SimpleControlifyReloadListener<Map<ResourceLocation, DataFeedbackEffect>> {
	private static final FileToIdConverter CONVERTER = FileToIdConverter.json("controller/feedback/effect");

	private final FeedbackRegistryImpl registry;

	public FeedbackEffectManager(FeedbackRegistryImpl registry) {
		this.registry = registry;
	}

	@Override
	public CompletableFuture<Map<ResourceLocation, DataFeedbackEffect>> load(ResourceManager manager, Executor executor) {
		return CompletableFuture.supplyAsync(() -> {
			Map<ResourceLocation, DataFeedbackEffect> effects = new HashMap<>();
			for (Map.Entry<ResourceLocation, Resource> entry : CONVERTER.listMatchingResources(manager).entrySet()) {
				ResourceLocation id = CONVERTER.fileToId(entry.getKey());
				Resource resource = entry.getValue();
				try (BufferedReader reader = resource.openAsReader()) {
					// a partially decoded effect would silently play with fields missing, so only accept whole ones
					DataFeedbackEffect.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader))
							.ifSuccess(effect -> effects.put(id, effect))
							.ifError(error -> CUtil.LOGGER.error(
									"Failed to parse feedback effect '{}' from pack '{}': {}",
									id, resource.sourcePackId(), error.message()
							));
				} catch (Exception e) {
					CUtil.LOGGER.error("Failed to load feedback effect '{}' from pack '{}'", id, resource.sourcePackId(), e);
				}
			}
			return Map.copyOf(effects);
		}, executor);
	}

	@Override
	public CompletableFuture<Void> apply(Map<ResourceLocation, DataFeedbackEffect> data, ResourceManager manager, Executor executor) {
		return CompletableFuture.runAsync(() -> this.registry.setDataEffects(data), executor);
	}

	@Override
	public ResourceLocation getReloadId() {
		return CUtil.rl("feedback_effects");
	}
}
