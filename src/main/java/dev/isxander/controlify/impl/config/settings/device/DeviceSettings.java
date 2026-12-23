/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.config.settings.device;

import dev.isxander.controlify.impl.config.dto.device.DeviceConfig;
import dev.isxander.controlify.impl.controllermanager.ControllerType;
import dev.isxander.controlify.impl.input.mapping.ControllerMapping;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class DeviceSettings {
	public String name;
	public long lastSeen;
	public ResourceLocation controllerType;
	public final GyroCalibrationSettings gyroCalibration;
	/// Controller must be re-initialized for a change in mapping to take effect.
	public @Nullable ControllerMapping mapping;

	private DeviceSettings(String uid) {
		this.name = uid;
		this.lastSeen = 0L;
		this.controllerType = ControllerType.DEFAULT.id();
		this.gyroCalibration = GyroCalibrationSettings.defaults();
		this.mapping = null;
	}

	public DeviceSettings(
			String name,
			long lastSeen,
			ResourceLocation controllerType,
			GyroCalibrationSettings gyroCalibration,
			@Nullable ControllerMapping mapping
	) {
		this.name = name;
		this.lastSeen = lastSeen;
		this.controllerType = controllerType;
		this.gyroCalibration = gyroCalibration;
		this.mapping = mapping;
	}

	public static DeviceSettings defaults(String uid) {
		return new DeviceSettings(uid);
	}

	public static DeviceSettings fromDTO(DeviceConfig dto) {
		return new DeviceSettings(
				dto.name(),
				dto.lastSeen(),
				dto.controllerType(),
				GyroCalibrationSettings.fromDTO(dto.gyroCalibration()),
				dto.mapping().orElse(null)
		);
	}

	public DeviceConfig toDTO() {
		return new DeviceConfig(
				name,
				lastSeen,
				controllerType,
				gyroCalibration.toDTO(),
				Optional.ofNullable(mapping)
		);
	}
}
