/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.fabric.impl.platform.client;

import dev.isxander.controlify.impl.platform.client.CreativeTabHelper;
import dev.isxander.controlify.impl.platform.client.HudRenderLayer;
import dev.isxander.controlify.impl.platform.client.PlatformClientUtilImpl;
import dev.isxander.controlify.impl.platform.client.events.DisconnectedEvent;
import dev.isxander.controlify.impl.platform.client.events.LifecycleEvent;
import dev.isxander.controlify.impl.platform.client.events.ScreenRenderEvent;
import dev.isxander.controlify.impl.platform.client.events.TickEvent;
import dev.isxander.controlify.impl.platform.client.resource.ControlifyReloadListener;
import dev.isxander.controlify.fabric.mixins.KeyBindingRegistryImplAccessor;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientLoginNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.entity.event.v1.EntityElytraEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.fabric.api.tag.client.v1.ClientTags;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.Holder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

public class FabricPlatformClientImpl implements PlatformClientUtilImpl {
	@Override
	public void registerClientTickStarted(TickEvent event) {
		ClientTickEvents.START_CLIENT_TICK.register(event::onTick);
	}

	@Override
	public void registerClientTickEnded(TickEvent event) {
		ClientTickEvents.END_CLIENT_TICK.register(event::onTick);
	}

	@Override
	public void registerClientStopping(LifecycleEvent event) {
		ClientLifecycleEvents.CLIENT_STOPPING.register(event::onLifecycle);
	}

	@Override
	public void registerClientDisconnected(DisconnectedEvent event) {
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			event.onDisconnected(client);
		});
	}

	@Override
	public void registerClientTagsUpdated(LifecycleEvent event) {
		CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> {
			if (client) {
				event.onLifecycle(Minecraft.getInstance());
			}
		});
	}

	@Override
	public void registerAssetReloadListener(ControlifyReloadListener reloadListener) {
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new FabricReloadListener(reloadListener));
	}

	@Override
	public void registerBuiltinResourcePack(ResourceLocation id, Component displayName) {
		ResourceManagerHelper.registerBuiltinResourcePack(
				id,
				FabricLoader.getInstance().getModContainer("controlify").orElseThrow(),
				displayName,
				ResourcePackActivationType.NORMAL
		);
	}

	@Override
	public void registerPostScreenRender(ScreenRenderEvent event) {
		ScreenEvents.BEFORE_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			//? if >=26.4 {
			/*ScreenEvents.afterExtract(screen).register((_, graphics) -> {
				event.onRender(screen, graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
			});
			*///?} else {
			ScreenEvents.afterRender(screen).register((renderedScreen, graphics, mouseX, mouseY, tickDelta) -> {
				event.onRender(screen, graphics, mouseX, mouseY, tickDelta);
			});
			//?}
		});
	}

	@Override
	public void addHudLayer(ResourceLocation id, HudRenderLayer renderLayer) {
		//? if >=26.4 {
		//HudElementRegistry.addLast(id, graphics -> renderLayer.render(graphics, graphics.deltaTracker()));
		//?} else {
		HudRenderCallback.EVENT.register(renderLayer::render);
		//?}
	}

	@Override
	public Collection<KeyMapping> getModdedKeyMappings() {
		return KeyBindingRegistryImplAccessor.getCustomKeys();
	}

	@Override
	public <I, O> void setupClientsideHandshake(ResourceLocation handshakeId, StreamCodec<FriendlyByteBuf, I> clientBoundCodec, StreamCodec<FriendlyByteBuf, O> serverBoundCodec, Function<I, O> handshakeHandler) {
		ClientLoginNetworking.registerGlobalReceiver(handshakeId, (client, handler, buf, listenerAdder) -> {
			I decodedInput = clientBoundCodec.decode(buf);
			O decodedOutput = handshakeHandler.apply(decodedInput);

			FriendlyByteBuf encodedOutput = PacketByteBufs.create();
			serverBoundCodec.encode(encodedOutput, decodedOutput);

			return CompletableFuture.completedFuture(encodedOutput);
		});
	}

	@Override
	public CreativeTabHelper createCreativeTabHelper(CreativeModeInventoryScreen creativeScreen) {
		return new FAPIApiCreativeTabHelper(creativeScreen);
	}

	@Override
	public <T> boolean isInWithLocalFallback(TagKey<T> tagKey, Holder<T> holder) {
		return ClientTags.isInWithLocalFallback(tagKey, holder);
	}

	@Override
	public boolean canUseElytra(Player player) {
		if (!EntityElytraEvents.ALLOW.invoker().allowElytraFlight(player)) {
			return false;
		}

		ItemStack chestStack = player.getItemBySlot(EquipmentSlot.CHEST);
		return EntityElytraEvents.CUSTOM.invoker().useCustomElytra(player, false)
				|| chestStack.is(Items.ELYTRA) && ElytraItem.isFlyEnabled(chestStack);
	}
}
