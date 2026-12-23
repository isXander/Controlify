/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.platform.client.resource;

import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public interface SimpleControlifyReloadListener<T> extends ControlifyReloadListener {
	@Override
	default @NotNull CompletableFuture<Void> reload(
			@NonNull PreparationBarrier preparationBarrier,
			@NonNull ResourceManager resourceManager,
			@NonNull ProfilerFiller loadProfiler,
			@NonNull ProfilerFiller applyProfiler,
			@NonNull Executor loadExecutor,
			@NonNull Executor applyExecutor
	) {
		return load(resourceManager, loadExecutor)
				.thenCompose(preparationBarrier::wait)
				.thenCompose(data -> apply(data, resourceManager, applyExecutor));
	}

	/**
	 * Asynchronously process and load resource-based data. The code
	 * must be thread-safe and not modify game state!
	 *
	 * @param manager  The resource manager used during reloading.
	 * @param executor The executor which should be used for this stage.
	 * @return A CompletableFuture representing the "data loading" stage.
	 */
	CompletableFuture<T> load(ResourceManager manager, Executor executor);

	/**
	 * Synchronously apply loaded data to the game state.
	 *
	 * @param manager  The resource manager used during reloading.
	 * @param executor The executor which should be used for this stage.
	 * @return A CompletableFuture representing the "data applying" stage.
	 */
	CompletableFuture<Void> apply(T data, ResourceManager manager, Executor executor);
}
