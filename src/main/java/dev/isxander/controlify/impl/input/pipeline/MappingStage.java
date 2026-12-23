/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.input.pipeline;

import dev.isxander.controlify.impl.input.mapping.ControllerMapping;
import dev.isxander.controlify.impl.input.mapping.MappingEntry;
import dev.isxander.controlify.impl.input.signal.PhysicalInputSignal;
import dev.isxander.controlify.impl.input.signal.PhysicalSignal;
import dev.isxander.controlify.api.utils.event.EventSink;
import dev.isxander.controlify.api.utils.event.UnaryEventStage;
import net.minecraft.resources.ResourceLocation;
import org.jspecify.annotations.NonNull;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class MappingStage implements UnaryEventStage<PhysicalSignal> {
	private Map<ResourceLocation, MappingEntry> mappingByInput;

	public MappingStage(ControllerMapping mapping) {
		this.setControllerMapping(mapping);
	}

	@Override
	public void onEvent(@NonNull PhysicalSignal event, @NonNull EventSink<? super PhysicalSignal> downstream) {
		if (event instanceof PhysicalInputSignal inputSignal && !(event instanceof PhysicalInputSignal.CapSenseChanged)) {
			MappingEntry mapping = this.mappingByInput.get(inputSignal.input());

			if (mapping != null) {
				downstream.accept(mapping.apply(inputSignal));
				return;
			}
		}
		downstream.accept(event);
	}

	public void setControllerMapping(ControllerMapping mapping) {
		this.mappingByInput = mapping.mappings().stream()
				.collect(Collectors.toUnmodifiableMap(
						MappingEntry::sourceInput,
						Function.identity()
				));
	}
}
