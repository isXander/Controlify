/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.fabric.impl.platform.client;

import dev.isxander.controlify.impl.platform.client.resource.ControlifyReloadListener;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/// Gives one of our reload listeners the interface that Fabric's v0 resource loader needs.
///
/// Main has no such class, because its resource loader takes the id as a separate argument. On 1.21.1 the id
/// comes from the listener itself, through a Fabric interface that common code can't implement.
record FabricReloadListener(ControlifyReloadListener listener) implements IdentifiableResourceReloadListener {
	@Override
	public ResourceLocation getFabricId() {
		return listener.getReloadId();
	}

	@Override
	public CompletableFuture<Void> reload(
			PreparationBarrier preparationBarrier,
			ResourceManager resourceManager,
			ProfilerFiller preparationsProfiler,
			ProfilerFiller reloadProfiler,
			Executor loadExecutor,
			Executor applyExecutor
	) {
		return listener.reload(preparationBarrier, resourceManager, preparationsProfiler, reloadProfiler, loadExecutor, applyExecutor);
	}

	@Override
	public String getName() {
		return listener.getName();
	}
}
