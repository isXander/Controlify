/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.fabric.compat.malilib;

//? if malilib {
import dev.isxander.controlify.api.ControlifyEntrypoint;
import dev.isxander.controlify.api.action.ActionSpec;
import dev.isxander.controlify.api.action.ActionSpecBuilder;
import dev.isxander.controlify.api.action.BuiltinActionLayers;
import dev.isxander.controlify.api.screenop.ScreenBehaviours;
import dev.isxander.controlify.api.screenop.ScreenopEvents;
import dev.isxander.controlify.api.screenop.VirtualMouseMode;
import dev.isxander.controlify.impl.action.ActionProxyTarget;
import dev.isxander.controlify.impl.action.ActionSpecRegistryImpl;
import dev.isxander.controlify.impl.action.ControlifyActions;
import dev.isxander.controlify.impl.action.proxy.ActionProxyManagerImpl;
import dev.isxander.controlify.impl.platform.main.PlatformMainUtil;
import dev.isxander.controlify.impl.utils.CUtil;
import fi.dy.masa.malilib.event.InputEventHandler;
import fi.dy.masa.malilib.gui.GuiBase;
import fi.dy.masa.malilib.hotkeys.IHotkey;
import fi.dy.masa.malilib.hotkeys.KeybindCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Locale;

/// Registers an unbound action for every malilib hotkey, which covers every mod built on malilib.
public class MalilibExtension implements ControlifyEntrypoint {
	@Override
	public void onControlifyInitialize() {
		if (!PlatformMainUtil.isModLoaded("malilib")) {
			return;
		}
		ActionProxyManagerImpl.Events.REGISTER_AUTOMATIC_PROXIES.subscribeForever(proxies -> {
			for (KeybindCategory category : InputEventHandler.getKeybindManager().getKeybindCategories()) {
				for (IHotkey hotkey : category.getHotkeys()) {
					try {
						this.registerHotkey(proxies, category, hotkey);
					} catch (Exception e) {
						CUtil.LOGGER.error("Failed to register malilib hotkey: {}/{}", category.getModName(), hotkey.getName(), e);
					}
				}
			}
		});
		// Malilib's widgets aren't part of vanilla's focus system, so its screens can only be used with a cursor.
		ScreenopEvents.REGISTER_SCREEN_BEHAVIOURS.subscribeForever(registry -> registry.register(GuiBase.class, context -> {
			context.virtualMouse().setDefaultMode(VirtualMouseMode.ENABLED);
			return ScreenBehaviours.chain();
		}));
	}

	private void registerHotkey(ActionProxyManagerImpl proxies, KeybindCategory category, IHotkey hotkey) {
		// Skips excluded hotkeys, and those already registered because their mod lists them in several categories.
		if (!(hotkey.getKeybind() instanceof ActionProxyTarget target)
				|| !proxies.shouldAutomaticallyProxyTarget(target)) {
			return;
		}

		Identifier id = uniqueId(category, hotkey);
		ActionSpecBuilder spec = ActionSpec.builder()
				.id(id)
				.name(Component.literal(hotkey.getConfigGuiDisplayName()))
				.category(Component.literal(category.getModName() + ": " + category.getCategory()))
				.layer(layersFor(hotkey));
		String comment = hotkey.getComment();
		if (comment != null) {
			spec.description(Component.literal(comment).withStyle(ChatFormatting.GRAY));
		}

		ActionSpecRegistryImpl.INSTANCE.register(spec.build());
		proxies.proxyTarget(id, target, _ -> false);
	}

	/// Mods can give several hotkeys the same name. Tweakeroo does this for a hotkey that acts while held
	/// and the one that toggles the matching option. Later ones are numbered.
	private static Identifier uniqueId(KeybindCategory category, IHotkey hotkey) {
		Identifier baseId = Identifier.fromNamespaceAndPath(
				ControlifyActions.MODDED_ACTION_NAMESPACE,
				"malilib/" + sanitise(category.getModName()) + "/" + sanitise(hotkey.getName())
		);
		Identifier id = baseId;
		for (int i = 2; ActionSpecRegistryImpl.INSTANCE.getSpec(id).isPresent(); i++) {
			id = baseId.withSuffix("_" + i);
		}
		return id;
	}

	/// Layers are fixed at registration, so changing a hotkey's context in malilib needs a restart to move its action.
	private static Identifier[] layersFor(IHotkey hotkey) {
		return switch (hotkey.getKeybind().getSettings().getContext()) {
			case INGAME -> new Identifier[]{BuiltinActionLayers.IN_GAME};
			case GUI -> new Identifier[]{BuiltinActionLayers.ANY_SCREEN};
			case ANY -> new Identifier[]{BuiltinActionLayers.IN_GAME, BuiltinActionLayers.ANY_SCREEN};
		};
	}

	private static String sanitise(String name) {
		return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
	}
}
//?}
