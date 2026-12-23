/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.action.activator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.isxander.controlify.api.action.ActionBinding;
import dev.isxander.controlify.api.action.Gesture;
import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.Optional;

/// An immutable structure containing the configuration for an {@link Activator} tree,
/// allowing you to create instances of it for an action's bindings.
public interface ActivatorConfig<T extends Activator> {
	/// Creates the activator tree. Each leaf gets one instance per binding; everything above the
	/// leaves exists once and sees the bindings merged, as if there were a single binding.
	T create(List<ActionBinding> bindings);

	ActivatorConfigType<T, ?> type();

	/// Every leaf in this tree, depth first.
	List<LeafConfig> leaves();

	/// The single leaf whose gesture a binding may override, if any.
	default Optional<LeafConfig> editableLeaf() {
		return this.leaves().stream().filter(LeafConfig::editable).findFirst();
	}

	/// The gesture to show beside a binding: the one every leaf that has a gesture agrees on.
	/// Empty when the leaves disagree, since no single gesture describes the binding.
	default Optional<Gesture> displayGesture(ActionBinding binding) {
		List<Gesture> gestures = this.leaves().stream()
				.flatMap(leaf -> leaf.gestureFor(binding).stream())
				.distinct()
				.toList();
		return gestures.size() == 1 ? Optional.of(gestures.getFirst()) : Optional.empty();
	}

	Codec<ActivatorConfig<?>> CODEC = Codec.recursive("ActivatorConfig", self -> {
		Codec<ActivatorConfigType<?, ?>> typeCodec = StringRepresentable.fromValues(() -> ActivatorConfigType.TYPES);
		Codec<ActivatorConfig<?>> fullCodec = typeCodec.dispatch("type", ActivatorConfig::type, ActivatorConfigType::mapCodec);
		Codec<ActivatorConfig<?>> shorthandCodec = typeCodec.flatXmap(
				type -> type.unitConfig()
						.<DataResult<ActivatorConfig<?>>>map(DataResult::success)
						.orElseGet(() -> DataResult.error(() -> "Activator type '" + type.id() + "' requires an object configuration")),
				config -> DataResult.success(config.type())
		);

		// Alternatives are accepted when decoding; encoding always uses the full object form.
		return Codec.withAlternative(Codec.withAlternative(fullCodec, shorthandCodec), self.listOf(), CompoundActivator.Config::new)
				.validate(config -> config.leaves().stream().filter(LeafConfig::editable).count() > 1
						? DataResult.error(() -> "An activator may have at most one editable leaf")
						: DataResult.success(config));
	});
}
