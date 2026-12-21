/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.controllermanager;

import dev.isxander.controlify.impl.Controlify;
import dev.isxander.controlify.impl.config.settings.profile.ProfileSettings;
import dev.isxander.controlify.impl.controller.ControllerImpl;
import dev.isxander.controlify.impl.controller.ControllerInfo;
import dev.isxander.controlify.impl.debug.DebugProperties;
import dev.isxander.controlify.impl.driver.Driver;
import dev.isxander.controlify.impl.driver.sdl.*;
import dev.isxander.controlify.impl.hid.HIDID;
import dev.isxander.controlify.impl.utils.CUtil;
import dev.isxander.controlify.impl.utils.event.EventBus;
import dev.isxander.controlify.api.utils.event.EventSource;
import dev.isxander.controlify.impl.utils.log.ControlifyLogger;
import dev.isxander.sdl.*;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.Resource;

import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

public class SDLControllerBackend extends ControllerBackend {
	private final Sdl sdl;
	private final ControlifyLogger logger;
	private final SDLControllerEventStage controllerEventStage;
	private final EventBus<SDLControllerEvent> controllerEventBus;

	private final Queue<SdlEvent> controllerEvents = new ConcurrentLinkedQueue<>();
	// must be the same instance for add/remove: the FFM callback address is cached per callback object
	private final SdlCallbacks.EventFilter eventWatch = this::onSdlEvent;
	private long lastFrameTimeNanos = -1;

	public SDLControllerBackend(Sdl sdl, Controlify controlify, ControllerManager controllerManager) {
		super(controlify, controllerManager);
		this.sdl = sdl;
		this.logger = CUtil.LOGGER.createSubLogger("SDLControllerBackend");
		this.controllerEventStage = new SDLControllerEventStage();
		this.controllerEventBus = new EventBus<>();
	}

	@Override
	public void setup() {
		// Usually Controlify does not share an SDL instance and therefore an event queue with Minecraft.
		// This would mean that we could use SDL_PollEvents instead of SDL_AddEventWatch.
		// Android launchers, however, give Controlify and Minecraft the same instance of SDL,
		// leaving the event queue polling in contention; both would attempt to drain, one would get nothing.
		if (!this.sdl.events().SDL_AddEventWatch(this.eventWatch, SdlPointer.NULL)) {
			throw new IllegalStateException("Failed to register SDL event watch");
		}

		this.logger.debugLog("Loading gamepad mappings...");

		Optional<Resource> resourceOpt = Minecraft.getInstance().getResourceManager()
				.getResource(CUtil.rl("controller/gamecontrollerdb-sdl3.txt"));
		if (resourceOpt.isEmpty()) {
			this.logger.error("Failed to find game controller database.");
			return;
		}

		try (InputStream is = resourceOpt.get().open()) {
			byte[] bytes = is.readAllBytes();
			ByteBuffer byteBuffer = ByteBuffer.allocateDirect(bytes.length);
			byteBuffer.put(bytes);
			byteBuffer.flip();

			SdlIoStreamHandle stream = null;
			try {
				stream = this.sdl.ioStream().SDL_IOFromConstMem(byteBuffer);
				if (stream.isNull()) {
					throw new IllegalStateException("Failed to open stream");
				}

				int count = this.sdl.gamepad().SDL_AddGamepadMappingsFromIO(stream, true);
				if (count < 0) {
					this.logger.error("Failed to load gamepad mappings: {}", this.sdl.error().SDL_GetError());
				} else if (count == 0) {
					this.logger.warn("Successfully applied gamepad mappings but none were applied. Unsupported OS?");
				} else {
					this.logger.log("Successfully loaded {} gamepad mapping entries!", count);
				}
			} finally {
				if (stream != null) {
					// I think SDL_AddGamepadMappingsFromIO closes this stream
					// as it JVM crashes if I call this:
					// this.sdl.ioStream().SDL_CloseIO(stream);
				}
			}
		} catch (Throwable e) {
			this.logger.error("Failed to load gamepad mappings", e);
		}
	}

	@Override
	public void discoverControllers() {
		this.logger.debugLog("Discovering controllers...");

		SdlJoystickId[] joysticks = this.sdl.joystick().SDL_GetJoysticks();
		for (SdlJoystickId jid : joysticks) {
			this.tryCreateAndAddController(jid, false);
		}
	}

	@Override
	public void pollEvents() {
		// on platforms where nothing else pumps SDL's event loop, device
		// detection and event generation rely on us pumping explicitly
		this.sdl.events().SDL_PumpEvents();

		SdlEvent event;
		while ((event = this.controllerEvents.poll()) != null) {
			this.controllerEventStage.onEvent(event, this::onControllerEvent);
		}

		// drop the native copies of mirrored events so the queue cannot grow unboundedly
		this.sdl.events().SDL_FlushEvents(
				SdlEvents.SDL_EVENT_JOYSTICK_AXIS_MOTION,
				SdlEvents.SDL_EVENT_GAMEPAD_CAPSENSE_RELEASE
		);

		long timeNanos = this.sdl.timer().SDL_GetTicksNS();
		long deltaTimeNanos = this.lastFrameTimeNanos == -1 ? 0 : timeNanos - this.lastFrameTimeNanos;
		this.lastFrameTimeNanos = timeNanos;
		this.onControllerEvent(new SDLControllerEvent.Frame(timeNanos, deltaTimeNanos));
	}

	private boolean onSdlEvent(SdlPointer userdata, SdlEvent event) {
		int type = event.type();
		// the upper bound must include the gamepad capsense events, which SDL numbers
		// after SDL_EVENT_GAMEPAD_STEAM_HANDLE_UPDATED
		if (type >= SdlEvents.SDL_EVENT_JOYSTICK_AXIS_MOTION
				&& type <= SdlEvents.SDL_EVENT_GAMEPAD_CAPSENSE_RELEASE) {
			this.controllerEvents.offer(event);
		}
		// always succeed: although this is technically SDL_EventFilter
		// and the return value is the filter result, SDL event watches change
		// the semantics to be "success"
		return true;
	}

	@Override
	public void close() {
		// no-op if it was never registered
		this.sdl.events().SDL_RemoveEventWatch(this.eventWatch, SdlPointer.NULL);
		this.controllerEvents.clear();
	}

	private void onControllerEvent(SDLControllerEvent event) {
		this.controllerEventBus.emit(event);

		switch (event) {
			case SDLControllerEvent.JoyDevice(SdlJoystickId which, _, SDLControllerEvent.DeviceEvent.Type eventType)
					when eventType == SDLControllerEvent.DeviceEvent.Type.ADDED -> {
				this.tryCreateAndAddController(which, true);
			}

			case SDLControllerEvent.JoyDevice(SdlJoystickId which, _, SDLControllerEvent.DeviceEvent.Type type)
					when type == SDLControllerEvent.DeviceEvent.Type.REMOVED -> {
				this.controllerManager.getControllerByUcid(new SDLUniqueControllerID(which))
						.ifPresent(controller -> this.controllerManager.removeController(controller.info().ucid()));
			}

			default -> {}
		}
	}

	private void tryCreateAndAddController(SdlJoystickId jid, boolean hotplugged) {
		HIDID hidId = this.getJoystickHIDID(jid);
		ControllerType type = this.getControllerType(hidId);
		this.createAndAddController(new ControllerInfo(new SDLUniqueControllerID(jid), type, hidId), hotplugged);
	}

	@Override
	public void createAndAddController(ControllerInfo info, boolean hotplugged) {
		if (!(info.ucid() instanceof SDLUniqueControllerID ucid)) {
			throw new IllegalArgumentException("SDL backend requires an SDL controller ID");
		}
		var logger = this.logger.createSubLogger("Controller #" + ucid);
		if (this.controllerManager.canAddController(ucid, info.hid(), info.type(), logger)) {
			this.createAndAddController(ucid, info.hid(), info.type(), logger, hotplugged);
		}
	}

	private void createAndAddController(
			SDLUniqueControllerID ucid,
			HIDID hidId,
			ControllerType type,
			ControlifyLogger controllerLogger,
			boolean hotplugged
	) {
		SdlJoystickId jid = ucid.jid();
		controllerLogger.debugLog("Creating controller: {}", jid.value());

		boolean isGamepad = this.sdl.gamepad().SDL_IsGamepad(jid) && !DebugProperties.FORCE_JOYSTICK && !type.forceJoystick();
		controllerLogger.debugLog("Controller is gamepad: {}", isGamepad);

		EventSource<SDLControllerEvent> controllerEventSource = this.controllerEventBus
				.filter(event -> event instanceof SDLControllerEvent.Frame
						|| event instanceof SDLControllerEvent.DeviceScopedEvent scoped && scoped.which().equals(jid));

		Driver driver = null;
		ControllerImpl controller = null;
		try {
			if (isGamepad) {
				SdlGamepadHandle gamepadHandle = SDLUtil.openGamepad(this.sdl, jid);
				try {
					driver = new SDL3GamepadDriver(this.sdl, gamepadHandle, controllerEventSource, jid, type, controllerLogger);
				} catch (Throwable e) {
					this.sdl.gamepad().SDL_CloseGamepad(gamepadHandle);
					throw e;
				}
			} else {
				SdlJoystickHandle joystickHandle = SDLUtil.openJoystick(this.sdl, jid);
				try {
					driver = new SDL3JoystickDriver(this.sdl, joystickHandle, controllerEventSource, jid, type, controllerLogger);
				} catch (Throwable e) {
					this.sdl.joystick().SDL_CloseJoystick(joystickHandle);
					throw e;
				}
			}

			var controllerInfo = new ControllerInfo(ucid, type, hidId);
			controller = new ControllerImpl(
					controllerInfo,
					driver,
					controllerLogger,
					Controlify.instance().config().getActiveProfile(),
					ProfileSettings.createDefault()
			);
		} catch (Throwable e) {
			// A controller that fails to open must not take the game down, especially when hotplugged.
			controllerLogger.error("Failed to create controller #{}!", e, ucid);
			this.closeFailedController(driver, controller, controllerLogger);
			return;
		}

		this.controllerManager.addController(controller, hotplugged);
	}

	/// Releases whatever a failed construction managed to allocate: the handle, event subscriptions and components.
	private void closeFailedController(@Nullable Driver driver, @Nullable ControllerImpl controller, ControlifyLogger logger) {
		try {
			if (controller != null) {
				controller.close();
			} else if (driver != null) {
				driver.close();
			}
		} catch (Throwable e) {
			logger.error("Failed to clean up controller that failed to create", e);
		}
	}

	private HIDID getJoystickHIDID(SdlJoystickId jid) {
		// these are unsigned 16-bit values, don't let the sign extend
		int vid = this.sdl.joystick().SDL_GetJoystickVendorForID(jid) & 0xFFFF;
		int pid = this.sdl.joystick().SDL_GetJoystickProductForID(jid) & 0xFFFF;

		return new HIDID(vid, pid);
	}
}
