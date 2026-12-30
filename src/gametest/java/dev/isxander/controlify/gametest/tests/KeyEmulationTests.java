/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.gametest.tests;

import com.mojang.blaze3d.platform.InputConstants;
import dev.isxander.controlify.api.InputMode;
import dev.isxander.controlify.api.action.ActionBinding;
import dev.isxander.controlify.api.input.LogicalInput;
import dev.isxander.controlify.gametest.framework.TestUnitWorldContext;
import dev.isxander.controlify.gametest.framework.controller.ControlifyGameTestContext;
import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.action.ControlifyActions;
import dev.isxander.controlify.impl.input.mapping.GamepadInputs;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import dev.isxander.sdl.SdlGamepad;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/// Exercises mods that compare raw key events with their key mapping's bound key. Modelled on the Create mod's
/// toolbox, a menu that opens when its key is pressed and closes when it's released.
@SuppressWarnings("UnstableApiUsage")
public class KeyEmulationTests implements FabricClientGameTest, ClientModInitializer {
	private static final String MENU_NAME = "key.controlify_test.menu";
	private static final KeyMapping MENU = new KeyMapping(MENU_NAME, InputConstants.KEY_K, KeyMapping.Category.MISC);
	/// Bound to the same key, so sending the real key would trigger it too.
	private static final KeyMapping OTHER = new KeyMapping("key.controlify_test.other", InputConstants.KEY_K, KeyMapping.Category.MISC);

	private static int opened;
	private static int clicksInListener;
	private static boolean otherTriggered;

	@Override
	public void onInitializeClient() {
		KeyMappingHelper.registerKeyMapping(MENU);
		KeyMappingHelper.registerKeyMapping(OTHER);
	}

	public static void onRawKey(int action, KeyEvent event) {
		if (action != InputConstants.PRESS || MinecraftUtil.getScreen() != null) {
			return;
		}
		if (event.key() == KeyMappingHelper.getBoundKeyOf(OTHER).getValue()) {
			otherTriggered = true;
		}
		if (event.key() == KeyMappingHelper.getBoundKeyOf(MENU).getValue()) {
			while (MENU.consumeClick()) {
				clicksInListener++;
			}
			opened++;
			MinecraftUtil.setScreen(new HoldMenuScreen());
		}
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		var controlify = new ControlifyGameTestContext(context);
		controlify.resetSettings();

		try (var controller = controlify.virtualControllerBuilder().withXbox().attach();
			var world = new TestUnitWorldContext(context)) {
			context.runOnClient(_ -> {
				var actions = controller.getControllerImpl().input().getAllActions();
				actions.forEach(action -> action.setBindings(List.of()));
				var menuAction = actions.stream()
					.filter(action -> action.spec().id().getNamespace().equals(ControlifyActions.MODDED_ACTION_NAMESPACE)
						&& action.spec().id().getPath().equals(MENU_NAME))
					.findFirst()
					.orElseThrow(() -> new AssertionError("No automatic action for " + MENU_NAME));
				menuAction.setBindings(List.of(ActionBinding.of(new LogicalInput.Single(GamepadInputs.NORTH_BUTTON))));
				Controlify.instance().setCurrentController(controller.getControllerImpl(), true);
				Controlify.instance().setInputMode(InputMode.CONTROLLER);
			});
			context.waitTicks(2);

			holdMenu(context, controller::holdButton, controller::releaseButton, 1);

			// An unbound mapping must work the same.
			context.runOnClient(_ -> {
				MENU.setKey(InputConstants.UNKNOWN);
				KeyMapping.resetMapping();
			});
			holdMenu(context, controller::holdButton, controller::releaseButton, 2);
		} finally {
			context.runOnClient(_ -> {
				MENU.setKey(MENU.getDefaultKey());
				KeyMapping.resetMapping();
			});
			controlify.resetSettings();
		}
	}

	private static void holdMenu(ClientGameTestContext context, ButtonInput hold, ButtonInput release, int expectedOpened) {
		hold.accept(SdlGamepad.SDL_GAMEPAD_BUTTON_NORTH);
		context.waitForScreen(HoldMenuScreen.class);
		context.waitTicks(10);
		context.runOnClient(_ -> {
			check(MinecraftUtil.getScreen() instanceof HoldMenuScreen, "Menu closed while its button was held");
			check(opened == expectedOpened, "Menu opened " + opened + " times instead of " + expectedOpened);
			check(clicksInListener == expectedOpened, "Listener saw " + clicksInListener + " clicks instead of " + expectedOpened);
		});

		release.accept(SdlGamepad.SDL_GAMEPAD_BUTTON_NORTH);
		context.waitFor(_ -> MinecraftUtil.getScreen() == null, 20);
		context.waitTicks(5);
		context.runOnClient(_ -> {
			check(opened == expectedOpened, "Menu reopened after its button was released");
			check(!MENU.isDown(), "Key mapping still down after its button was released");
			check(!MENU.consumeClick(), "Key mapping has a leftover click");
			check(!otherTriggered, "A mapping sharing the key was triggered");
			check(Controlify.instance().currentInputMode() == InputMode.CONTROLLER, "Emulated key changed the input mode");
		});
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	@FunctionalInterface
	private interface ButtonInput {
		void accept(int button);
	}

	private static class HoldMenuScreen extends Screen {
		private HoldMenuScreen() {
			super(Component.literal("Hold menu"));
		}

		@Override
		public boolean keyReleased(KeyEvent event) {
			if (MENU.matches(event)) {
				this.onClose();
				return true;
			}
			return super.keyReleased(event);
		}
	}
}
