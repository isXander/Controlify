/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.driver.sdl;

import dev.isxander.controlify.impl.controller.ControllerImpl;
import dev.isxander.controlify.impl.controllermanager.ControllerType;
import dev.isxander.controlify.impl.input.mapping.JoystickInputs;
import dev.isxander.controlify.impl.controller.input.InputComponentImpl;
import dev.isxander.controlify.api.utils.event.EventSource;
import dev.isxander.controlify.impl.utils.log.ControlifyLogger;
import dev.isxander.sdl.*;
import net.minecraft.resources.ResourceLocation;

import java.nio.ByteBuffer;
import java.util.Set;
import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public class SDL3JoystickDriver extends SDLCommonDriver<SdlJoystickHandle> {

	private InputComponentImpl inputComponent;

	private final int numAxes, numButtons;
	private final Set<ResourceLocation> supportedAxes;
	private final Set<ResourceLocation> supportedButtons;

	public SDL3JoystickDriver(Sdl sdl, SdlJoystickHandle ptrJoystick, EventSource<SDLControllerEvent> eventSource, SdlJoystickId jid, ControllerType type, ControlifyLogger logger) {
		super(sdl, ptrJoystick, jid, eventSource, type, logger);

		this.numAxes = sdl.joystick().SDL_GetNumJoystickAxes(ptrJoystick);
		this.numButtons = sdl.joystick().SDL_GetNumJoystickButtons(ptrJoystick);

		this.supportedAxes = IntStream.range(0, this.numAxes)
				.boxed()
				.flatMap(i -> Stream.of(JoystickInputs.axis(i, false), JoystickInputs.axis(i, true)))
				.collect(Collectors.toSet());
		int numHats = sdl.joystick().SDL_GetNumJoystickHats(ptrJoystick);
		this.supportedButtons = Stream.concat(
				IntStream.range(0, this.numButtons).mapToObj(JoystickInputs::button),
				IntStream.range(0, numHats).boxed().flatMap(hat -> Arrays.stream(JoystickInputs.HatDirection.values())
						.map(direction -> JoystickInputs.hat(hat, direction))))
				.collect(Collectors.toSet());
	}

	@Override
	public void addComponents(ControllerImpl controller) {
		super.addComponents(controller);

		controller.addComponent(this.inputComponent = new InputComponentImpl(
				this.controllerType.id(),
				this.inputPipeline,
				this.supportedButtons,
				this.supportedAxes,
				false
		));
	}

	@Override
	public void update(ControllerImpl controller) {
		super.update(controller);
	}

	@Override
	protected SdlPropertiesId SDL_GetControllerProperties(SdlJoystickHandle ptrController) {
		return sdl.joystick().SDL_GetJoystickProperties(ptrController);
	}

	@Override
	protected String SDL_GetControllerName(SdlJoystickHandle ptrController) {
		return sdl.joystick().SDL_GetJoystickName(ptrController);
	}

	@Override
	protected SdlGuid SDL_GetControllerGUIDForID(SdlJoystickId jid) {
		return sdl.joystick().SDL_GetJoystickGUIDForID(jid);
	}

	@Override
	protected String SDL_GetControllerSerial(SdlJoystickHandle ptrController) {
		return sdl.joystick().SDL_GetJoystickSerial(ptrController);
	}

	@Override
	protected short SDL_GetControllerVendor(SdlJoystickHandle ptrController) {
		return sdl.joystick().SDL_GetJoystickVendor(ptrController);
	}

	@Override
	protected short SDL_GetControllerProduct(SdlJoystickHandle ptrController) {
		return sdl.joystick().SDL_GetJoystickProduct(ptrController);
	}

	@Override
	protected int SDL_GetControllerConnectionState(SdlJoystickHandle ptrController) {
		return sdl.joystick().SDL_GetJoystickConnectionState(ptrController);
	}

	@Override
	protected boolean SDL_CloseController(SdlJoystickHandle ptrController) {
		sdl.joystick().SDL_CloseJoystick(ptrController);
		return true;
	}

	@Override
	protected boolean SDL_RumbleController(SdlJoystickHandle ptrController, float strong, float weak, int durationMs) {
		return sdl.joystick().SDL_RumbleJoystick(ptrController, (short) (strong * 0xFFFF), (short) (weak * 0xFFFF), durationMs);
	}

	@Override
	protected boolean SDL_RumbleControllerTriggers(SdlJoystickHandle ptrController, float left, float right, int durationMs) {
		return sdl.joystick().SDL_RumbleJoystickTriggers(ptrController, (short) (left * 0xFFFF), (short) (right * 0xFFFF), durationMs);
	}

	@Override
	protected int SDL_GetControllerPowerInfo(SdlJoystickHandle ptrController, SdlRefs.IntRef percent) {
		return sdl.joystick().SDL_GetJoystickPowerInfo(ptrController, percent);
	}

	@Override
	protected boolean SDL_SendControllerEffect(SdlJoystickHandle ptrController, ByteBuffer effect) {
		return sdl.joystick().SDL_SendJoystickEffect(ptrController, effect);
	}

	@Override
	protected boolean SDL_SetControllerLED(SdlJoystickHandle ptrController, byte red, byte green, byte blue) {
		return sdl.joystick().SDL_SetJoystickLED(ptrController, red, green, blue);
	}

	@Override
	protected boolean SDL_ControllerHasSensor(SdlJoystickHandle ptrController, int type) {
		return sdl.joystick().SDL_JoystickHasSensor(ptrController, type);
	}

	@Override
	protected boolean SDL_SetControllerSensorEnabled(SdlJoystickHandle ptrController, int type, boolean enabled) {
		return sdl.joystick().SDL_SetJoystickSensorEnabled(ptrController, type, enabled);
	}
}
