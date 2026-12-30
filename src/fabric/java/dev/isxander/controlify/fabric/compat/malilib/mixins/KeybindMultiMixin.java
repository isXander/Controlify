/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.fabric.compat.malilib.mixins;

//? if malilib {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.isxander.controlify.impl.action.ActionProxyTarget;
import dev.isxander.controlify.impl.action.proxy.KeyEmulationContext;
import dev.isxander.controlify.impl.utils.MinecraftUtil;
import fi.dy.masa.malilib.hotkeys.IHotkeyCallback;
import fi.dy.masa.malilib.hotkeys.IKeybind;
import fi.dy.masa.malilib.hotkeys.KeyAction;
import fi.dy.masa.malilib.hotkeys.KeybindMulti;
import fi.dy.masa.malilib.hotkeys.KeybindSettings;
import net.minecraft.client.input.KeyEvent;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Drives a malilib hotkey without its keys. Controller state is kept apart from malilib's own
/// `pressed` field, which is recomputed from the physical keys on every keyboard event.
@Mixin(KeybindMulti.class)
public abstract class KeybindMultiMixin implements ActionProxyTarget {
	@Shadow
	private KeybindSettings settings;

	@Shadow
	private @Nullable IHotkeyCallback callback;

	/// Whether the controller input is held, even if the hotkey's context doesn't currently apply.
	@Unique
	private boolean controlify$sourceDown;

	/// Whether the controller is holding this hotkey.
	@Unique
	private boolean controlify$down;

	@Override
	public void controlify$click() {
		// A pulse with nothing held is already forwarded as a short hold, so acting here would trigger twice.
	}

	@Override
	public void controlify$setDown(boolean sourceDown) {
		boolean pressed = sourceDown && !this.controlify$sourceDown;
		this.controlify$sourceDown = sourceDown;

		if (!this.controlify$isContextActive()) {
			// Like malilib, drop the hotkey silently. It needs a fresh press once the context applies again.
			this.controlify$down = false;
		} else if (pressed) {
			this.controlify$down = true;
			this.controlify$trigger(KeyAction.PRESS);
		} else if (!sourceDown && this.controlify$down) {
			this.controlify$down = false;
			this.controlify$trigger(KeyAction.RELEASE);
		}
	}

	@ModifyReturnValue(method = {"isPressed", "isKeybindHeld"}, at = @At("RETURN"))
	private boolean includeControllerState(boolean original) {
		return original || this.controlify$down;
	}

	/// Malilib would count the emulated key as held, which blocks hotkeys that don't allow extra keys.
	@Inject(method = "onKeyInputPre", at = @At("HEAD"), cancellable = true)
	private static void ignoreEmulatedKey(KeyEvent event, int action, CallbackInfo ci) {
		if (event.key() == KeyEmulationContext.KEY.getValue()) {
			ci.cancel();
		}
	}

	@Unique
	private void controlify$trigger(KeyAction action) {
		KeyAction activateOn = this.settings.getActivateOn();
		if (this.callback != null && (activateOn == KeyAction.BOTH || activateOn == action)) {
			this.callback.onKeyAction(action, (IKeybind) this);
		}
	}

	@Unique
	private boolean controlify$isContextActive() {
		return switch (this.settings.getContext()) {
			case INGAME -> MinecraftUtil.getScreen() == null;
			case GUI -> MinecraftUtil.getScreen() != null;
			case ANY -> true;
		};
	}
}
//?}
