/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.platform.client;

import dev.isxander.controlify.impl.platform.client.events.*;
import dev.isxander.controlify.impl.platform.client.resource.ControlifyReloadListener;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.Holder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;

import java.util.Collection;
import java.util.function.Function;

public interface PlatformClientUtilImpl {
	void registerClientTickStarted(TickEvent event);

	void registerClientTickEnded(TickEvent event);

	void registerClientStopping(LifecycleEvent event);

	void registerClientDisconnected(DisconnectedEvent event);

	void registerClientTagsUpdated(LifecycleEvent event);

	void registerAssetReloadListener(ControlifyReloadListener reloadListener);

	void registerBuiltinResourcePack(ResourceLocation id, Component displayName);

	void addHudLayer(ResourceLocation id, HudRenderLayer renderLayer);

	void registerPostScreenRender(ScreenRenderEvent event);

	Collection<KeyMapping> getModdedKeyMappings();

	<I, O> void setupClientsideHandshake(
			ResourceLocation handshakeId,
			StreamCodec<FriendlyByteBuf, I> clientBoundCodec,
			StreamCodec<FriendlyByteBuf, O> serverBoundCodec,
			Function<I, O> handshakeHandler
	);

	CreativeTabHelper createCreativeTabHelper(CreativeModeInventoryScreen creativeScreen);

	<T> boolean isInWithLocalFallback(TagKey<T> tagKey, Holder<T> holder);

	/// Whether the player wears something to glide with. Main asks vanilla, but on 1.21.1 vanilla only knows
	/// its own elytra item, and each loader has its own hook for modded ones.
	boolean canUseElytra(Player player);
}
