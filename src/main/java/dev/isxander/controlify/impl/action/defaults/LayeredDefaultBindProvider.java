/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.action.defaults;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.isxander.controlify.api.action.ActionBinding;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.List;

public record LayeredDefaultBindProvider(List<Layer> layers) implements DefaultBindProvider {
	public static final Codec<LayeredDefaultBindProvider> CODEC = Codec.list(Layer.CODEC)
			.xmap(LayeredDefaultBindProvider::new, LayeredDefaultBindProvider::layers);

	public static DefaultBindProvider of(Layer... layers) {
		return new LayeredDefaultBindProvider(Arrays.asList(layers));
	}

	@Override
	public List<ActionBinding> getDefaultBindings(ResourceLocation actionId) {
		for (var layer : layers()) {
			if (layer.provider().hasDefaultBindings(actionId)) return layer.provider().getDefaultBindings(actionId);
			if (layer.clearBelow()) return List.of();
		}
		return List.of();
	}

	@Override
	public boolean hasDefaultBindings(ResourceLocation actionId) {
		return this.layers.stream().anyMatch(layer -> layer.provider().hasDefaultBindings(actionId) || layer.clearBelow());
	}

	public record Layer(DefaultBindProvider provider, boolean clearBelow) {
		public static final Codec<Layer> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				MapBackedDefaultBindProvider.MAP_CODEC.forGetter(layer -> (MapBackedDefaultBindProvider) layer.provider()),
				Codec.BOOL.fieldOf("clear_below").forGetter(Layer::clearBelow)
		).apply(instance, Layer::new));
	}
}
