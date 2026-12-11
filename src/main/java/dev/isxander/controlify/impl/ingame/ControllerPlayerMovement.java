/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.ingame;

import dev.isxander.controlify.api.action.Action;
import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.action.ControlifyActions;
import dev.isxander.controlify.impl.controller.ControllerImpl;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.Nullable;

public class ControllerPlayerMovement extends ClientInput {
	private final ControllerImpl controller;
	private final LocalPlayer player;
	private boolean wasFlying, wasPassenger;
	private boolean sneakToggled, sprintToggled;

	public ControllerPlayerMovement(ControllerImpl controller, LocalPlayer player) {
		this.controller = controller;
		this.player = player;
	}

	@Override
	public void tick() {
		if (MinecraftUtil.getScreen() != null || player == null) {
			this.setMoveVec(0, 0);

			this.keyPresses = Input.EMPTY;

			return;
		}

		float forwardImpulse = ControlifyActions.WALK_FORWARD.on(controller).continuous().getContinuous()
				- ControlifyActions.WALK_BACKWARD.on(controller).continuous().getContinuous();
		float leftImpulse = ControlifyActions.WALK_LEFT.on(controller).continuous().getContinuous()
				- ControlifyActions.WALK_RIGHT.on(controller).continuous().getContinuous();

		if (Controlify.instance().config().getSettings().globalSettings().shouldUseKeyboardMovement()) {
			float threshold = controller.input().settings().buttonActivationThreshold;

			forwardImpulse = Math.abs(forwardImpulse) >= threshold ? Math.copySign(1, forwardImpulse) : 0;
			leftImpulse = Math.abs(leftImpulse) >= threshold ? Math.copySign(1, leftImpulse) : 0;
		}

		boolean jumping = keyPresses.jump();

		boolean up = forwardImpulse > 0;
		boolean down = forwardImpulse < 0;
		boolean left = leftImpulse > 0;
		boolean right = leftImpulse < 0;

		this.setMoveVec(forwardImpulse, leftImpulse);

		// a press and release within a single tick leaves no latch behind, so the pulse catches it
		Action jump = ControlifyActions.JUMP.on(controller);
		jumping = jump.pulse().consumeAllPulses() || jump.latch().isLatchActive();

		boolean flying = player.getAbilities().flying;
		boolean passenger = player.isPassenger();

		while (ControlifyActions.TOGGLE_SNEAK.on(controller).pulse().consumePulse()) {
			this.sneakToggled = !this.sneakToggled;
		}
		// a toggled sneak would otherwise dismount straight away, or end flight by descending into the ground
		if ((flying && !this.wasFlying) || (!flying && this.wasFlying && player.onGround())
				|| (passenger != this.wasPassenger)) {
			this.sneakToggled = false;
		}
		Action sneak = ControlifyActions.SNEAK.on(controller);
		sneak.pulse().consumeAllPulses();
		boolean shiftKeyDown = this.sneakToggled || sneak.latch().isLatchActive();

		while (ControlifyActions.TOGGLE_SPRINT.on(controller).pulse().consumePulse()) {
			this.sprintToggled = !this.sprintToggled;
		}
		// sprint only needs to be down for sprinting to start, so a click shorter than a tick still counts
		Action sprint = ControlifyActions.SPRINT.on(controller);
		boolean sprinting = this.sprintToggled || sprint.pulse().consumeAllPulses() || sprint.latch().isLatchActive();

		this.keyPresses = new Input(up, down, left, right, jumping, shiftKeyDown, sprinting);

		this.wasFlying = flying;
		this.wasPassenger = passenger;
	}

	private void setMoveVec(float forward, float left) {
		/*
		Starting 25w02a, movement vector is normalised (length set to 1). This won't work in analogue input, as
		it would mean you wouldn't be able to move any slower than full speed. So instead, Controlify *limits* the
		vector length to 1, but doesn't normalise it.
		With regular thumb-sticks, circularity is already a thing,
		so this won't actually make any difference for most people.
		But custom joystick configurations may produce irregular results, hence this is necessary.
		 */
		this.moveVector = new Vec2(left, forward);
		float length = this.moveVector.length();
		if (length > 1) {
			this.moveVector = this.moveVector.scale(1f / length);
		}
	}

	public static void updatePlayerInput(@Nullable LocalPlayer player) {
		if (player == null) {
			return;
		}

		if (shouldBeControllerInput()) {
			player.input = new DualInput(
					new KeyboardInput(Minecraft.getInstance().options),
					new ControllerPlayerMovement(Controlify.instance().getCurrentController().get(), player)
			);
		} else if (!(player.input instanceof KeyboardInput)) {
			player.input = new KeyboardInput(Minecraft.getInstance().options);
		}
	}

	public static void ensureCorrectInput(@Nullable LocalPlayer player) {
		if (player == null) {
			return;
		}

		if (shouldBeControllerInput() && player.input.getClass() == KeyboardInput.class) {
			updatePlayerInput(player);
		}
	}

	public static boolean shouldBeControllerInput() {
		return Controlify.instance().getCurrentController().isPresent()
				&& Controlify.instance().currentInputMode().isController();
	}
}
