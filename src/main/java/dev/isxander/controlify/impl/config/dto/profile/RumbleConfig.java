/*
 * Copyright (C) 2026 isXander
 * This file is part of Controlify.
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 */
package dev.isxander.controlify.impl.config.dto.profile;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

public record RumbleConfig(
		boolean enabled,
		Map<ResourceLocation, Float> vibrationStrengths
) {
	public static final Codec<RumbleConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.BOOL.fieldOf("enabled").forGetter(RumbleConfig::enabled),
			Codec.unboundedMap(ResourceLocation.CODEC, Codec.FLOAT).optionalFieldOf("strengths", Map.of()).forGetter(RumbleConfig::vibrationStrengths)
	).apply(instance, RumbleConfig::new));
}
