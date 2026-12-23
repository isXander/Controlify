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
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeadzoneStageTest {
	private static final ResourceLocation UP = id("axis/right_stick_up");
	private static final ResourceLocation DOWN = id("axis/right_stick_down");
	private static final ResourceLocation LEFT = id("axis/right_stick_left");
	private static final ResourceLocation RIGHT = id("axis/right_stick_right");

	@Test
	void movementInsideRadialDeadzoneNeverActuatesButtons() {
		var stage = stage(0.12f).andThen(new InputDomainExpansionStage(0.5f, 0.49f, 1f, 0f));
		List<PhysicalSignal> output = new ArrayList<>();

		// Jitter in both dimensions, including releasing the previous half-axis on sign changes.
		for (int i = 0; i < 100; i++) {
			stage.onEvent(new PhysicalInputSignal.AxisMoved(i, UP, 0.10f), output::add);
			stage.onEvent(new PhysicalInputSignal.AxisMoved(i, LEFT, 0.01f), output::add);
			stage.onEvent(new PhysicalInputSignal.AxisMoved(i, UP, 0f), output::add);
			stage.onEvent(new PhysicalInputSignal.AxisMoved(i, DOWN, 0.08f), output::add);
			stage.onEvent(new PhysicalInputSignal.AxisMoved(i, LEFT, 0f), output::add);
			stage.onEvent(new PhysicalInputSignal.AxisMoved(i, RIGHT, 0.02f), output::add);
			stage.onEvent(new PhysicalInputSignal.AxisMoved(i, DOWN, 0f), output::add);
			stage.onEvent(new PhysicalInputSignal.AxisMoved(i, RIGHT, 0f), output::add);
		}

		assertTrue(output.isEmpty(), () -> "Unexpected output within deadzone: " + output);
	}

	@Test
	void returningInsideDeadzoneReleasesEveryActiveAxis() {
		var stage = stage(0.12f);
		List<PhysicalSignal> output = new ArrayList<>();
		stage.onEvent(new PhysicalInputSignal.AxisMoved(1, UP, 0.8f), output::add);
		stage.onEvent(new PhysicalInputSignal.AxisMoved(2, LEFT, 0.3f), output::add);
		stage.onEvent(new PhysicalInputSignal.AxisMoved(3, LEFT, 0.01f), output::add);
		output.clear();

		stage.onEvent(new PhysicalInputSignal.AxisMoved(4, UP, 0.1f), output::add);

		assertEquals(List.of(
				new PhysicalInputSignal.AxisMoved(4, UP, 0f),
				new PhysicalInputSignal.AxisMoved(4, LEFT, 0f)
		), output);
	}

	@Test
	void rescalesRadialMagnitudeAndPreservesDirection() {
		var stage = stage(0.2f);
		List<PhysicalSignal> output = new ArrayList<>();
		stage.onEvent(new PhysicalInputSignal.AxisMoved(1, UP, 0.3f), output::add);
		output.clear();
		stage.onEvent(new PhysicalInputSignal.AxisMoved(2, RIGHT, 0.4f), output::add);

		assertEquals(2, output.size());
		assertEquals(0.225f, ((PhysicalInputSignal.AxisMoved) output.get(0)).value(), 0.000001f);
		assertEquals(0.3f, ((PhysicalInputSignal.AxisMoved) output.get(1)).value(), 0.000001f);
	}

	@Test
	void crossingCentreDoesNotDisturbPerpendicularAxis() {
		var stage = stage(0.1f).andThen(new InputDomainExpansionStage(0.5f, 0.49f, 1f, 0f));
		List<PhysicalSignal> output = new ArrayList<>();
		stage.onEvent(new PhysicalInputSignal.AxisMoved(1, UP, 0.55f), output::add);
		stage.onEvent(new PhysicalInputSignal.AxisMoved(2, LEFT, 0.05f), output::add);
		output.clear();

		// SDL emits the new half-axis before zeroing the old one when the sign flips.
		stage.onEvent(new PhysicalInputSignal.AxisMoved(3, RIGHT, 0.05f), output::add);
		stage.onEvent(new PhysicalInputSignal.AxisMoved(3, LEFT, 0f), output::add);

		assertTrue(output.stream().noneMatch(signal -> signal instanceof PhysicalInputSignal.AxisMoved moved
						&& moved.input().equals(UP)),
				() -> "Perpendicular axis changed while crossing centre: " + output);
		assertTrue(output.stream().noneMatch(signal -> signal instanceof PhysicalInputSignal.ButtonChanged),
				() -> "Unexpected button edge while crossing centre: " + output);
	}

	@Test
	void changedDeadzoneAppliesOnNextFrameWithoutAxisMovement() {
		float[] threshold = {0.5f};
		var stage = stage(0.5f);
		stage.setDeadzoneSupplier(unused -> threshold[0]);
		List<PhysicalSignal> output = new ArrayList<>();
		stage.onEvent(new PhysicalInputSignal.AxisMoved(1, UP, 0.4f), output::add);
		output.clear();

		threshold[0] = 0.1f;
		stage.onEvent(new PhysicalSignal.Frame(2, 1), output::add);

		assertEquals(2, output.size());
		assertEquals(0.3f / 0.9f, ((PhysicalInputSignal.AxisMoved) output.get(0)).value(), 0.0001f);
		assertTrue(output.get(1) instanceof PhysicalSignal.Frame);
	}

	private static DeadzoneStage stage(float threshold) {
		var stage = new DeadzoneStage(Set.of(new DeadzoneGroup(id("right_stick"), List.of(
				new DeadzoneGroup.Dimension(UP, DOWN),
				new DeadzoneGroup.Dimension(LEFT, RIGHT)
		))));
		stage.setDeadzoneSupplier(unused2 -> threshold);
		return stage;
	}

	private static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath("controlify", path);
	}
}
