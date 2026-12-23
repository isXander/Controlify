/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.input.pipeline;

import dev.isxander.controlify.impl.input.mapping.DeadzoneGroup;
import dev.isxander.controlify.impl.input.signal.PhysicalInputSignal;
import dev.isxander.controlify.impl.input.signal.PhysicalSignal;
import dev.isxander.controlify.api.utils.event.EventSink;
import dev.isxander.controlify.api.utils.event.UnaryEventStage;
import it.unimi.dsi.fastutil.objects.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jspecify.annotations.NonNull;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/// Applies radial deadzones to physical axes.
public class DeadzoneStage implements UnaryEventStage<PhysicalSignal> {

	private Map<ResourceLocation, RadialDeadzoneState> stateByAxis;
	private Object2FloatFunction<ResourceLocation> deadzoneByGroupName;

	public DeadzoneStage(Set<DeadzoneGroup> deadzoneGroups) {
		this.setDeadzoneGroups(deadzoneGroups);
		this.deadzoneByGroupName = unused -> 0f;
	}

	public DeadzoneStage() {
		this(Set.of());
	}

	@Override
	public void onEvent(@NonNull PhysicalSignal event, @NonNull EventSink<? super PhysicalSignal> downstream) {
		if (event instanceof PhysicalInputSignal.AxisMoved axisMoved) {
			RadialDeadzoneState state = this.stateByAxis.get(axisMoved.input());

			if (state != null) {
				state.onEvent(axisMoved, downstream);
				return;
			}
		}

		if (event instanceof PhysicalSignal.Frame) {
			// The deadzone setting may have changed while the axes were still; apply it without waiting for movement.
			for (RadialDeadzoneState state : this.stateByAxis.values()) {
				state.refresh(event.timeNanos(), downstream);
			}
		}

		downstream.accept(event);
	}

	public void setDeadzoneGroups(Collection<DeadzoneGroup> deadzoneGroups) {
		this.stateByAxis = deadzoneGroups.stream()
				.map(RadialDeadzoneState::new)
				.flatMap(state -> state.deadzoneGroup.axes().stream().map(axis -> Map.entry(axis, state)))
				.collect(Collectors.toMap(
						Map.Entry::getKey,
						Map.Entry::getValue,
						(unused2, unused3) -> {
							throw new IllegalArgumentException("Axis belongs to multiple deadzone groups");
						},
						Object2ObjectOpenHashMap::new
				));
	}

	public void setDeadzoneSupplier(Object2FloatFunction<ResourceLocation> deadzoneByGroupName) {
		this.deadzoneByGroupName = deadzoneByGroupName;
	}

	private class RadialDeadzoneState implements UnaryEventStage<PhysicalInputSignal.AxisMoved> {
		private final DeadzoneGroup deadzoneGroup;
		private final Object2FloatMap<ResourceLocation> rawAxes = new Object2FloatArrayMap<>(4);
		private final Object2FloatMap<ResourceLocation> outputAxes = new Object2FloatArrayMap<>(4);

		public RadialDeadzoneState(DeadzoneGroup deadzoneGroup) {
			this.deadzoneGroup = deadzoneGroup;

			for (ResourceLocation axis : deadzoneGroup.axes()) {
				this.rawAxes.put(axis, 0.0f);
				this.outputAxes.put(axis, 0.0f);
			}
		}

		@Override
		public void onEvent(PhysicalInputSignal.@NonNull AxisMoved event, @NonNull EventSink<? super PhysicalInputSignal.AxisMoved> downstream) {
			this.rawAxes.put(event.input(), event.value());
			this.refresh(event.timeNanos(), downstream);
		}

		/// Recomputes the output from the last raw values, emitting only what changed.
		void refresh(long timeNanos, EventSink<? super PhysicalInputSignal.AxisMoved> downstream) {
			float deadzone = DeadzoneStage.this.deadzoneByGroupName.getFloat(this.deadzoneGroup.name());

			float magnitudeSqr = 0.0f;
			for (DeadzoneGroup.Dimension dimension : this.deadzoneGroup.dimensions()) {
				// Opposing half-axes are exclusive, but both may be briefly non-zero while the source
				// crosses its centre. Using the larger keeps the magnitude stable across that transition.
				float value = this.rawAxes.getFloat(dimension.positive());
				if (dimension.negative().isPresent()) {
					value = Math.max(value, this.rawAxes.getFloat(dimension.negative().get()));
				}
				magnitudeSqr += value * value;
			}
			float magnitude = Mth.sqrt(magnitudeSqr);

			float scale;
			if (deadzone >= 1.0f || magnitude <= deadzone || magnitude == 0.0f) {
				scale = 0.0f;
			} else {
				float outputMagnitude = Math.min(
						(magnitude - deadzone) / (1.0f - deadzone),
						1.0f
				);
				scale = outputMagnitude / magnitude;
			}

			for (var entry : Object2FloatMaps.fastIterable(this.rawAxes)) {
				ResourceLocation axis = entry.getKey();

				float newValue = entry.getFloatValue() * scale;
				float oldValue = this.outputAxes.put(axis, newValue);

				if (newValue != oldValue) {
					downstream.accept(new PhysicalInputSignal.AxisMoved(timeNanos, axis, newValue));
				}
			}
		}
	}
}
