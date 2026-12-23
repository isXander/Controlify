/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.ingame;

import net.minecraft.world.phys.Vec2;
import org.apache.commons.lang3.Validate;
import net.minecraft.client.player.Input;

public class DualInput extends Input {
	private final Input input1, input2;

	/// Whether a controller input wants to sprint. 1.21.1 has no sprint flag on [Input], see `LocalPlayerMixin`.
	public boolean sprinting;

	public DualInput(Input input1, Input input2) {
		Validate.isTrue(!(input1 instanceof DualInput), "Cannot nest DualInputs");
		Validate.isTrue(!(input2 instanceof DualInput), "Cannot nest DualInputs");

		this.input1 = input1;
		this.input2 = input2;
	}

	@Override
	public void tick(boolean slowDown, float movementMultiplier) {
		// 1.21.1: slowed after summing, as slowing each input first would let two inputs sneak at double speed
		input1.tick(false, movementMultiplier);
		input2.tick(false, movementMultiplier);

		Vec2 input1MoveVec = InGameInputHandler.getMoveVec(input1);
		Vec2 input2MoveVec = InGameInputHandler.getMoveVec(input2);
		this.setMoveVec(
				Math.clamp(input1MoveVec.y + input2MoveVec.y, -1, 1),
				Math.clamp(input1MoveVec.x + input2MoveVec.x, -1, 1)
		);

		if (slowDown) {
			this.setMoveVec(this.forwardImpulse * movementMultiplier, this.leftImpulse * movementMultiplier);
		}

		this.up = input1.up || input2.up;
		this.down = input1.down || input2.down;
		this.left = input1.left || input2.left;
		this.right = input1.right || input2.right;
		this.jumping = input1.jumping || input2.jumping;
		this.shiftKeyDown = input1.shiftKeyDown || input2.shiftKeyDown;
		this.sprinting = isSprinting(input1) || isSprinting(input2);
	}

	private void setMoveVec(float forward, float left) {
		this.forwardImpulse = forward;
		this.leftImpulse = left;
	}

	private static boolean isSprinting(Input input) {
		return input instanceof ControllerPlayerMovement movement && movement.sprinting;
	}
}
