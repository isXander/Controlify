/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.input.mapping;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

/// A set of axes that share one radial deadzone.
/// Each dimension is a signed physical axis split into two mutually exclusive half-axes.
public record DeadzoneGroup(
		ResourceLocation name,
		List<Dimension> dimensions
) {
	public static final Codec<DeadzoneGroup> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ResourceLocation.CODEC.fieldOf("name").forGetter(DeadzoneGroup::name),
			Dimension.CODEC.listOf()
					.validate(dimensions -> hasDuplicateAxes(dimensions)
							? DataResult.error(() -> "A deadzone group must not contain an axis more than once")
							: DataResult.success(dimensions))
					.fieldOf("dimensions").forGetter(DeadzoneGroup::dimensions)
	).apply(instance, DeadzoneGroup::new));

	public DeadzoneGroup {
		dimensions = List.copyOf(dimensions);
		if (hasDuplicateAxes(dimensions)) {
			throw new IllegalArgumentException("Deadzone group " + name + " contains an axis more than once");
		}
	}

	private static boolean hasDuplicateAxes(List<Dimension> dimensions) {
		List<ResourceLocation> axes = axesOf(dimensions);
		return axes.size() != axes.stream().distinct().count();
	}

	/// Every half-axis in this group, in dimension order: positive then negative for each dimension.
	public List<ResourceLocation> axes() {
		return axesOf(this.dimensions);
	}

	private static List<ResourceLocation> axesOf(List<Dimension> dimensions) {
		return dimensions.stream()
				.<ResourceLocation>mapMulti((dimension, sink) -> {
					sink.accept(dimension.positive());
					dimension.negative().ifPresent(sink);
				})
				.toList();
	}

	/// @param positive the half-axis for the positive direction
	/// @param negative the opposing half-axis, if this dimension is signed
	public record Dimension(ResourceLocation positive, Optional<ResourceLocation> negative) {
		public static final Codec<Dimension> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				ResourceLocation.CODEC.fieldOf("positive").forGetter(Dimension::positive),
				ResourceLocation.CODEC.optionalFieldOf("negative").forGetter(Dimension::negative)
		).apply(instance, Dimension::new));

		public Dimension(ResourceLocation positive, ResourceLocation negative) {
			this(positive, Optional.of(negative));
		}
	}
}
