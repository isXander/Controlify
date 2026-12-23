/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.gui.radial;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import dev.isxander.controlify.impl.action.ControlifyActions;
import dev.isxander.controlify.impl.platform.client.resource.SimpleControlifyReloadListener;
import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.BufferedReader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public class RadialIconManager implements SimpleControlifyReloadListener<Map<ResourceLocation, RadialIcon>> {
	public static final ResourceLocation EMPTY = CUtil.rl("empty");

	private static final ResourceLocation DEFINITIONS = CUtil.rl("controller/radial_icons.json");
	private static final Codec<Map<ResourceLocation, RadialIcon>> CODEC = Codec.unboundedMap(ResourceLocation.CODEC, RadialIcon.CODEC);
	private static final RadialIcon FALLBACK = RadialIcon.model(ResourceLocation.withDefaultNamespace("book"));

	private volatile Map<ResourceLocation, RadialIcon> iconsByActionId = Map.of();

	public boolean isRadialCandidate(ResourceLocation actionId) {
		return this.iconsByActionId.containsKey(actionId)
			|| actionId.getNamespace().equals(ControlifyActions.MODDED_ACTION_NAMESPACE);
	}

	public RadialIcon getIcon(ResourceLocation actionId) {
		return iconsByActionId.getOrDefault(actionId, FALLBACK);
	}

	@Override
	public CompletableFuture<Map<ResourceLocation, RadialIcon>> load(ResourceManager manager, Executor executor) {
		return CompletableFuture.supplyAsync(() -> {
			Map<ResourceLocation, RadialIcon> mappings = new HashMap<>();
			List<Resource> resources = manager.getResourceStack(DEFINITIONS);

			// Resource stacks are returned from lowest to highest priority, so later
			// packs overwrite individual bindings from earlier packs.
			for (Resource resource : resources) {
				try (BufferedReader reader = resource.openAsReader()) {
					JsonElement json = JsonParser.parseReader(reader);
					CODEC.parse(JsonOps.INSTANCE, json)
							.resultOrPartial(error -> CUtil.LOGGER.error(
									"Failed to parse radial icons from pack '{}': {}",
									resource.sourcePackId(),
									error
							))
							.ifPresent(mappings::putAll);
				} catch (Exception e) {
					CUtil.LOGGER.error("Failed to load radial icons from pack '{}'", resource.sourcePackId(), e);
				}
			}

			return Map.copyOf(mappings);
		}, executor);
	}

	@Override
	public CompletableFuture<Void> apply(Map<ResourceLocation, RadialIcon> data, ResourceManager manager, Executor executor) {
		return CompletableFuture.runAsync(() -> iconsByActionId = data, executor);
	}

	@Override
	public ResourceLocation getReloadId() {
		return CUtil.rl("radial_icons");
	}
}
