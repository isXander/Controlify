/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.feature.patches.sprintfix;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.isxander.controlify.impl.Controlify;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {
	/**
	 * In vanilla, sprinting can start when the forward impulse is above just
	 * <code>0.00001</code>. This makes little sense when controller players have toggle-sprint
	 * enabled, and they're creeping around with minimal input.
	 * Making this <code>>=0.8</code> instead of <code>>0.00001</code> makes a lot more sense.
	 * <p>
	 * There is no need to hide this behind keyboard movement setting, since keyboards will only ever see a
	 * y of <code>0</code> or <code>1</code>, so the point in between where sprinting begins is irrelevant.
	 * However, we do so anyway just for the sake of preventing any modifications to movement code with this toggle on.
	 * <p>
	 * This mixin retains parity with <1.21.5, where sprinting was only allowed at >=0.8f, 1.21.5 removed this,
	 * since it does nto affect vanilla keyboard players.
	 * <p>
	 * 1.21.1: vanilla already requires >=0.8f, except underwater, so that is the only case reaching this call.
	 * Both holding sprint and double-tapping go through it.
	 *
	 * @param instance the receiver
	 * @param original the original call to {@link Input#hasForwardImpulse()}
	 * @return if the client input state satisfies sprinting
	 */
	@WrapOperation(method = "hasEnoughImpulseToStartSprinting", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/Input;hasForwardImpulse()Z"))
	private boolean requireSignificantImpulseToSprint(Input instance, Operation<Boolean> original) {
		if (Controlify.instance().currentInputMode().isController()
				&& !Controlify.instance().config().getSettings().globalSettings().shouldUseKeyboardMovement()) {
			return hasSignificantForwardImpulse(instance);
		}

		return original.call(instance);
	}

	@Unique private boolean hasSignificantForwardImpulse(Input input) {
		return input.getMoveVector().y >= 0.8f;
	}
}
