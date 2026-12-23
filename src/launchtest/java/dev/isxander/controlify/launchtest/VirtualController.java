/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.launchtest;

import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.driver.sdl.SDLException;
import dev.isxander.controlify.launchtest.mixin.SDLControllerBackendAccessor;
import dev.isxander.sdl.Sdl;
import dev.isxander.sdl.SdlGamepad;
import dev.isxander.sdl.SdlJoystick;
import dev.isxander.sdl.SdlJoystickHandle;
import dev.isxander.sdl.SdlJoystickId;
import dev.isxander.sdl.SdlVirtualJoystickDesc;

/// An Xbox controller simulated by SDL. All methods must be called on the client thread.
final class VirtualController {
	// every button and axis up to these is available, so SDL's gamepad and joystick indices are the same
	private static final int NUM_BUTTONS = SdlGamepad.SDL_GAMEPAD_BUTTON_DPAD_RIGHT + 1;
	private static final int NUM_AXES = SdlGamepad.SDL_GAMEPAD_AXIS_RIGHT_TRIGGER + 1;

	private final Sdl sdl;
	private final SdlJoystickHandle handle;
	private volatile boolean rumbled;

	private VirtualController(Sdl sdl) {
		this.sdl = sdl;

		SdlJoystickId id = sdl.joystick().SDL_AttachVirtualJoystick(new SdlVirtualJoystickDesc(
				SdlJoystick.SDL_JOYSTICK_TYPE_GAMEPAD,
				0x45e,
				0x2ff,
				NUM_AXES,
				NUM_BUTTONS,
				0,
				0,
				(1 << NUM_BUTTONS) - 1,
				(1 << NUM_AXES) - 1,
				"Virtual Xbox Controller",
				null,
				null,
				null,
				userdata -> {},
				(userdata, playerIndex) -> {},
				(userdata, low, high) -> {
					this.rumbled |= low != 0 || high != 0;
					return true;
				},
				(userdata, left, right) -> true,
				(userdata, red, green, blue) -> true,
				(userdata, effect) -> true,
				(userdata, enabled) -> true,
				userdata -> {}
		));
		if (id.value() == 0) {
			throw SDLException.useSDLError(sdl, "Failed to attach virtual joystick");
		}

		this.handle = sdl.joystick().SDL_OpenJoystick(id);
		if (this.handle.isNull()) {
			throw SDLException.useSDLError(sdl, "Failed to open virtual joystick");
		}

		// Triggers rest at the end of their raw range
		this.setAxis(SdlGamepad.SDL_GAMEPAD_AXIS_LEFT_TRIGGER, Short.MIN_VALUE);
		this.setAxis(SdlGamepad.SDL_GAMEPAD_AXIS_RIGHT_TRIGGER, Short.MIN_VALUE);
	}

	static VirtualController attach() {
		var backend = Controlify.instance().getControllerCoordinator().orElseThrow().backend();
		if (backend == null) {
			throw new AssertionError("Controlify has no controller backend");
		}
		return new VirtualController(((SDLControllerBackendAccessor) backend).controlify_launchtest$getSdl());
	}

	void setButton(int button, boolean down) {
		if (!this.sdl.joystick().SDL_SetJoystickVirtualButton(this.handle, button, down)) {
			throw SDLException.useSDLError(this.sdl, "Failed to set virtual button " + button);
		}
	}

	void setAxis(int axis, short value) {
		if (!this.sdl.joystick().SDL_SetJoystickVirtualAxis(this.handle, axis, value)) {
			throw SDLException.useSDLError(this.sdl, "Failed to set virtual axis " + axis);
		}
	}

	boolean hasRumbled() {
		return this.rumbled;
	}
}
