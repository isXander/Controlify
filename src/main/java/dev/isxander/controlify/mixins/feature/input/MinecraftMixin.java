/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.mixins.feature.input;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.isxander.controlify.impl.ingame.PickBlockAccessor;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin implements PickBlockAccessor {
	@Unique private final ThreadLocal<Boolean> useNbtPick = ThreadLocal.withInitial(() -> null);

	@Shadow
	protected abstract void pickBlock();

	@Override
	public void controlify$pickBlock() {
		this.pickBlockWithOverride(false);
	}

	@Override
	public void controlify$pickBlockWithNbt() {
		this.pickBlockWithOverride(true);
	}

	@Unique private void pickBlockWithOverride(boolean withNbt) {
		this.useNbtPick.set(withNbt);
		try {
			this.pickBlock();
		} finally {
			// 1.21.1: control is only checked for some targets, so clear it here or it leaks into the next keyboard pick
			this.useNbtPick.remove();
		}
	}

	@ModifyExpressionValue(
			method = "pickBlock",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/gui/screens/Screen;hasControlDown()Z"
			)
	)
	private boolean shouldUseNbtPick(boolean hasControlDown) {
		Boolean useNbtPick = this.useNbtPick.get();
		if (useNbtPick != null) {
			return useNbtPick;
		}
		return hasControlDown;
	}
}
