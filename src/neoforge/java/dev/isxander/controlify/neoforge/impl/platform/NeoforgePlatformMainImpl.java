/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.neoforge.impl.platform;

import dev.isxander.controlify.api.ControlifyEntrypoint;
import dev.isxander.controlify.impl.utils.CUtil;
import dev.isxander.controlify.impl.utils.ServiceUtil;
import dev.isxander.controlify.neoforge.impl.platform.network.C2SNetworkApiNeoforge;
import dev.isxander.controlify.neoforge.impl.platform.network.S2CNetworkApiNeoforge;
import dev.isxander.controlify.impl.platform.Environment;
import dev.isxander.controlify.impl.platform.main.PlatformMainUtilImpl;
import dev.isxander.controlify.impl.platform.main.events.CommandRegistrationCallbackEvent;
import dev.isxander.controlify.impl.platform.main.events.HandshakeCompletionEvent;
import dev.isxander.controlify.impl.platform.main.events.PlayerJoinedEvent;
import dev.isxander.controlify.impl.platform.network.C2SNetworkApi;
import dev.isxander.controlify.impl.platform.network.S2CNetworkApi;
import net.minecraft.core.Registry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.apache.commons.io.function.IOSupplier;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class NeoforgePlatformMainImpl implements PlatformMainUtilImpl {
	private static final C2SNetworkApi c2sNetworkApi = new C2SNetworkApiNeoforge();
	private static final S2CNetworkApi s2cNetworkApi = new S2CNetworkApiNeoforge();

	@Override
	public void registerCommandRegistrationCallback(CommandRegistrationCallbackEvent callback) {
		NeoForge.EVENT_BUS.<RegisterCommandsEvent>addListener(e -> {
			callback.onRegister(e.getDispatcher(), e.getBuildContext(), e.getCommandSelection());
		});
	}

	@Override
	public void registerInitPlayConnectionEvent(PlayerJoinedEvent event) {
		NeoForge.EVENT_BUS.<PlayerEvent.PlayerLoggedInEvent>addListener(e -> {
			event.onInit((ServerPlayer) e.getEntity());
		});
	}

	@Override
	public boolean isModLoaded(String... modIds) {
		return Arrays.stream(modIds).anyMatch(ModList.get()::isLoaded);
	}

	@Override
	public Path getGameDir() {
		return FMLPaths.GAMEDIR.get();
	}

	@Override
	public Path getConfigDir() {
		return FMLPaths.CONFIGDIR.get();
	}

	@Override
	public boolean isDevEnv() {
		return !FMLEnvironment.production;
	}

	@Override
	public Environment getEnv() {
		return switch (FMLEnvironment.dist) {
			case CLIENT -> Environment.CLIENT;
			case DEDICATED_SERVER -> Environment.SERVER;
		};
	}

	@Override
	public String getControlifyVersion() {
		return ModList.get().getModFileById("controlify").versionString();
	}

	@Override
	public void applyToControlifyEntrypoint(Consumer<ControlifyEntrypoint> entrypointConsumer) {
		for (ControlifyEntrypoint entrypoint : ServiceUtil.loadAll(ControlifyEntrypoint.class)) {
			try {
				entrypointConsumer.accept(entrypoint);
			} catch (Throwable throwable) {
				CUtil.LOGGER.error("Failed to load Controlify addon provider: {}", entrypoint.getClass().getName(), throwable);
			}
		}
	}

	@Override
	public <I, O> void setupServersideHandshake(ResourceLocation handshakeId, StreamCodec<FriendlyByteBuf, I> serverBoundCodec, StreamCodec<FriendlyByteBuf, O> clientBoundCodec, Supplier<O> packetCreator, HandshakeCompletionEvent<I> completionEvent) {
		// TODO
	}

	@Override
	public <T> Supplier<T> deferredRegister(Registry<T> registry, ResourceLocation id, Supplier<? extends T> registrant) {
		return DeferredRegister.create(registry, id.getNamespace()).register(id.getPath(), registrant);
	}

	private static IEventBus getModEventBus() {
		return ModLoadingContext.get().getActiveContainer().getEventBus();
	}

	@Override
	public C2SNetworkApi c2sNetworkApi() {
		return c2sNetworkApi;
	}

	@Override
	public S2CNetworkApi s2cNetworkApi() {
		return s2cNetworkApi;
	}

	@Override
	public Optional<IOSupplier<InputStream>> getModFileInputStream(String modId, String path) {
		return Optional.ofNullable(ModList.get().getModFileById(modId))
			.map(modInfo -> modInfo.getFile().findResource(path))
			.filter(Files::exists)
			.map(virtPath -> () -> Files.newInputStream(virtPath));
	}
}
