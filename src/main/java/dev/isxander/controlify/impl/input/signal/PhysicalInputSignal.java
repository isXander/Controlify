/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.input.signal;

import net.minecraft.resources.ResourceLocation;

public sealed interface PhysicalInputSignal extends PhysicalSignal {
	/// @return the identifier of the physical input
	ResourceLocation input();

	/// Represents a button press/release event.
	/// @param timeNanos the timestamp of the event in nanoseconds
	/// @param input the identifier of the physical button
	/// @param state the state of the button, where true indicates pressed and false indicates released
	record ButtonChanged(long timeNanos, ResourceLocation input, boolean state) implements PhysicalInputSignal {}

	/// Represents an axis movement event.
	/// @param timeNanos the timestamp of the event in nanoseconds
	/// @param input the identifier of the physical axis
	/// @param value the position of the axis, *always* in the range `[0.0, 1.0]`
	record AxisMoved(long timeNanos, ResourceLocation input, float value) implements PhysicalInputSignal {}

	/// Represents a capacitive touch sensor state change, identified by id.
	/// This is device state only; it never becomes a logical input.
	/// @param timeNanos the timestamp of the event in nanoseconds
	/// @param input the identifier of the capacitive touch sensor
	/// @param touched true if the sensor is now being touched
	record CapSenseChanged(long timeNanos, ResourceLocation input, boolean touched) implements PhysicalInputSignal {}
}
