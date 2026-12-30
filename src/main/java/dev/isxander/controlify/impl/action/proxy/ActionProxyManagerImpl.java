/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.action.proxy;

import dev.isxander.controlify.api.action.ActionProxyManager;
import dev.isxander.controlify.api.controller.Controller;
import dev.isxander.controlify.impl.action.ActionAccessorImpl;
import dev.isxander.controlify.impl.action.ActionProxyTarget;
import dev.isxander.controlify.impl.action.ActionSpecRegistryImpl;
import dev.isxander.controlify.impl.controller.ControllerImpl;
import dev.isxander.controlify.impl.utils.event.EventBus;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NonNull;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

public final class ActionProxyManagerImpl implements ActionProxyManager {
	/// Subscriptions do not initialize the proxy manager singleton.
	public static final class Events {
		public static final EventBus<ActionProxyManager> REGISTER_PROXIES = new EventBus<>();

		/// Fires after [REGISTER_PROXIES], once every mod has had the chance to exclude or proxy its own targets.
		/// Actions can still be registered here.
		public static final EventBus<ActionProxyManagerImpl> REGISTER_AUTOMATIC_PROXIES = new EventBus<>();

		private Events() {
		}
	}

	public static final ActionProxyManagerImpl INSTANCE = new ActionProxyManagerImpl();

	private final Set<ActionProxyTarget> excludedTargets = new HashSet<>();
	private final Map<ActionProxyTarget, Identifier> proxiedTargets = new HashMap<>();
	private final Map<Identifier, ActionProxy> proxies = new LinkedHashMap<>();
	private final EventBus<ControllerImpl> proxyUpdates = new EventBus<>();
	private boolean locked;

	private ActionProxyManagerImpl() {
	}

	@Override
	public void dontAutoProxyKeyMapping(@NonNull KeyMapping keyMapping) {
		Objects.requireNonNull(keyMapping);

		this.dontAutoProxyTarget((ActionProxyTarget) keyMapping);
	}

	public void dontAutoProxyTarget(@NonNull ActionProxyTarget target) {
		this.checkRegistrationOpen();
		Objects.requireNonNull(target);

		this.excludedTargets.add(target);
	}

	@Override
	public void proxyKeyMapping(@NonNull Identifier actionId, @NonNull KeyMapping keyMapping, @NonNull Predicate<Controller> toggleCondition) {
		Objects.requireNonNull(keyMapping);
		this.proxyTarget(actionId, (ActionProxyTarget) keyMapping, toggleCondition);
	}

	public void proxyTarget(@NonNull Identifier actionId, @NonNull ActionProxyTarget proxyTarget, @NonNull Predicate<Controller> toggleCondition) {
		this.checkRegistrationOpen();
		Objects.requireNonNull(actionId);
		Objects.requireNonNull(proxyTarget);
		Objects.requireNonNull(toggleCondition);
		if (ActionSpecRegistryImpl.INSTANCE.getSpec(actionId).isEmpty()) {
			throw new IllegalArgumentException("Action is not registered: " + actionId);
		}
		Identifier previousAction = this.proxiedTargets.get(proxyTarget);
		if (previousAction != null && !previousAction.equals(actionId)) {
			throw new IllegalArgumentException("Key mapping is already proxied by " + previousAction);
		}
		ActionProxy proxy = this.proxies.computeIfAbsent(actionId, id -> {
			ActionProxy listener = new ActionProxy(new ActionAccessorImpl(id));
			this.proxyUpdates.subscribeForever(listener);
			return listener;
		});
		proxy.addTarget(proxyTarget, toggleCondition);
		this.proxiedTargets.put(proxyTarget, actionId);
	}

	public boolean shouldAutomaticallyProxyKeyMapping(KeyMapping keyMapping) {
		return this.shouldAutomaticallyProxyTarget((ActionProxyTarget) keyMapping);
	}

	public boolean shouldAutomaticallyProxyTarget(ActionProxyTarget target) {
		return !this.excludedTargets.contains(target) && !this.proxiedTargets.containsKey(target);
	}

	public boolean isKeyMappingProxy(Identifier actionId) {
		return this.proxies.containsKey(actionId);
	}

	public void update(ControllerImpl controller) {
		this.proxyUpdates.emit(controller);
	}

	public void release(ControllerImpl controller) {
		for (ActionProxy proxy : this.proxies.values()) {
			proxy.release(controller);
		}
	}

	public void lock() {
		this.locked = true;
	}

	private void checkRegistrationOpen() {
		if (this.locked) {
			throw new IllegalStateException("Action proxy registration has closed");
		}
	}
}
