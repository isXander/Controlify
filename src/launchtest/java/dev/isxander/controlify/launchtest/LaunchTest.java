/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.launchtest;

import dev.isxander.controlify.api.InputMode;
import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.config.settings.GlobalSettings;
import dev.isxander.controlify.impl.config.settings.profile.ProfileSettings;
import dev.isxander.controlify.impl.contextual.RuleSetManager;
import dev.isxander.controlify.impl.controller.ControllerImpl;
import dev.isxander.controlify.impl.driver.steam.SteamApiMode;
import dev.isxander.controlify.impl.gui.screen.ControlifySettingsScreen;
import dev.isxander.controlify.impl.gui.screen.ControllerConfigScreenFactory;
import dev.isxander.controlify.impl.gui.screen.GlobalSettingsScreenFactory;
import dev.isxander.controlify.impl.gui.screen.ProfileSelectionScreen;
import dev.isxander.controlify.impl.gui.screen.RadialMenuEditScreen;
import dev.isxander.controlify.impl.gui.screen.RadialMenuScreen;
import dev.isxander.controlify.impl.utils.CUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

import static dev.isxander.sdl.SdlGamepad.*;

/// Plays through the game with a virtual controller, then exits with 0, or with anything else if something failed.
///
/// This replaces the client gametests of later versions, as Fabric's API for them does not exist for 1.21.1.
/// It uses no loader API, so the same mod runs on Fabric and NeoForge.
public final class LaunchTest {
	private static final long STEP_TIMEOUT_MILLIS = 60_000;

	private final Minecraft minecraft;
	private VirtualController controller;

	private LaunchTest(Minecraft minecraft) {
		this.minecraft = minecraft;
	}

	public static void start(Minecraft minecraft) {
		var thread = new Thread(() -> {
			try {
				new LaunchTest(minecraft).run();
			} catch (Throwable t) {
				t.printStackTrace();
				LaunchTestFailures.exitWithFailure(t.toString());
			}
		}, "Launch test");
		thread.setDaemon(true);
		thread.start();
	}

	private void run() {
		this.waitForTitleScreen();

		// Applies every mixin that the game has not needed yet, which throws if one is broken
		this.runOnClient(() -> MixinEnvironment.getCurrentEnvironment().audit());
		LaunchTestFailures.throwIfFailed();
		log("Audited mixins");

		this.connectController();
		this.openControlifyScreens();
		this.playInWorld();

		LaunchTestFailures.throwIfFailed();
		LaunchTestFailures.pass();
		log("CONTROLIFY LAUNCH TEST PASSED");
		this.runOnClient(this.minecraft::stop);
	}

	private void waitForTitleScreen() {
		this.waitFor("the title screen", () -> {
			if (this.minecraft.screen instanceof AccessibilityOnboardingScreen) {
				this.minecraft.options.onboardingAccessibilityFinished();
				this.minecraft.setScreen(new TitleScreen());
			}
			return this.minecraft.isGameLoadFinished()
					&& this.minecraft.getOverlay() == null
					&& this.minecraft.screen instanceof TitleScreen;
		});
		this.screenshot("title");
	}

	private void connectController() {
		this.runOnClient(() -> {
			// CI has no window manager to focus the window
			this.minecraft.options.pauseOnLostFocus = false;
			GlobalSettings settings = Controlify.instance().config().getSettings().globalSettings();
			settings.outOfFocusInput = true;
			// never touch a Steam client that happens to run on this machine
			settings.steamApiSpacewar = SteamApiMode.DISABLED;

			this.controller = VirtualController.attach();
		});
		this.waitFor("the virtual controller", () -> Controlify.instance().getCurrentController().isPresent());
		this.press(SDL_GAMEPAD_BUTTON_DPAD_DOWN);
		this.waitFor("controller input mode", () -> Controlify.instance().currentInputMode() == InputMode.CONTROLLER);
		this.screenshot("title_controller");
	}

	private void openControlifyScreens() {
		this.openScreen("settings", ControlifySettingsScreen::new);
		this.openScreen("global_settings", GlobalSettingsScreenFactory::createGlobalSettingsScreen);
		this.openScreen("profile_selection", ProfileSelectionScreen::new);
		this.openScreen("profile_settings", parent -> ControllerConfigScreenFactory.generateConfigScreen(
				parent, currentController().settings(), ProfileSettings.createDefault(), currentController()));
		this.openScreen("radial_menu_editor", parent -> new RadialMenuEditScreen(parent, currentController()));
		this.runOnClient(() -> this.minecraft.setScreen(new TitleScreen()));
	}

	private void playInWorld() {
		this.runOnClient(() -> {
			var rules = new GameRules();
			rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
			this.minecraft.createWorldOpenFlows().createFreshLevel(
					"launchtest",
					new LevelSettings("launchtest", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
					new WorldOptions(0, false, false),
					registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
							.getHolderOrThrow(WorldPresets.FLAT)
							.value()
							.createWorldDimensions(),
					this.minecraft.screen
			);
		});
		this.waitFor("the world", () -> this.minecraft.level != null
				&& this.minecraft.player != null
				&& this.minecraft.player.onGround()
				&& this.minecraft.screen == null);
		this.sleep(2000);
		this.screenshot("world");

		this.runOnClient(() -> check(
				RuleSetManager.GUIDE_RULES.getRuleEngine(this.minecraft.level, CUtil.rl("in_game")).isPresent(),
				"No in-game button guide rules were loaded"
		));

		Vec3 start = this.computeOnClient(() -> this.minecraft.player.position());
		this.setAxis(SDL_GAMEPAD_AXIS_LEFTY, Short.MIN_VALUE);
		this.waitFor("the left stick to move the player", () -> this.minecraft.player.position().distanceTo(start) > 1);
		this.setAxis(SDL_GAMEPAD_AXIS_LEFTY, (short) 0);

		float yaw = this.computeOnClient(() -> this.minecraft.player.getYRot());
		this.setAxis(SDL_GAMEPAD_AXIS_RIGHTX, Short.MAX_VALUE);
		this.waitFor("the right stick to turn the player", () -> Math.abs(this.minecraft.player.getYRot() - yaw) > 5);
		this.setAxis(SDL_GAMEPAD_AXIS_RIGHTX, (short) 0);

		this.hold(SDL_GAMEPAD_BUTTON_SOUTH, "a jump", () -> !this.minecraft.player.onGround());

		this.runOnClient(() -> {
			var server = this.minecraft.getSingleplayerServer();
			var id = this.minecraft.player.getUUID();
			server.execute(() -> {
				var player = server.getPlayerList().getPlayer(id);
				// ignores the invulnerability that a player has for a while after joining
				player.hurt(player.damageSources().fellOutOfWorld(), 1);
			});
		});
		this.waitFor("damage to rumble the controller", () -> this.controller.hasRumbled());

		this.pressToOpen(SDL_GAMEPAD_BUTTON_NORTH, "inventory", InventoryScreen.class);
		this.pressToClose(SDL_GAMEPAD_BUTTON_EAST);
		this.pressToOpen(SDL_GAMEPAD_BUTTON_DPAD_UP, "chat", ChatScreen.class);
		this.pressToClose(SDL_GAMEPAD_BUTTON_EAST);
		this.hold(SDL_GAMEPAD_BUTTON_DPAD_RIGHT, "the radial menu", () -> {
			if (!(this.minecraft.screen instanceof RadialMenuScreen)) {
				return false;
			}
			this.takeScreenshot("radial_menu");
			return true;
		});
		this.waitFor("the radial menu to close", () -> this.minecraft.screen == null);
		this.pressToOpen(SDL_GAMEPAD_BUTTON_START, "pause", PauseScreen.class);

		// reloads every listener again, now with a level
		var reload = this.computeOnClient(this.minecraft::reloadResourcePacks);
		reload.join();
		this.waitFor("the resource reload", () -> this.minecraft.getOverlay() == null);

		this.runOnClient(() -> {
			this.minecraft.level.disconnect();
			this.minecraft.disconnect();
			this.minecraft.setScreen(new TitleScreen());
		});
		this.sleep(500);
	}

	private void openScreen(String name, Function<Screen, Screen> factory) {
		this.runOnClient(() -> this.minecraft.setScreen(factory.apply(this.minecraft.screen)));
		this.sleep(500);
		this.screenshot(name);
	}

	private void pressToOpen(int button, String name, Class<? extends Screen> screenType) {
		this.hold(button, "the " + name + " screen", () -> screenType.isInstance(this.minecraft.screen));
		this.sleep(500);
		this.screenshot(name);
	}

	private void pressToClose(int button) {
		this.hold(button, "the screen to close", () -> this.minecraft.screen == null);
		this.sleep(200);
	}

	private void press(int button) {
		this.runOnClient(() -> this.controller.setButton(button, true));
		this.sleep(100);
		this.runOnClient(() -> this.controller.setButton(button, false));
		this.sleep(100);
	}

	private void hold(int button, String description, BooleanSupplier until) {
		this.runOnClient(() -> this.controller.setButton(button, true));
		this.sleep(100);
		// most actions happen on release, but a radial menu closes on it
		if (button != SDL_GAMEPAD_BUTTON_DPAD_RIGHT && button != SDL_GAMEPAD_BUTTON_SOUTH) {
			this.runOnClient(() -> this.controller.setButton(button, false));
		}
		this.waitFor(description, until);
		this.runOnClient(() -> this.controller.setButton(button, false));
		this.sleep(100);
	}

	private void setAxis(int axis, short value) {
		this.runOnClient(() -> this.controller.setAxis(axis, value));
	}

	private void screenshot(String name) {
		this.runOnClient(() -> this.takeScreenshot(name));
	}

	private void takeScreenshot(String name) {
		Screenshot.grab(this.minecraft.gameDirectory, name + ".png", this.minecraft.getMainRenderTarget(), message -> {});
	}

	private void waitFor(String description, BooleanSupplier condition) {
		log("Waiting for " + description);
		long deadline = System.currentTimeMillis() + STEP_TIMEOUT_MILLIS;
		while (!this.computeOnClient(condition::getAsBoolean)) {
			LaunchTestFailures.throwIfFailed();
			if (System.currentTimeMillis() > deadline) {
				this.screenshot("timeout");
				this.sleep(1000);
				throw new AssertionError("Timed out waiting for " + description + " on screen "
						+ this.computeOnClient(() -> String.valueOf(this.minecraft.screen)));
			}
			this.sleep(50);
		}
	}

	private void runOnClient(Runnable runnable) {
		this.minecraft.submit(runnable).join();
	}

	private <T> T computeOnClient(Supplier<T> supplier) {
		return this.minecraft.submit(supplier).join();
	}

	private void sleep(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}

	private static ControllerImpl currentController() {
		return Controlify.instance().getCurrentController().orElseThrow();
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static void log(String message) {
		System.out.println("[Launch test] " + message);
	}
}
